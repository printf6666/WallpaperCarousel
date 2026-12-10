package com.example.wallpapercarousel.data

import android.content.Context
import android.graphics.RectF
import org.json.JSONArray
import org.json.JSONObject

/**
 * 设置持久化：SharedPreferences + JSON
 */
object Prefs {

    /** 组内播放：顺序 */
    const val MODE_SEQUENTIAL = 0

    /** 组内播放：随机 */
    const val MODE_RANDOM = 1

    /** 找不到任何组时的兜底组 id（同时也是旧版本的迁移目标） */
    private const val DEFAULT_GROUP_ID = "g_default"

    data class Settings(
        val enabled: Boolean = false,
        val intervalMinutes: Int = 30,
    )

    /**
     * 一组壁纸（壁纸集 / 专辑）。
     *
     * 组内顺序不单独存，取壁纸在全局有序列表中的相对顺序 —— 这样拖拽排序、添加删除
     * 都只需要维护一份列表，不会出现两份顺序互相打架。
     */
    data class Group(
        val id: String,
        val name: String,
        /** 组内切换方式：MODE_SEQUENTIAL / MODE_RANDOM */
        val mode: Int = MODE_SEQUENTIAL,
    )

    private fun sp(ctx: Context) =
        ctx.getSharedPreferences("wallpaper_carousel", Context.MODE_PRIVATE)

    // ── 基本设置 ──

    fun load(ctx: Context) = Settings(
        enabled = sp(ctx).getBoolean("enabled", false),
        intervalMinutes = sp(ctx).getInt("interval_minutes", 30),
    )

    fun save(ctx: Context, s: Settings) {
        sp(ctx).edit()
            .putBoolean("enabled", s.enabled)
            .putInt("interval_minutes", s.intervalMinutes)
            .apply()
    }

    // ── 壁纸列表 ──

    /** 壁纸文件名有序列表 */
    fun getWallpaperNames(ctx: Context): List<String> = try {
        val arr = JSONArray(sp(ctx).getString("wallpapers", "[]"))
        (0 until arr.length()).map { arr.getString(it) }
    } catch (e: Exception) {
        emptyList()
    }

    fun setWallpaperNames(ctx: Context, names: List<String>) {
        sp(ctx).edit().putString("wallpapers", JSONArray(names).toString()).apply()
    }

    /** 上次实际应用的那张（按文件名记，列表增删换序都不会失效） */
    fun getLastName(ctx: Context): String? = sp(ctx).getString("last_name", null)

    fun setLastName(ctx: Context, name: String) =
        sp(ctx).edit().putString("last_name", name).apply()

    fun clearLastName(ctx: Context) = sp(ctx).edit().remove("last_name").apply()

    /** 旧版本按索引记位置，仅在 last_name 缺失时作为迁移依据 */
    fun getLastIndex(ctx: Context) = sp(ctx).getInt("last_index", -1)
    fun setLastIndex(ctx: Context, i: Int) = sp(ctx).edit().putInt("last_index", i).apply()

    fun getNextTriggerAt(ctx: Context) = sp(ctx).getLong("next_trigger_at", 0L)
    fun setNextTriggerAt(ctx: Context, t: Long) = sp(ctx).edit().putLong("next_trigger_at", t).apply()

    /** 最近一次应用壁纸的位图尺寸，用于排查"壁纸被放大"类问题 */
    fun getLastApplied(ctx: Context) = sp(ctx).getString("last_applied", "") ?: ""
    fun setLastApplied(ctx: Context, v: String) =
        sp(ctx).edit().putString("last_applied", v).apply()

    /**
     * 最近一次轮换的"说明"：空壁纸集跳过、替换失败等。
     * 成功换图后会被清空，所以界面上有内容就说明上一次不是正常换的。
     */
    fun getLastNote(ctx: Context) = sp(ctx).getString("last_note", "") ?: ""
    fun setLastNote(ctx: Context, v: String) =
        sp(ctx).edit().putString("last_note", v).apply()

