package com.example.wallpapercarousel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.wallpapercarousel.WallpaperItem
import com.example.wallpapercarousel.data.Prefs

/** 一屏可见几张缩略图（不翻页，露出半张提示可以横滑） */
private const val VISIBLE_THUMBS = 2.6f

/**
 * 一个壁纸集 = 一张卡片。
 *
 * 视觉层级：
 * - 正在应用的那张卡片用**品牌色渐变描边 + 淡淡的品牌色底**，一眼能看出是"活的"；
 * - 头部两行：名称 / 「张数 · 顺序还是随机」，右侧依次是应用、整理、设置、加图；
 * - 缩略图行自由横滑，最右侧永远露半张，提示"还能往右滑"。
 */
@Composable
fun GroupCard(
    group: Prefs.Group,
    items: List<String>,
    isActive: Boolean,
    currentName: String?,
    modifier: Modifier = Modifier,
    onApply: () -> Unit,
    /** 点小加号：只往这个组加图，不切换"正在应用"的组 */
    onAdd: () -> Unit,
    /** 空态整块点击：同样是往这个组加图 */
    onAddHere: () -> Unit,
    onSort: () -> Unit,
    onSettings: () -> Unit,
    onUse: (String) -> Unit,
    weights: Map<String, Int> = emptyMap(),
    /** 点缩略图左上角权重角标：改权重 */
    onWeight: (String) -> Unit = {},
    onEdit: (String) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val shape = RoundedCornerShape(22.dp)
    val borderBrush = Brush.linearGradient(listOf(scheme.primary, scheme.tertiary))

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isActive) Modifier.border(1.5.dp, borderBrush, shape)
                else Modifier.border(1.dp, scheme.outlineVariant.copy(alpha = 0.65f), shape)
            ),
        shape = shape,
        color = if (isActive) lerp(scheme.surfaceContainerLow, scheme.primary, 0.055f)
        else scheme.surfaceContainerLow,
        // 显式给内容色：surfaceContainer* 不在 contentColorFor 的映射里，
        // 深色模式下会落回黑色，卡片标题就变成黑字黑底看不清
        contentColor = scheme.onSurface,
        shadowElevation = if (isActive) 3.dp else 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${items.size} 张 · " +
                            if (group.mode == Prefs.MODE_RANDOM) "随机轮换" else "顺序轮换",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isActive) ActiveBadge() else ApplyButton(onClick = onApply)

                // 整理：文字按钮，进去才是全屏操作台
                Text(
                    "整理",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onSort)
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                )

                IconChip(
                    icon = Icons.Filled.Settings,
                    description = "设置",
                    tint = scheme.onSurfaceVariant,
                    background = scheme.surfaceContainerHighest.copy(alpha = 0.85f),
                    onClick = onSettings
                )
                Spacer(Modifier.width(6.dp))
                IconChip(
                    icon = Icons.Filled.Add,
                    description = "向这个壁纸集添加壁纸",
                    tint = scheme.onPrimaryContainer,
                    background = scheme.primaryContainer,
                    size = 32.dp,
                    onClick = onAdd
                )
            }

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(scheme.surfaceContainerHighest.copy(alpha = 0.35f))
                        .dashedBorder(scheme.primary.copy(alpha = 0.38f), 16.dp, 1.5.dp)
                        .clickable { onAddHere() },
                    contentAlignment = Alignment.Center
                ) {
                    EmptyHint(
                        title = "这个壁纸集还是空的",
                        subtitle = "点这里选几张图放进来",
                        icon = {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val gap = 8.dp
                    val itemWidth = (maxWidth - gap * (VISIBLE_THUMBS - 1)) / VISIBLE_THUMBS
                    LazyRow(
                        state = listState,
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        contentPadding = PaddingValues(bottom = 2.dp)
                    ) {
                        items(count = items.size, key = { items[it] }) { index ->
                            val name = items[index]
                            WallpaperItem(
                                name = name,
                                modifier = Modifier.width(itemWidth),
                                isCurrent = name == currentName,
                                onUse = { onUse(name) },
                                weight = weights[name] ?: 1,
                                onWeight = { onWeight(name) },
                                onEdit = { onEdit(name) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 正在应用的标记：实心品牌色胶囊 + 白点，比原来的浅色底更"有状态感" */
@Composable
private fun ActiveBadge() {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(scheme.primary)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            "应用中",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onPrimary
        )
    }
}

/** 未应用时：浅色胶囊，点击即切换 */
@Composable
private fun ApplyButton(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(scheme.primary.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(start = 7.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(2.dp))
        Text(
            "应用",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.primary
        )
    }
}

/** 圆形图标按钮：统一尺寸和点击热区，避免几个 IconButton 大小不一 */
@Composable
private fun IconChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    background: Color,
    size: androidx.compose.ui.unit.Dp = 30.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(if (size > 30.dp) 18.dp else 16.dp)
        )
    }
}
