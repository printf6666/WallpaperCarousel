package com.example.wallpapercarousel.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.wallpapercarousel.data.WallpaperStore
import com.example.wallpapercarousel.util.BitmapUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 轮换间隔预设：文案 + 分钟数 */
val INTERVAL_PRESETS: List<Pair<String, Int>> = listOf(
    "1 分钟" to 1, "5 分钟" to 5, "15 分钟" to 15, "30 分钟" to 30,
    "1 小时" to 60, "3 小时" to 180, "6 小时" to 360, "12 小时" to 720, "1 天" to 1440
)

/**
 * 顶部状态卡：整块用**当前壁纸**做背景，压一层暗色渐变保证文字永远可读。
 *
 * 这一版把"开关 / 下次时间 / 间隔 / 立即换"收进同一张卡：
 * - 左上：运行状态灯 + 标题；右上：间隔、立即换、总开关；
 * - 中间：大字号状态 + 倒计时胶囊；
 * - 下方：一条进度条，直观显示"这一轮还剩多久"；
 * - 底行：当前壁纸集、张数、只作用于桌面。
 *
 * 背景图与状态无关：没有壁纸时退化成品牌色渐变，卡片高度不变，布局不会跳。
 */
@Composable
fun StatusCard(
    enabled: Boolean,
    intervalMinutes: Int,
    nextAt: Long,
    lastNote: String,
    currentName: String?,
    groupName: String?,
    itemCount: Int,
    onToggle: (Boolean) -> Unit,
    onRotateNow: () -> Unit,
    onPickInterval: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)

    var menu by remember { mutableStateOf(false) }
    val running = enabled && itemCount > 0

    // 每秒走一格：只在"正在轮换且排定了下次时间"时才计时，停用状态不空转
    val now = rememberTicker(running && nextAt > 0)
    val remain = if (nextAt > 0) (nextAt - now).coerceAtLeast(0L) else 0L
    val total = (intervalMinutes.coerceAtLeast(1) * 60_000L).toFloat()
    val target = if (running && nextAt > 0) (1f - remain / total).coerceIn(0f, 1f) else 0f
    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(700, easing = LinearEasing),
        label = "rotationProgress"
    )

    // 背景图：只解一次降采样图，切换当前壁纸时才重解（960px 足够铺满卡片且不吃内存）
    val backdrop by produceState<Bitmap?>(initialValue = null, key1 = currentName) {
        value = currentName?.let { name ->
            withContext(Dispatchers.IO) {
                runCatching {
                    BitmapUtil.decodeScaled(WallpaperStore.file(ctx, name).absolutePath, 960)
                }.getOrNull()
            }
        }
    }

    // 品牌色往近黑压：无论动态取色抽到什么颜色，白字都能压得住
    val deepA = lerp(scheme.primary, Color(0xFF0A0A12), 0.62f)
    val deepB = lerp(scheme.tertiary, Color(0xFF0A0A12), 0.58f)
    val statusColor = when {
        !enabled -> Color.White.copy(alpha = 0.55f)
        itemCount == 0 -> BrandColor.Amber
        else -> BrandColor.Green
    }

    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        // 底层：品牌色渐变（没有壁纸时的兜底，也是图片解码前的第一帧）
        Box(
            Modifier
                .matchParentSize()
                .clip(shape)
                .background(Brush.linearGradient(listOf(deepA, deepB)))
        )
        backdrop?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
            )
            // 暗角：上浅下深，标题行和底部说明各有一层保护
            Box(
                Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.42f),
                            0.45f to Color.Black.copy(alpha = 0.55f),
                            1f to Color.Black.copy(alpha = 0.82f)
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // ── 第一行：状态灯 + 标题 + 间隔 + 立即换 + 总开关 ──
            Row(verticalAlignment = Alignment.CenterVertically) {
                PulsingDot(color = statusColor, animate = running)
                Spacer(Modifier.width(7.dp))
                Text(
                    "自动轮换",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1
                )
                Spacer(Modifier.weight(1f))

                // 立即换一张
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(enabled = itemCount > 0, onClick = onRotateNow),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "立即换一张",
                        modifier = Modifier.size(16.dp),
                        tint = Color.White.copy(alpha = if (itemCount > 0) 0.95f else 0.35f)
                    )
                }

                Spacer(Modifier.width(4.dp))

                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier
                        .scale(0.86f)
                        .padding(end = 2.dp),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = scheme.primary,
                        checkedBorderColor = Color.Transparent,
                        uncheckedThumbColor = Color.White.copy(alpha = 0.92f),
                        uncheckedTrackColor = Color.White.copy(alpha = 0.20f),
                        uncheckedBorderColor = Color.White.copy(alpha = 0.42f)
                    )
                )
            }

            // ── 第二行：大状态 + 倒计时 ──
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    when {
                        !enabled -> "已停用"
                        itemCount == 0 -> "等待壁纸"
                        else -> "运行中"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Spacer(Modifier.weight(1f))
                CountdownPill(
                    text = when {
                        !enabled -> "已暂停"
                        itemCount == 0 -> "还没有壁纸"
                        nextAt <= 0 -> "即将开始"
                        remain <= 0 -> "正在切换…"
                        remain >= 3_600_000 ->
                            "还有 ${remain / 3_600_000} 小时 ${(remain % 3_600_000) / 60_000} 分"
                        remain >= 60_000 -> "还有 ${(remain + 59_999) / 60_000} 分钟"
                        else -> "还有 ${(remain + 999) / 1000} 秒"
                    }
                )
            }

            // ── 第三行：下次时间 ──
            Text(
                if (enabled && nextAt > 0) "下次 ${nextTimeText(nextAt)}" else "打开开关后按间隔自动更换",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // ── 进度条：这一轮已经走了多少 ──
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.18f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.White.copy(alpha = 0.75f), Color.White)
                            )
                        )
                )
            }

            // ── 底行：当前壁纸集 + 轮换间隔（点开才展开，不占版面）──
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildString {
                        append("壁纸集「${groupName ?: "默认"}」")
                        append(" · $itemCount 张")
                        append(" · 仅桌面")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.66f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable { menu = true }
                            .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "每 " + (INTERVAL_PRESETS.firstOrNull { it.second == intervalMinutes }?.first
                                ?: "$intervalMinutes 分钟"),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1
                        )
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = Color.White.copy(alpha = 0.8f)
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        INTERVAL_PRESETS.forEach { (label, minutes) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                trailingIcon = {
                                    if (intervalMinutes == minutes) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                onClick = {
                                    menu = false
                                    onPickInterval(minutes)
                                }
                            )
                        }
                    }
                }
            }

            // 上一轮没换成功时的一句话原因（换图成功会自动消失）
            if (lastNote.isNotEmpty()) {
                Text(
                    lastNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = BrandColor.Amber,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 最后画一圈极淡的白边：卡片压在浅色背景上时边界更清楚，深色下几乎看不见
        Box(
            Modifier
                .matchParentSize()
                .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
        )
    }
}

/** 倒计时胶囊：玻璃质感，数字变化时不会改变卡片布局 */
@Composable
private fun CountdownPill(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** 呼吸灯：运行中才动，停用时保持静态，避免无谓的每帧重绘 */
@Composable
private fun PulsingDot(color: Color, animate: Boolean) {
    val alpha = if (animate) {
        val transition = rememberInfiniteTransition(label = "statusDot")
        val a by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "statusDotAlpha"
        )
        a
    } else {
        0.9f
    }
    Box(
        Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = alpha))
    )
}

/** 每秒触发一次重组用的时钟；inactive 时不做任何事 */
@Composable
private fun rememberTicker(active: Boolean): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    return now
}

/** 下次更换时间的口语化写法：今天 / 明天 / 具体日期 */
private fun nextTimeText(ts: Long): String {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = ts }
    val hm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))
    return when {
        now.get(Calendar.YEAR) != target.get(Calendar.YEAR) ->
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ts))
        now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> "今天 $hm"
        now.get(Calendar.DAY_OF_YEAR) + 1 == target.get(Calendar.DAY_OF_YEAR) -> "明天 $hm"
        else -> SimpleDateFormat("M月d日 HH:mm", Locale.getDefault()).format(Date(ts))
    }
}