    // ── 壁纸集（分组） ──

    /** 进程内缓存：分组结构小、读取频繁（每张壁纸都要查归属），避免反复解析 JSON */
    @Volatile
    private var groupCache: List<Group>? = null

    /** 全部分组，按列表顺序 = 优先级顺序；至少返回一个默认组 */
    fun groups(ctx: Context): List<Group> {
        groupCache?.let { return it }

        val raw = sp(ctx).getString("groups", null)
        val parsed = runCatching { raw?.let { parseGroups(it) } }.getOrNull().orEmpty()
        // 旧版本没有 groups：迁移出一个默认组，已有壁纸全部归入其中
        val result = parsed.ifEmpty { listOf(Group(DEFAULT_GROUP_ID, "全部壁纸")) }
        if (parsed.isEmpty()) persistGroups(ctx, result)

        groupCache = result
        return result
    }

    fun saveGroups(ctx: Context, groups: List<Group>) {
        val fixed = groups.ifEmpty { listOf(Group(DEFAULT_GROUP_ID, "全部壁纸")) }
        persistGroups(ctx, fixed)
        groupCache = fixed
        // 当前组被删掉时兜底到第一个
        if (currentGroupId(ctx) !in fixed.map { it.id }) {
            setCurrentGroupId(ctx, fixed.first().id)
        }
    }

    private fun persistGroups(ctx: Context, groups: List<Group>) {
        sp(ctx).edit().putString("groups", serializeGroups(groups)).apply()
    }

    /** 当前正在用的组（手动切换或自动解析后写入） */
    fun currentGroupId(ctx: Context): String {
        val ids = groups(ctx).map { it.id }
        val saved = sp(ctx).getString("current_group", null)
        return if (saved != null && saved in ids) saved else ids.first()
    }

    fun setCurrentGroupId(ctx: Context, id: String) =
        sp(ctx).edit().putString("current_group", id).apply()

    /**
     * 某张壁纸属于哪个组；查不到（旧数据/组已删）时落到**默认组**。
     *
     * 注意兜底不能用 `ids.first()`：那取的是"列表第一个组"，而壁纸集是可以长按拖动
     * 换位置的 —— 一旦换了位置，所有没写过归属的壁纸就会整体"漂"到新的第一个组里。
     * 所以这里优先落到固定的 [DEFAULT_GROUP_ID]，并立刻把结果写回，永久固化下来。
     */
    fun wallpaperGroup(ctx: Context, name: String): String {
        val ids = groups(ctx).map { it.id }
        val saved = sp(ctx).getString("grp_$name", null)
        if (saved != null && saved in ids) return saved
        val fallback = if (DEFAULT_GROUP_ID in ids) DEFAULT_GROUP_ID else ids.first()
        sp(ctx).edit().putString("grp_$name", fallback).apply()
        return fallback
    }

    /**
     * 给所有还没写过归属的壁纸补一条显式记录。
     *
     * 老版本迁移过来的壁纸只有"壁纸列表"、没有 `grp_` 记录，全靠兜底推断；
     * 补写一次之后，壁纸集怎么换位置都不会再影响它们归谁。
     */
    fun normalizeWallpaperGroups(ctx: Context, names: List<String>) {
        val ids = groups(ctx).map { it.id }
        if (ids.isEmpty()) return
        val fallback = if (DEFAULT_GROUP_ID in ids) DEFAULT_GROUP_ID else ids.first()
        val e = sp(ctx).edit()
        var dirty = false
        names.forEach { n ->
            val saved = sp(ctx).getString("grp_$n", null)
            if (saved == null || saved !in ids) {
                e.putString("grp_$n", fallback)
                dirty = true
            }
        }
        if (dirty) e.apply()
    }

    fun setWallpaperGroup(ctx: Context, name: String, groupId: String) =
        sp(ctx).edit().putString("grp_$name", groupId).apply()

