package com.example.wallpapercarousel.logic

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.wallpapercarousel.data.Prefs

/**
 * 用 AlarmManager 排定下一次轮换：
 * - 有精确闹钟权限时用 setExactAndAllowWhileIdle
 * - 没有时自动降级 setAndAllowWhileIdle（间隔可能有小幅偏差）
 */
object RotationScheduler {

    const val ACTION_ROTATE = "com.example.wallpapercarousel.ACTION_ROTATE"
    private const val REQUEST_CODE = 1001

    private fun pendingIntent(ctx: Context): PendingIntent {
        val intent = Intent(ctx, RotationReceiver::class.java).setAction(ACTION_ROTATE)
        return PendingIntent.getBroadcast(
            ctx, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun canScheduleExact(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    /** 按"现在 + 间隔"排定下一次轮换；未启用或没有壁纸时取消 */
    fun scheduleNext(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val s = Prefs.load(ctx)
        if (!s.enabled || Prefs.getWallpaperNames(ctx).isEmpty()) {
            cancel(ctx)
            return
        }

        val triggerAt = System.currentTimeMillis() + s.intervalMinutes * 60_000L

        if (canScheduleExact(ctx)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent(ctx))
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent(ctx))
        }
        Prefs.setNextTriggerAt(ctx, triggerAt)
    }

    fun cancel(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(ctx))
        Prefs.setNextTriggerAt(ctx, 0L)
    }

    /** 设置变化后调用：重新排定或取消 */
    fun onSettingsChanged(ctx: Context) = scheduleNext(ctx)

    /**
     * 保证轮换链没断。
     *
     * 闹钟是一次性的，靠每次触发后重新续排。但系统在**应用被覆盖安装/强制停止**时会
     * 把该应用的所有闹钟一并清掉，而 [Prefs.getNextTriggerAt] 里还留着旧时间戳 ——
     * 于是"开关是开的、界面上也写着下次几点"，实际却再也不会响，只能手动点一次才会接上。
     *
     * 所以每次打开应用/回到前台时检查一次：已开启，但下一次触发时间不存在或已经过去，
     * 就补排一次（从现在起算一个完整间隔）。正在倒计时的正常闹钟不会被动到。
     */
    fun ensureAlive(ctx: Context) {
        if (!Prefs.load(ctx).enabled) return
        if (Prefs.getWallpaperNames(ctx).isEmpty()) return
        if (Prefs.getNextTriggerAt(ctx) > System.currentTimeMillis()) return
        scheduleNext(ctx)
    }
}
