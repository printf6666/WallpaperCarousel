package com.example.wallpapercarousel.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.wallpapercarousel.data.Prefs
import com.example.wallpapercarousel.data.WallpaperStore
import com.example.wallpapercarousel.util.BitmapUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** 整理页每行几张 */
private const val COLUMNS = 3

/**
 * 整理页（全屏空白页）：一个壁纸集里所有壁纸的"操作台"。
 *
 * 这里集中了三件事，主页只负责浏览和使用：
 * - **长按拖动排序**：松手即回调 [onCommit] 落库，其余图片实时让位补位；
 * - **点按移动到其它壁纸集**（单张的快捷操作）；
 * - **右上角「选择」进入多选**：批量移动或批量删除。
 *
 * 删除只在这一页提供，主页缩略图上不再有删除入口，避免误触。
 */
@Composable
fun GroupSortPage(
    group: Prefs.Group,
    items: List<String>,
    currentName: String?,
    onDismiss: () -> Unit,
    onCommit: (List<String>) -> Unit,
    onDelete: (List<String>) -> Unit,
    /** 把选中壁纸的原文件下载到相册（不裁剪、不重压缩） */
    onSaveOriginals: (List<String>) -> Unit,
) {
    // 只在切换壁纸集时重建：父层因落库刷新不会打断正在进行的拖拽
    val order = remember(group.id) { mutableStateListOf<String>().apply { addAll(items) } }
    val gridState = rememberLazyGridState()

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragPoint by remember { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val edgePx = with(LocalDensity.current) { 72.dp.toPx() }

    // 多选
    var selecting by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }
    var pendingDelete by remember { mutableStateOf(false) }

    fun exitSelect() {
        selecting = false
        selected.clear()
    }

    // 图片被移走/删除时同步（排序落库只是换顺序，集合不变，这里不会打断拖拽）
    LaunchedEffect(items) {
        val current = items.toSet()
        order.removeAll { it !in current }
        items.filter { it !in order }.forEach { order.add(it) }
        selected.removeAll { it !in current }
    }

    // 拖到上下边缘时自动滚动（内容滚动会整体位移槽位，需同步补偿拖拽偏移）
    LaunchedEffect(draggingKey) {
        if (draggingKey == null) return@LaunchedEffect
        while (isActive) {
            val dy = when {
                dragPoint.y < edgePx -> -10f
                dragPoint.y > viewport.height - edgePx -> 10f
                else -> 0f
            }
            if (dy != 0f) {
                val consumed = gridState.scrollBy(dy)
                if (consumed != 0f) dragOffset += Offset(0f, consumed)
            }
            delay(16)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ── 顶栏：平时是标题 + 选择 + 完成；多选时变成操作条 ──
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selecting) {
                            IconButton(onClick = { exitSelect() }, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "退出多选",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "已选 ${selected.size} 张",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1
                                )
                                Text(
                                    "共 ${order.size} 张",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SelectAction(
                                text = "下载",
                                enabled = selected.isNotEmpty()
                            ) {
                                val names = selected.toList()
                                exitSelect()
                                onSaveOriginals(names)
                            }
                            Spacer(Modifier.width(6.dp))
                            SelectAction(
                                text = if (selected.size == order.size && order.isNotEmpty()) "取消全选" else "全选",
                                enabled = order.isNotEmpty()
                            ) {
                                if (selected.size == order.size) selected.clear()
                                else selected.addAll(order.filterNot { it in selected })
                            }
                            Spacer(Modifier.width(6.dp))
                            SelectAction(
                                text = "删除",
                                enabled = selected.isNotEmpty(),
                                danger = true
                            ) { pendingDelete = true }
                        } else {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    group.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (order.isEmpty()) "整理 · 这个壁纸集还没有图片"
                                    else "整理 · 共 ${order.size} 张 · 长按拖动排序",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                "选择",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                                    .clickable { selecting = true }
                                    .padding(horizontal = 13.dp, vertical = 7.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "完成",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable(onClick = onDismiss)
                                    .padding(horizontal = 15.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )

                if (order.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyHint(
                            title = "这个壁纸集还没有图片",
                            subtitle = "返回主页，点卡片上的加号添加"
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(COLUMNS),
                        state = gridState,
                        // 拖拽中禁用列表自身滚动，避免手势被滚动容器抢走；滚动改由边缘自动滚动接管
                        userScrollEnabled = draggingKey == null,
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { viewport = it }
                            // 多选态下不接管长按拖动，否则一按就开始排序
                            .pointerInput(selecting) {
                                if (selecting) return@pointerInput
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { pos ->
                                        dragPoint = pos
                                        val info = gridState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.hitTest(pos) }
                                        val key = info?.let { order.getOrNull(it.index) }
                                        if (key != null) {
                                            draggingKey = key
                                            dragOffset = Offset.Zero
                                        }
                                    },
                                    onDrag = { change, delta ->
                                        val key = draggingKey
                                            ?: return@detectDragGesturesAfterLongPress
                                        change.consume()
                                        dragPoint = change.position
                                        dragOffset += delta

                                        val visible = gridState.layoutInfo.visibleItemsInfo
                                        val from = order.indexOf(key)
                                        val target = visible
                                            .firstOrNull { it.hitTest(change.position) }?.index
                                            ?: return@detectDragGesturesAfterLongPress
                                        if (from < 0 || target !in order.indices || target == from) {
                                            return@detectDragGesturesAfterLongPress
                                        }
                                        // 先记下两个槽位的位置，换序后按差值补偿，让被拖项继续跟手
                                        val fromInfo = visible.firstOrNull { it.index == from }
                                        val targetInfo = visible.firstOrNull { it.index == target }
                                        order.removeAt(from)
                                        order.add(target, key)
                                        if (fromInfo != null && targetInfo != null) {
                                            dragOffset += Offset(
                                                (fromInfo.offset.x - targetInfo.offset.x).toFloat(),
                                                (fromInfo.offset.y - targetInfo.offset.y).toFloat()
                                            )
                                        }
                                    },
                                    onDragEnd = {
                                        draggingKey = null
                                        dragOffset = Offset.Zero
                                        onCommit(order.toList())
                                    },
                                    onDragCancel = {
                                        // 手势被系统打断也把当前顺序存下来，避免"看着变了其实没存"
                                        draggingKey = null
                                        dragOffset = Offset.Zero
                                        onCommit(order.toList())
                                    }
                                )
                            },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(count = order.size, key = { order[it] }) { index ->
                            val name = order[index]
                            val dragging = name == draggingKey
                            val isSelected = name in selected

                            // 多选时轻微抖动：每张周期不同，看起来是各自在晃。
                            // 只在多选态才创建动画，平时整页没有任何动画在跑。
                            val jiggleDur = remember(name) { 210 + abs(name.hashCode() % 110) }
                            val jiggleAngle = if (selecting) {
                                val t = rememberInfiniteTransition(label = "jiggle")
                                t.animateFloat(
                                    initialValue = -1.5f,
                                    targetValue = 1.5f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(jiggleDur, easing = LinearEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "jiggleAngle"
                                )
                            } else {
                                null
                            }

                            Box(
                                modifier = Modifier
                                    .then(
                                        // 被拖项跟手移动，其余项用位移动画实现"自动补位"
                                        if (dragging) Modifier.zIndex(1f)
                                        else Modifier.animateItem()
                                    )
                                    .graphicsLayer {
                                        if (dragging) {
                                            translationX = dragOffset.x
                                            translationY = dragOffset.y
                                            scaleX = 1.08f
                                            scaleY = 1.08f
                                        }
                                        rotationZ = jiggleAngle?.value ?: 0f
                                    }
                                    .padding(2.dp)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                2.dp,
                                                MaterialTheme.colorScheme.primary,
                                                RoundedCornerShape(14.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    // 只有多选态才响应点按；平时点图不做任何事
                                    .clickable(enabled = selecting && draggingKey == null) {
                                        if (isSelected) selected.remove(name)
                                        else selected.add(name)
                                    }
                            ) {
                                SortThumb(name = name, isCurrent = name == currentName)
                                if (selecting) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(5.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary
                                                else Color.Black.copy(alpha = 0.35f)
                                            )
                                            .border(1.5.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = "已选中",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ── 批量删除确认 ──
    if (pendingDelete) {
        AlertDialog(
            onDismissRequest = { pendingDelete = false },
            title = { Text("删除 ${selected.size} 张壁纸") },
            text = { Text("这些壁纸会从壁纸库里彻底删除，无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    val doomed = selected.toList()
                    pendingDelete = false
                    exitSelect()
                    onDelete(doomed)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = false }) { Text("取消") }
            }
        )
    }
}

/** 多选操作条上的小胶囊按钮：禁用时整体降透明度，仍保留位置不跳动 */
@Composable
private fun SelectAction(
    text: String,
    enabled: Boolean,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val content = when {
        !enabled -> scheme.onSurface.copy(alpha = 0.35f)
        danger -> scheme.error
        else -> scheme.primary
    }
    val bg = when {
        !enabled -> scheme.surfaceContainerHighest.copy(alpha = 0.45f)
        danger -> scheme.error.copy(alpha = 0.12f)
        else -> scheme.primary.copy(alpha = 0.12f)
    }
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = content,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    )
}

@Composable
private fun BoxScope.SortThumb(name: String, isCurrent: Boolean) {
    val ctx = LocalContext.current
    val thumbFile = remember(name) { WallpaperStore.file(ctx, name) }
    val bmp by produceState<android.graphics.Bitmap?>(
        initialValue = BitmapUtil.peekThumb(thumbFile.absolutePath, 256),
        key1 = name
    ) {
        if (value == null) {
            value = withContext(BitmapUtil.thumbDispatcher) { BitmapUtil.thumb(thumbFile, 256) }
        }
    }
    val b = bmp
    if (b != null) {
        Image(
            bitmap = b.asImageBitmap(),
            contentDescription = name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    }
    if (isCurrent) {
        Text(
            "当前",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.9f))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

/** 触点是否落在该格子内（LazyGridItemInfo 只暴露 offset/size，没有 bounds） */
private fun LazyGridItemInfo.hitTest(pos: Offset): Boolean =
    pos.x >= offset.x && pos.x < offset.x + size.width &&
        pos.y >= offset.y && pos.y < offset.y + size.height