    fun clearWallpaperGroup(ctx: Context, name: String) =
        sp(ctx).edit().remove("grp_$name").apply()

    private fun parseGroups(raw: String): List<Group> {
        val arr = JSONArray(raw)
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "")
            if (id.isBlank()) return@mapNotNull null
            Group(
                id = id,
                name = o.optString("name", "未命名"),
                mode = if (o.optInt("mode", MODE_SEQUENTIAL) == MODE_RANDOM) MODE_RANDOM else MODE_SEQUENTIAL,
            )
        }
    }

    private fun serializeGroups(groups: List<Group>): String {
        val arr = JSONArray()
        groups.forEach { g ->
            arr.put(JSONObject().apply {
                put("id", g.id)
                put("name", g.name)
                put("mode", g.mode)
            })
        }
        return arr.toString()
    }

    // ── 手动裁剪区域 ──
    // 存归一化矩形（0..1，相对源图），与图片分辨率无关，换机/重装都能用
    fun getCrop(ctx: Context, name: String): RectF? {
        val raw = sp(ctx).getString("crop_$name", null) ?: return null
        val p = raw.split(",")
        if (p.size != 4) return null
        return try {
            val l = p[0].toFloat()
            val t = p[1].toFloat()
            val r = p[2].toFloat()
            val b = p[3].toFloat()
            if (r <= l || b <= t) null else RectF(l, t, r, b)
        } catch (e: Exception) {
            null
        }
    }

    fun setCrop(ctx: Context, name: String, r: RectF) = sp(ctx).edit()
        .putString("crop_$name", "${r.left},${r.top},${r.right},${r.bottom}")
        .apply()

    fun clearCrop(ctx: Context, name: String) = sp(ctx).edit().remove("crop_$name").apply()

    // ── 暂时排除轮换 ──
    // 用 "excl_<文件名>" 存布尔值，而不是维护一个 JSON 集合：
    // 增删都是单键操作，不会因为并发写整份集合而互相覆盖。

    // ── 轮换权重 ──
    // 0 = 不参与轮换（等于"隐藏"）；1 = 默认；上限 99。
    // 只有非 1 的才落盘（"w_<文件名>"），所以绝大多数壁纸不占存储。

    const val WEIGHT_MAX = 99

    fun weight(ctx: Context, name: String): Int =
        sp(ctx).getInt("w_$name", 1).coerceIn(0, WEIGHT_MAX)

    fun setWeight(ctx: Context, name: String, w: Int) {
        val v = w.coerceIn(0, WEIGHT_MAX)
        sp(ctx).edit().apply {
            if (v == 1) remove("w_$name") else putInt("w_$name", v)
        }.apply()
    }

    fun clearWeight(ctx: Context, name: String) = sp(ctx).edit().remove("w_$name").apply()

    /**
     * 把旧版本的"眼睛排除"（excl_*）迁移成权重 0（隐藏）。
     *
     * 之前用户用手动隐藏的图，升级后不应该突然重新出现在轮换里。
     * 迁移完把旧 key 删掉，只跑一次；幂等，重复调用无副作用。
     */
    fun migrateLegacyExcludes(ctx: Context) {
        val sp = sp(ctx)
        val legacy = sp.all.filter { (k, v) -> k.startsWith("excl_") && v == true }.keys
        if (legacy.isEmpty()) return
        val edit = sp.edit()
        legacy.forEach { k ->
            val name = k.removePrefix("excl_")
            edit.putInt("w_$name", 0)
            edit.remove(k)
        }
        edit.apply()
    }

    /** 一次性读出所有非默认权重，避免逐张查询 */
    fun weights(ctx: Context): Map<String, Int> = sp(ctx).all
        .mapNotNull { (k, v) ->
            if (k.startsWith("w_") && v is Int) {
                k.removePrefix("w_") to v.coerceIn(0, WEIGHT_MAX)
            } else {
                null
            }
        }
        .toMap()
}
