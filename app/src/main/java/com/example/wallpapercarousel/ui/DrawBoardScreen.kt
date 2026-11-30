package com.example.wallpapercarousel.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as StrokeStyle
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.wallpapercarousel.data.Prefs
import com.example.wallpapercarousel.data.WallpaperStore
import com.example.wallpapercarousel.draw.BoardBackground
import com.example.wallpapercarousel.draw.BrushKind
import com.example.wallpapercarousel.draw.DrawDoc
import com.example.wallpapercarousel.draw.DrawPaint
import com.example.wallpapercarousel.draw.DrawRenderer
import com.example.wallpapercarousel.draw.drawBoardBackground
import com.example.wallpapercarousel.draw.drawBoardImages
import com.example.wallpapercarousel.draw.drawInkLayer
import com.example.wallpapercarousel.draw.drawOverlay
import com.example.wallpapercarousel.draw.PlacedImage
import com.example.wallpapercarousel.draw.Selection
import com.example.wallpapercarousel.draw.ShapeItem
import com.example.wallpapercarousel.draw.ShapeType
import com.example.wallpapercarousel.draw.Stroke
import com.example.wallpapercarousel.draw.TextItem
import com.example.wallpapercarousel.logic.WallpaperApplier
import com.example.wallpapercarousel.util.BitmapUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** 工具：四个笔刷 + 四个图形 + 文字 + 选择 */
private enum class DrawTool(
    val label: String,
    val brush: BrushKind? = null,
    val shape: ShapeType? = null,
) {
    PEN("钢笔", BrushKind.PEN),
    MARKER("马克笔", BrushKind.MARKER),
    HIGHLIGHTER("荧光笔", BrushKind.HIGHLIGHTER),
    ERASER("橡皮", BrushKind.ERASER),
    LINE("直线", shape = ShapeType.LINE),
    RECT("矩形", shape = ShapeType.RECT),
    OVAL("椭圆", shape = ShapeType.OVAL),
    ARROW("箭头", shape = ShapeType.ARROW),
    TEXT("文字"),
    SELECT("选择"),
}

private enum class TransformMode { MOVE, ROTATE, SCALE }

/** 四档粗细，相对画板宽度（0.3% ~ 2.2%） */
private val WIDTH_PRESETS = listOf(0.0035f, 0.007f, 0.013f, 0.022f)

/** 一次最多挑几张图贴到画板（系统选择器的上限通常就是 9） */
private const val MAX_PICK_IMAGES = 9

/** 字号档位，相对画板宽度 */
private val TEXT_SIZE_PRESETS = listOf(0.05f, 0.075f, 0.11f, 0.16f)

private val HANDLE_ROTATE = Color(0xFFFB8C00)
private val HANDLE_SCALE = Color(0xFF1E88E5)
private val HANDLE_DELETE = Color(0xFFE53935)

private val BG_SOLIDS = listOf(
    "纯白" to BoardBackground(Color(0xFFFFFFFF)),
    "米白" to BoardBackground(Color(0xFFFDF6EC)),
    "浅灰" to BoardBackground(Color(0xFFF0F0F2)),
    "墨黑" to BoardBackground(Color(0xFF111114)),
    "夜蓝" to BoardBackground(Color(0xFF111E33)),
    "暖棕" to BoardBackground(Color(0xFF3E2723)),
)

private val BG_GRADIENTS = listOf(
    "日落" to BoardBackground(Color(0xFFFF6B6B), Color(0xFFFFD93F)),
    "海洋" to BoardBackground(Color(0xFF1E88E5), Color(0xFF00BCD4)),
    "薄荷" to BoardBackground(Color(0xFFA8E6CF), Color(0xFFDCEDC1)),
    "薰衣草" to BoardBackground(Color(0xFFB39DDB), Color(0xFFF8BBD0)),
    "午夜" to BoardBackground(Color(0xFF0F2027), Color(0xFF2C5364)),
    "奶油" to BoardBackground(Color(0xFFFFF3E0), Color(0xFFFFE0B2)),
)

/** 正在编辑的文字（id == null 表示新建） */
private data class TextDraft(
    val id: Long?,
    val text: String,
    val at: Offset,
    val color: Color,
    val sizeFrac: Float,
)

/**
 * 创作页（沉浸式画板）。
 *
 * 相比上一版的关键变化：
 * - **笔迹平滑**：二次贝塞尔过中点，折线变曲线，快画慢画都不出锯齿；
 * - **点一下就是一个点**：不等触摸滑动阈值，落笔立即出墨；
 * - **橡皮**：只擦墨迹层（离屏图层 + BlendMode.Clear），不会把底图擦出洞；
 * - **常驻工具条**：笔刷/图形/文字/选择全部一眼可见，不用每次开抽屉；
 * - **文字工具**：点画板输入，可移动/旋转/缩放，做语录壁纸直接用；
 * - **渐变背景**：纯色/渐变预设，随时换底；
 * - **图形吸附**：直线/箭头接近水平或垂直时自动吸附，画框不会歪。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawBoardScreen(
    /** 画板内容由上层持有：切到「壁纸」再切回来，草稿不会丢 */
    docState: MutableState<DrawDoc>,
    modifier: Modifier = Modifier,
    /** 顶部标题，显示当前副本名 */
    title: String = "画板",
    onExit: () -> Unit = {},
    /** 存进应用壁纸库（参与桌面轮换） */
    onSave: (Bitmap) -> Unit,
    /** 导出到系统相册（Pictures/壁纸轮播） */
    onExport: (Bitmap) -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var tool by remember { mutableStateOf(DrawTool.PEN) }
    var color by remember { mutableStateOf(DRAW_PALETTE[0]) }
    var widthFrac by remember { mutableFloatStateOf(WIDTH_PRESETS[1]) }
    var filled by remember { mutableStateOf(false) }
    val recentColors = remember { mutableStateListOf<Color>() }

    var selection by remember { mutableStateOf<Selection?>(null) }
    var liveStroke by remember { mutableStateOf<Stroke?>(null) }
    val livePoints = remember { mutableStateListOf<Offset>() }
    var liveShape by remember { mutableStateOf<ShapeItem?>(null) }
    var boardSize by remember { mutableStateOf(IntSize.Zero) }

    val undoStack = remember { mutableStateListOf<DrawDoc>() }
    val redoStack = remember { mutableStateListOf<DrawDoc>() }

    var showPicker by remember { mutableStateOf(false) }
    var showBackground by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    // 工具抽屉：所有画笔/颜色/粗细/插图入口都收在这里，画布不再被常驻工具条挤压
    var toolsOpen by remember { mutableStateOf(false) }
    // 吸管：下一次点画板是"取色"而不是"画画"
    var picking by remember { mutableStateOf(false) }
    var showLibrary by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf<TextDraft?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    // 保存方式选择：存壁纸库 / 导出到相册
    var showSaveSheet by remember { mutableStateOf(false) }

    val target = remember { WallpaperApplier.targetSizePx(ctx) }
    val boardAspect = target[0].toFloat() / target[1].toFloat()

    val doc = docState.value

    // 手势里要读到最新值，但 pointerInput 不能因为每次改颜色就重启
    val toolNow = rememberUpdatedState(tool)
    val colorNow = rememberUpdatedState(color)
    val widthNow = rememberUpdatedState(widthFrac)
    val filledNow = rememberUpdatedState(filled)
    val selNow = rememberUpdatedState(selection)
    val pickingNow = rememberUpdatedState(picking)

    fun recordUndo(before: DrawDoc) {
        undoStack.add(before)
        while (undoStack.size > 60) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun commit(newDoc: DrawDoc) {
        recordUndo(docState.value)
        docState.value = newDoc
    }

    /** 删除当前选中的对象：选中框左上角圆形按钮、浮动条「删除」共用这一条路径 */
    fun deleteSelection() {
        val sel = selection ?: return
        val d = docState.value
        when (sel) {
            is Selection.Image -> commit(d.copy(images = d.images.filterNot { it.id == sel.id }))
            is Selection.Shape -> commit(d.copy(shapes = d.shapes.filterNot { it.id == sel.id }))
            is Selection.Text -> commit(d.copy(texts = d.texts.filterNot { it.id == sel.id }))
        }
        selection = null
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.add(docState.value)
        docState.value = undoStack.removeAt(undoStack.lastIndex)
        selection = null
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.add(docState.value)
        docState.value = redoStack.removeAt(redoStack.lastIndex)
        selection = null
    }

    fun pickColor(c: Color) {
        color = c
        recentColors.remove(c)
        recentColors.add(0, c)
        while (recentColors.size > 6) recentColors.removeAt(recentColors.lastIndex)
        // 选中了图形/文字时，改颜色直接作用到选中对象上（不用删了重画）
        if (tool == DrawTool.SELECT) {
            val sel = selection ?: return
            val d = docState.value
            when (sel) {
                is Selection.Shape -> commit(
                    d.copy(shapes = d.shapes.map { if (it.id == sel.id) it.copy(color = c) else it })
                )
                is Selection.Text -> commit(
                    d.copy(texts = d.texts.map { if (it.id == sel.id) it.copy(color = c) else it })
                )
                else -> Unit
            }
        }
    }

    BackHandler { onExit() }
    // 抽屉开着时返回键先收抽屉，不要直接退出画板（后注册的 handler 优先）
    BackHandler(enabled = toolsOpen) { toolsOpen = false }

    /**
     * 吸管取色：把当前画面按小尺寸渲染一次，取落点那一像素的颜色。
     *
     * 只渲 270px 宽而不是整屏：颜色足够准，耗时也短（几毫秒），不会卡住手势。
     * 取到的颜色只改"当前色"，不会顺手改掉已选中的对象 —— 吸管是取色，不是改色。
     */
    suspend fun sampleColorAt(p: Offset, bW: Float, bH: Float) {
        val sw = 270
        val sh = (sw / boardAspect).toInt().coerceAtLeast(1)
        val bmp = withContext(Dispatchers.Default) {
            runCatching { DrawRenderer.render(docState.value, sw, sh) }.getOrNull()
        } ?: return
        val x = ((p.x / bW) * sw).toInt().coerceIn(0, sw - 1)
        val y = ((p.y / bH) * sh).toInt().coerceIn(0, sh - 1)
        val c = Color(bmp.getPixel(x, y))
        bmp.recycle()
        color = c
        recentColors.remove(c)
        recentColors.add(0, c)
        while (recentColors.size > 6) recentColors.removeAt(recentColors.lastIndex)
    }

    // ── 添加图片 ──
    fun addImage(bmp: Bitmap) {
        val n = docState.value.images.size
        val off = (n % 4) * 0.035f - 0.05f
        var wf = 0.68f
        val hf = wf * boardAspect * bmp.height / bmp.width
        if (hf > 0.82f) wf *= 0.82f / hf
        val img = PlacedImage(
            id = System.currentTimeMillis() * 1000 + n,
            bitmap = bmp,
            center = Offset((0.5f + off).coerceIn(0.12f, 0.88f), (0.5f + off).coerceIn(0.12f, 0.88f)),
            widthFrac = wf
        )
        commit(docState.value.copy(images = docState.value.images + img))
        selection = Selection.Image(img.id)
        tool = DrawTool.SELECT
    }

    /** 渲染成目标尺寸的图片，再交给上层（存壁纸库 / 导出相册） */
    fun renderAndSave(toLibrary: Boolean) {
        if (docState.value.isEmpty) {
            Toast.makeText(ctx, "画板还是空的", Toast.LENGTH_SHORT).show()
            return
        }
        if (saving) return
        showSaveSheet = false
        saving = true
        scope.launch {
            try {
                val bmp = withContext(Dispatchers.IO) {
                    DrawRenderer.render(docState.value, target[0], target[1])
                }
                if (toLibrary) onSave(bmp) else onExport(bmp)
            } catch (t: Throwable) {
                Toast.makeText(ctx, "保存失败，请重试", Toast.LENGTH_SHORT).show()
            } finally {
                saving = false
            }
        }
    }

    /** 一次可以选多张：选完逐张解码后依次贴上画板（每张错开一点，不会完全重叠） */
    val pickGallery = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_PICK_IMAGES)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val bmps = withContext(Dispatchers.IO) {
                uris.mapNotNull { decodeUriForBoard(ctx, it) }
            }
            if (bmps.isEmpty()) {
                Toast.makeText(ctx, "这些图片都无法读取", Toast.LENGTH_SHORT).show()
            } else {
                bmps.forEach { addImage(it) }
                val failed = uris.size - bmps.size
                if (failed > 0) {
                    Toast.makeText(ctx, "有 $failed 张读取失败", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val hint = if (picking) "点画板任意位置吸取颜色" else when (tool) {
        DrawTool.TEXT -> "点画板任意位置输入文字"
        DrawTool.SELECT ->
            if (selection == null) "点一下文字 / 图形 / 图片即可选中"
            else "拖对象移动 · 右上橙点旋转 · 右下蓝点缩放"
        DrawTool.ERASER -> "橡皮只擦笔迹，底图和图形不受影响"
        else -> null
    }

    // 系统栏留白由上层 Scaffold 的 padding 统一处理，这里不再叠加，避免上下多出两条空白
    Column(modifier = modifier.fillMaxSize()) {
        // ── 顶部：返回 / 撤销 / 重做 / 清空 / 保存 ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onExit, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "返回", modifier = Modifier.size(20.dp))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 90.dp)
            )
            Spacer(Modifier.weight(1f))
            BarAction("撤销", enabled = undoStack.isNotEmpty()) { undo() }
            BarAction("重做", enabled = redoStack.isNotEmpty()) { redo() }
            BarAction(
                "清空",
                enabled = !doc.isEmpty,
                tint = MaterialTheme.colorScheme.error
            ) { confirmClear = true }
            Button(
                onClick = { showSaveSheet = true },
                enabled = !saving,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
            ) { Text(if (saving) "保存中" else "保存") }
        }

        // ── 操作提示（固定高度，避免出现/消失时画板跳动）──
        Text(
            text = hint ?: "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .padding(horizontal = 14.dp)
        )

        // ── 画板 ──
        // 容器本身不留边距（抽屉要贴屏幕边缘滑出），边距改成算在画板尺寸里
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val boardW = minOf(maxWidth - 16.dp, (maxHeight - 4.dp) * boardAspect)
            val boardH = boardW / boardAspect

            Box(
                modifier = Modifier
                    .size(boardW, boardH)
                    .shadow(8.dp, RoundedCornerShape(6.dp))
                    .clip(RoundedCornerShape(6.dp))
                    .onSizeChanged { boardSize = it }
                    .pointerInput(tool, boardSize) {
                        val bW = boardSize.width.toFloat()
                        val bH = boardSize.height.toFloat()
                        if (bW <= 0f || bH <= 0f) return@pointerInput

                        awaitEachGesture {
                          try {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            // 吸管优先：点一下就取色，不进入任何绘制分支
                            if (pickingNow.value) {
                                down.consume()
                                // awaitEachGesture 是 @RestrictsSuspension 作用域，不能直接 await，
                                // 所以把取色丢到页面作用域里做，手势立刻结束
                                val at = down.position
                                scope.launch { sampleColorAt(at, bW, bH) }
                                picking = false
                                return@awaitEachGesture
                            }
                            when (toolNow.value) {
                                DrawTool.PEN, DrawTool.MARKER,
                                DrawTool.HIGHLIGHTER, DrawTool.ERASER -> {
                                    val kind = toolNow.value.brush ?: BrushKind.PEN
                                    val c = colorNow.value
                                    val w0 = widthNow.value
                                    livePoints.clear()
                                    livePoints.add(Offset(down.position.x / bW, down.position.y / bH))
                                    liveStroke = Stroke(livePoints, c, w0, kind)
                                    down.consume()

                                    var last = down.position
                                    var ev: PointerEvent = awaitPointerEvent()
                                    while (ev.changes.any { it.pressed }) {
                                        val ch = ev.changes.firstOrNull { it.id == down.id }
                                        if (ch != null && ch.pressed) {
                                            val p = ch.position
                                            // 抽稀：不到 1.2px 不加点，避免点数爆炸又不影响手感
                                            if ((p - last).getDistance() >= 1.2f) {
                                                livePoints.add(Offset(p.x / bW, p.y / bH))
                                                last = p
                                                liveStroke = liveStroke?.copy(points = livePoints)
                                            }
                                            ch.consume()
                                        }
                                        ev = awaitPointerEvent()
                                    }
                                    val pts = livePoints.toList()
                                    liveStroke = null
                                    livePoints.clear()
                                    if (pts.isNotEmpty()) {
                                        commit(
                                            docState.value.copy(
                                                strokes = docState.value.strokes +
                                                    Stroke(pts, c, w0, kind)
                                            )
                                        )
                                    }
                                }

                                DrawTool.LINE, DrawTool.RECT,
                                DrawTool.OVAL, DrawTool.ARROW -> {
                                    val type = toolNow.value.shape ?: ShapeType.LINE
                                    val start = Offset(down.position.x / bW, down.position.y / bH)
                                    val id = System.currentTimeMillis()
                                    liveShape = ShapeItem(
                                        id = id, type = type, start = start, end = start,
                                        color = colorNow.value, width = widthNow.value,
                                        filled = filledNow.value
                                    )
                                    down.consume()

                                    var end = start
                                    var ev: PointerEvent = awaitPointerEvent()
                                    while (ev.changes.any { it.pressed }) {
                                        val ch = ev.changes.firstOrNull { it.id == down.id }
                                        if (ch != null && ch.pressed) {
                                            end = snapShape(type, start, Offset(ch.position.x / bW, ch.position.y / bH))
                                            liveShape = liveShape?.copy(end = end)
                                            ch.consume()
                                        }
                                        ev = awaitPointerEvent()
                                    }
                                    val s = liveShape
                                    liveShape = null
                                    if (s != null && (s.end - s.start).getDistance() > 0.004f) {
                                        commit(docState.value.copy(shapes = docState.value.shapes + s.copy(end = end)))
                                    }
                                }

                                DrawTool.TEXT -> {
                                    var moved = false
                                    var last = down.position
                                    var ev: PointerEvent = awaitPointerEvent()
                                    while (ev.changes.any { it.pressed }) {
                                        val ch = ev.changes.firstOrNull { it.id == down.id }
                                        if (ch != null) {
                                            if ((ch.position - last).getDistance() > 8f) moved = true
                                            last = ch.position
                                        }
                                        ev = awaitPointerEvent()
                                    }
                                    if (!moved) {
                                        textDraft = TextDraft(
                                            id = null,
                                            text = "",
                                            at = Offset(last.x / bW, last.y / bH),
                                            color = colorNow.value,
                                            sizeFrac = 0.075f
                                        )
                                    }
                                }

                                DrawTool.SELECT -> {
                                    val handleR = 24.dp.toPx()
                                    val deleteR = 22.dp.toPx()
                                    var mode: TransformMode? = null
                                    val curSel = selNow.value
                                    if (curSel != null) {
                                        val rect = selectionRect(curSel, docState.value, bW, bH)
                                        if (rect != null) {
                                            val rot = selectionRotation(curSel, docState.value)
                                            val c = rect.center
                                            // 左上角圆形删除按钮优先于所有拖动/缩放：点中直接删，不会误拖
                                            if (hasDeleteHandle(curSel) &&
                                                (down.position - deleteHandlePos(rect, rot))
                                                    .getDistance() <= deleteR
                                            ) {
                                                deleteSelection()
                                                return@awaitEachGesture
                                            }
                                            val rotateHandle = rotatePoint(Offset(rect.right, rect.top), c, rot)
                                            val scaleHandle = rotatePoint(Offset(rect.right, rect.bottom), c, rot)
                                            mode = when {
                                                (down.position - rotateHandle).getDistance() <= handleR ->
                                                    TransformMode.ROTATE
                                                (down.position - scaleHandle).getDistance() <= handleR ->
                                                    TransformMode.SCALE
                                                else -> null
                                            }
                                        }
                                    }
                                    if (mode == null) {
                                        selection = hitTest(down.position, docState.value, bW, bH, handleR)
                                        mode = if (selection != null) TransformMode.MOVE else null
                                    }
                                    val activeMode = mode ?: return@awaitEachGesture

                                    val before = docState.value
                                    var changed = false
                                    var lastAngle = 0f
                                    var lastDist = 0f
                                    var inited = false
                                    var ev: PointerEvent = awaitPointerEvent()
                                    while (ev.changes.any { it.pressed }) {
                                        val sel = selection ?: break
                                        val center = selectionCenter(sel, docState.value, bW, bH) ?: break
                                        val pos = ev.changes.firstOrNull { it.id == down.id }?.position
                                            ?: ev.changes.firstOrNull()?.position
                                            ?: down.position

                                        when (activeMode) {
                                            TransformMode.MOVE -> {
                                                val pan = ev.calculatePan()
                                                val zoom = ev.calculateZoom()
                                                if (pan != Offset.Zero) {
                                                    docState.value = moveSelection(
                                                        docState.value, sel, pan.x / bW, pan.y / bH
                                                    )
                                                    changed = true
                                                }
                                                if (zoom != 1f) {
                                                    docState.value = scaleSelection(docState.value, sel, zoom)
                                                    changed = true
                                                }
                                            }

                                            TransformMode.ROTATE -> {
                                                val ang = Math.toDegrees(
                                                    atan2(
                                                        (pos.y - center.y).toDouble(),
                                                        (pos.x - center.x).toDouble()
                                                    )
                                                ).toFloat()
                                                if (!inited) {
                                                    lastAngle = ang
                                                    inited = true
                                                }
                                                var d = ang - lastAngle
                                                if (d > 180f) d -= 360f
                                                if (d < -180f) d += 360f
                                                lastAngle = ang
                                                if (d != 0f) {
                                                    docState.value = rotateSelection(docState.value, sel, d)
                                                    changed = true
                                                }
                                            }

                                            TransformMode.SCALE -> {
                                                val dist = (pos - center).getDistance().coerceAtLeast(1f)
                                                if (!inited) {
                                                    lastDist = dist
                                                    inited = true
                                                }
                                                val f = if (lastDist > 1f) dist / lastDist else 1f
                                                lastDist = dist
                                                if (f != 1f) {
                                                    docState.value = scaleSelection(docState.value, sel, f)
                                                    changed = true
                                                }
                                            }
                                        }
                                        if (changed) ev.changes.forEach { it.consume() }
                                        ev = awaitPointerEvent()
                                    }
                                    if (changed) recordUndo(before)
                                }
                            }
                          } finally {
                            // 手势被打断（切工具/转屏）时也要清掉"正在画"的临时状态，
                            // 否则画板上会留下一条永远不结束的活笔迹
                            liveStroke = null
                            liveShape = null
                            livePoints.clear()
                          }
                        }
                    }
            ) {
                // 1. 背景 + 图片
                Canvas(Modifier.fillMaxSize()) {
                    drawBoardBackground(doc.background)
                    drawBoardImages(doc.images)
                }
                // 2. 墨迹层：离屏合成，橡皮的 Clear 只作用于这一层
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                ) {
                    drawInkLayer(doc.strokes, liveStroke)
                }
                // 3. 图形 + 文字 + 选中框
                Canvas(Modifier.fillMaxSize()) {
                    drawOverlay(doc.shapes, doc.texts, liveShape)
                    if (toolNow.value == DrawTool.SELECT) {
                        selection?.let { drawSelectionBox(it, doc, size.width, size.height) }
                    }
                }
            }

            // 选中后的浮动操作条（只在「选择」工具下出现，画图时不会挡手）
            if (tool == DrawTool.SELECT && selection != null) {
                SelectionBar(
                    selection = selection!!,
                    hasText = (selection as? Selection.Text) != null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                    onEdit = {
                        val sel = selection as? Selection.Text ?: return@SelectionBar
                        val t = docState.value.texts.firstOrNull { it.id == sel.id } ?: return@SelectionBar
                        textDraft = TextDraft(t.id, t.text, t.center, t.color, t.sizeFrac)
                    },
                    onDuplicate = {
                        val sel = selection ?: return@SelectionBar
                        val d = docState.value
                        when (sel) {
                            is Selection.Image -> {
                                val img = d.images.firstOrNull { it.id == sel.id }
                                    ?: return@SelectionBar
                                val copy = img.copy(
                                    id = System.currentTimeMillis(),
                                    center = Offset(
                                        (img.center.x + 0.04f).coerceIn(0f, 1f),
                                        (img.center.y + 0.04f).coerceIn(0f, 1f)
                                    )
                                )
                                commit(d.copy(images = d.images + copy))
                                selection = Selection.Image(copy.id)
                            }
                            is Selection.Shape -> {
                                val s = d.shapes.firstOrNull { it.id == sel.id }
                                    ?: return@SelectionBar
                                val copy = s.copy(
                                    id = System.currentTimeMillis(),
                                    start = s.start + Offset(0.04f, 0.04f),
                                    end = s.end + Offset(0.04f, 0.04f)
                                )
                                commit(d.copy(shapes = d.shapes + copy))
                                selection = Selection.Shape(copy.id)
                            }
                            is Selection.Text -> {
                                val t = d.texts.firstOrNull { it.id == sel.id }
                                    ?: return@SelectionBar
                                val copy = t.copy(
                                    id = System.currentTimeMillis(),
                                    center = t.center + Offset(0.04f, 0.04f)
                                )
                                commit(d.copy(texts = d.texts + copy))
                                selection = Selection.Text(copy.id)
                            }
                        }
                    },
                    onDelete = { deleteSelection() }
                )
            }
            // ── 抽屉入口：浮在画布右下角，不占布局高度 ──
            if (!toolsOpen) {
                // 选中对象时底部会浮出操作条，把入口抬上去，避免两者压在一起
                val selBarVisible = tool == DrawTool.SELECT && selection != null
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = 12.dp,
                            bottom = if (selBarVisible) 62.dp else 12.dp
                        )
                        .clip(RoundedCornerShape(50))
                        .clickable { toolsOpen = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape
                                )
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(tool.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // ── 工具抽屉：遮罩 + 右侧滑出面板 ──
            ToolDrawerOverlay(
                open = toolsOpen,
                onDismiss = { toolsOpen = false }
            ) {
                ToolDrawer(
                    tool = tool,
                    onTool = {
                        tool = it
                        if (it != DrawTool.SELECT) selection = null
                        toolsOpen = false
                    },
                    color = color,
                    recentColors = recentColors,
                    onColor = { pickColor(it) },
                    onCustomColor = { showPicker = true },
                    widthFrac = widthFrac,
                    onWidth = { widthFrac = it },
                    filled = if (tool.shape != null) filled else null,
                    onToggleFilled = { filled = !filled },
                    picking = picking,
                    onEyedropper = {
                        picking = true
                        toolsOpen = false
                    },
                    onAddImage = {
                        toolsOpen = false
                        showAdd = true
                    },
                    onBackground = {
                        toolsOpen = false
                        showBackground = true
                    },
                    onClose = { toolsOpen = false }
                )
            }
        }
    }

    // ── 取色器 ──
    if (showPicker) {
        ColorPickerDialog(
            initial = color,
            recent = recentColors,
            onDismiss = { showPicker = false },
            onPick = {
                pickColor(it)
                showPicker = false
            }
        )
    }

    // ── 背景 ──
    if (showBackground) {
        ModalBottomSheet(onDismissRequest = { showBackground = false }) {
            BackgroundPanel(
                current = doc.background,
                onPick = {
                    docState.value = docState.value.copy(background = it)
                    showBackground = false
                }
            )
        }
    }

    // ── 添加图片 ──
    if (showAdd) {
        ModalBottomSheet(onDismissRequest = { showAdd = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("添加图片", style = MaterialTheme.typography.titleMedium)
                Text(
                    "拼图就用壁纸库里已经有的图，或者从相册导入新图",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        showAdd = false
                        showLibrary = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("从壁纸库添加") }
                Button(
                    onClick = {
                        showAdd = false
                        pickGallery.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("从相册导入") }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // ── 保存方式：存壁纸库 / 导出到相册 ──
    if (showSaveSheet) {
        ModalBottomSheet(onDismissRequest = { showSaveSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("保存作品", style = MaterialTheme.typography.titleMedium)
                Text(
                    "按屏幕分辨率渲染成一张图片",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                SaveTargetRow(
                    title = "存为壁纸",
                    desc = "加入壁纸库，参与桌面自动轮换",
                    onClick = { renderAndSave(toLibrary = true) }
                )
                SaveTargetRow(
                    title = "导出到相册",
                    desc = "保存到手机相册 Pictures/壁纸轮播",
                    onClick = { renderAndSave(toLibrary = false) }
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }

    // ── 壁纸库选择 ──
    if (showLibrary) {
        WallpaperPickerDialog(
            onDismiss = { showLibrary = false },
            onPick = { names ->
                showLibrary = false
                scope.launch {
                    val bmps = withContext(Dispatchers.IO) {
                        names.mapNotNull { decodeFileForBoard(WallpaperStore.file(ctx, it)) }
                    }
                    if (bmps.isEmpty()) {
                        Toast.makeText(ctx, "这些壁纸都无法读取", Toast.LENGTH_SHORT).show()
                    } else {
                        bmps.forEach { addImage(it) }
                        val failed = names.size - bmps.size
                        if (failed > 0) {
                            Toast.makeText(ctx, "有 $failed 张读取失败", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        )
    }

    // ── 文字编辑 ──
    textDraft?.let { draft ->
        TextEditDialog(
            draft = draft,
            onDismiss = { textDraft = null },
            onConfirm = { text, c, size ->
                val d = docState.value
                if (text.isBlank()) {
                    // 改成空内容 = 删掉这条文字，避免留下看不见的透明文字挡住点选
                    if (draft.id != null) {
                        commit(d.copy(texts = d.texts.filterNot { it.id == draft.id }))
                        selection = null
                    }
                    textDraft = null
                    return@TextEditDialog
                }
                if (draft.id == null) {
                    if (text.isNotBlank()) {
                        val item = TextItem(
                            id = System.currentTimeMillis(),
                            text = text,
                            center = draft.at,
                            sizeFrac = size,
                            color = c
                        )
                        commit(d.copy(texts = d.texts + item))
                        selection = Selection.Text(item.id)
                        tool = DrawTool.SELECT
                    }
                } else {
                    commit(
                        d.copy(
                            texts = d.texts.map {
                                if (it.id == draft.id) it.copy(text = text, color = c, sizeFrac = size)
                                else it
                            }
                        )
                    )
                }
                textDraft = null
            },
            onDelete = {
                val id = draft.id
                if (id != null) {
                    commit(docState.value.copy(texts = docState.value.texts.filterNot { it.id == id }))
                    selection = null
                }
                textDraft = null
            }
        )
    }

    // ── 清空确认 ──
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空画板") },
            text = { Text("画板上的笔迹、图形、文字、图片都会清掉（背景保留）。清空后仍可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    commit(DrawDoc(background = docState.value.background))
                    selection = null
                    confirmClear = false
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            }
        )
    }
}

// ── 小控件 ──

@Composable
private fun ToolChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .height(34.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/**
 * 抽屉的遮罩 + 滑出动画。
 *
 * 单独抽成函数不只是为了复用：直接写在 Column 里时，Kotlin 会把 `AnimatedVisibility`
 * 解析成 `ColumnScope.AnimatedVisibility` 扩展（同包三个重载），在 Box 里调用就报
 * "cannot be called with an implicit receiver"。离开 Column 作用域后只剩顶层重载，歧义消失。
 */
@Composable
private fun BoxScope.ToolDrawerOverlay(
    open: Boolean,
    onDismiss: () -> Unit,
    panel: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = open,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.32f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }
    AnimatedVisibility(
        visible = open,
        enter = slideInHorizontally(initialOffsetX = { it }),
        exit = slideOutHorizontally(targetOffsetX = { it }),
        modifier = Modifier.align(Alignment.CenterEnd)
    ) {
        panel()
    }
}

/**
 * 工具抽屉：画笔、颜色、粗细、插图入口全部收在这里。
 *
 * 常驻工具条会随着功能增加不断吃掉画布高度；抽屉不会 —— 以后加功能只是让它变长（可滚动），
 * 画布尺寸永远不变。
 */
@Composable
private fun ToolDrawer(
    tool: DrawTool,
    onTool: (DrawTool) -> Unit,
    color: Color,
    recentColors: List<Color>,
    onColor: (Color) -> Unit,
    onCustomColor: () -> Unit,
    widthFrac: Float,
    onWidth: (Float) -> Unit,
    filled: Boolean?,
    onToggleFilled: () -> Unit,
    picking: Boolean,
    onEyedropper: () -> Unit,
    onAddImage: () -> Unit,
    onBackground: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth(0.86f)
            .widthIn(max = 330.dp),
        shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "工具",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "收起",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            DrawerLabel("画笔与工具")
            DrawTool.values().toList().chunked(2).forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.forEach { t ->
                        ToolChip(t.label, tool == t, Modifier.weight(1f)) { onTool(t) }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            // 实心/描边只对图形有意义，其它工具下不占位置
            if (filled != null) {
                Row(modifier = Modifier.padding(top = 6.dp)) {
                    ToolChip(if (filled) "实心" else "描边", filled) { onToggleFilled() }
                }
            }

            DrawerLabel("颜色")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            2.dp,
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                            CircleShape
                        )
                        .clickable { onCustomColor() }
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "取色器",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onCustomColor() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
                Spacer(Modifier.weight(1f))
                // 吸管：从画布上直接取色（拼图时对齐照片里的颜色特别有用）
                ToolChip("吸管", picking) { onEyedropper() }
            }
            DRAW_PALETTE.chunked(6).forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.forEach { c ->
                        val on = c == color
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (on) 2.5.dp else 1.dp,
                                    color = if (on) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable { onColor(c) }
                        )
                    }
                }
            }
            if (recentColors.isNotEmpty()) {
                Text(
                    "最近",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    recentColors.take(8).forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .clickable { onColor(c) }
                        )
                    }
                }
            }

            DrawerLabel("粗细")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WIDTH_PRESETS.forEach { w ->
                    val on = abs(widthFrac - w) < 0.0005f
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                else Color.Transparent
                            )
                            .clickable { onWidth(w) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size((7 + w * 800).dp.coerceAtMost(22.dp))
                                .clip(CircleShape)
                                .background(
                                    if (on) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                        )
                    }
                }
            }

            DrawerLabel("插入")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAddImage, modifier = Modifier.weight(1f)) {
                    Text("图片")
                }
                OutlinedButton(onClick = onBackground, modifier = Modifier.weight(1f)) {
                    Text("背景")
                }
            }
        }
    }
}

@Composable
private fun DrawerLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 2.dp)
    )
}

@Composable
private fun BarAction(
    label: String,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    val c = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        tint == Color.Unspecified -> MaterialTheme.colorScheme.onSurface
        else -> tint
    }
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = c)
    }
}

@Composable
private fun SelectionBar(
    selection: Selection,
    hasText: Boolean,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        modifier = modifier
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (hasText) {
                TextButton(onClick = onEdit) { Text("编辑") }
            }
            TextButton(onClick = onDuplicate) { Text("复制") }
            TextButton(onClick = onDelete) {
                Text("删除", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun BackgroundPanel(
    current: BoardBackground,
    onPick: (BoardBackground) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("背景", style = MaterialTheme.typography.titleMedium)
        Text(
            "渐变背景适合做语录壁纸，纯色更适合拼图",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text("纯色", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BG_SOLIDS.forEach { (_, bg) ->
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg.top)
                        .border(
                            if (bg == current) 2.dp else 1.dp,
                            if (bg == current) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onPick(bg) }
                )
            }
        }

        Text("渐变", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BG_GRADIENTS.forEach { (_, bg) ->
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(bg.top, bg.bottom)
                            )
                        )
                        .border(
                            if (bg == current) 2.dp else 1.dp,
                            if (bg == current) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onPick(bg) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun TextEditDialog(
    draft: TextDraft,
    onDismiss: () -> Unit,
    onConfirm: (String, Color, Float) -> Unit,
    onDelete: () -> Unit,
) {
    var text by remember(draft) { mutableStateOf(draft.text) }
    var c by remember(draft) { mutableStateOf(draft.color) }
    var size by remember(draft) { mutableFloatStateOf(draft.sizeFrac) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (draft.id == null) "添加文字" else "编辑文字") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("内容，可换行") },
                    minLines = 2,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DRAW_PALETTE.take(8).forEach { pc ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(pc)
                                .border(
                                    if (pc == c) 2.dp else 1.dp,
                                    if (pc == c) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape
                                )
                                .clickable { c = pc }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TEXT_SIZE_PRESETS.forEachIndexed { i, s ->
                        ToolChip(
                            label = listOf("小", "中", "大", "特大")[i],
                            selected = abs(size - s) < 0.001f,
                            onClick = { size = s }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim(), c, size) }) { Text("确定") }
        },
        dismissButton = {
            Row {
                if (draft.id != null) {
                    TextButton(onClick = onDelete) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

// ── 壁纸库选择弹窗 ──

/** 保存方式的一行：标题 + 一句说明，整行可点 */
@Composable
private fun SaveTargetRow(title: String, desc: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(2.dp))
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WallpaperPickerDialog(
    onDismiss: () -> Unit,
    onPick: (List<String>) -> Unit,
) {
    val ctx = LocalContext.current
    val names = remember { Prefs.getWallpaperNames(ctx) }
    // 勾选顺序不影响结果，用集合语义的列表即可
    val selected = remember { mutableStateListOf<String>() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 560.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("从壁纸库选择", style = MaterialTheme.typography.titleMedium)
                Text(
                    "可以一次选多张，点右下角「添加」一起贴上画板",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                if (names.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("壁纸库还是空的", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(names, key = { it }) { n ->
                            LibraryThumb(
                                name = n,
                                selected = n in selected,
                                onClick = {
                                    if (n in selected) selected.remove(n) else selected.add(n)
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onPick(selected.toList()) },
                        enabled = selected.isNotEmpty()
                    ) {
                        Text(
                            if (selected.isEmpty()) "添加" else "添加 ${selected.size} 张"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryThumb(name: String, selected: Boolean, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val bmp by produceState<Bitmap?>(null, name) {
        value = withContext(Dispatchers.IO) {
            BitmapUtil.decodeScaled(WallpaperStore.file(ctx, name).absolutePath, 200)
        }
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(
                if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, shape)
                else Modifier
            )
            .clickable(onClick = onClick)
    ) {
        bmp?.let {
            androidx.compose.foundation.Image(
                bitmap = it.asImageBitmap(),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

// ── 选中框 ──

private fun DrawScope.drawSelectionBox(sel: Selection, doc: DrawDoc, w: Float, h: Float) {
    val rect = selectionRect(sel, doc, w, h) ?: return
    val rot = selectionRotation(sel, doc)
    rotate(degrees = rot, pivot = rect.center) {
        drawRect(
            color = Color(0xFF2196F3),
            topLeft = rect.topLeft,
            size = rect.size,
            style = StrokeStyle(
                width = 1.6.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
            )
        )
    }
    val r = 11.dp.toPx()
    val rh = rotatePoint(Offset(rect.right, rect.top), rect.center, rot)
    val sh = rotatePoint(Offset(rect.right, rect.bottom), rect.center, rot)
    drawCircle(Color.White, r, rh)
    drawCircle(HANDLE_ROTATE, r, rh, style = StrokeStyle(2.4.dp.toPx()))
    drawCircle(Color.White, r, sh)
    drawCircle(HANDLE_SCALE, r, sh, style = StrokeStyle(2.4.dp.toPx()))

    // 左上角圆形删除按钮：图形和图片才有，点一下直接删
    if (hasDeleteHandle(sel)) {
        val dr = 12.dp.toPx()
        val dp = deleteHandlePos(rect, rot)
        drawCircle(Color.White, dr, dp)
        drawCircle(HANDLE_DELETE, dr, dp, style = StrokeStyle(2.4.dp.toPx()))
        val k = dr * 0.42f
        val lw = 2.2.dp.toPx()
        drawLine(
            HANDLE_DELETE,
            Offset(dp.x - k, dp.y - k),
            Offset(dp.x + k, dp.y + k),
            lw,
            StrokeCap.Round
        )
        drawLine(
            HANDLE_DELETE,
            Offset(dp.x - k, dp.y + k),
            Offset(dp.x + k, dp.y - k),
            lw,
            StrokeCap.Round
        )
    }
}

/** 左上角删除按钮只给图形和图片；文字用底部浮动条删 */
private fun hasDeleteHandle(sel: Selection): Boolean =
    sel is Selection.Image || sel is Selection.Shape

/** 删除按钮圆心：未旋转的左上角绕中心旋转后的位置 */
private fun deleteHandlePos(rect: Rect, rot: Float): Offset =
    rotatePoint(rect.topLeft, rect.center, rot)

// ── 几何 ──

private fun snapShape(type: ShapeType, start: Offset, end: Offset): Offset {
    if (type != ShapeType.LINE && type != ShapeType.ARROW) return end
    val dx = end.x - start.x
    val dy = end.y - start.y
    // 接近水平/垂直（约 7° 以内）就吸附，画表格、画边框不会歪
    return when {
        abs(dy) < abs(dx) * 0.12f -> Offset(end.x, start.y)
        abs(dx) < abs(dy) * 0.12f -> Offset(start.x, end.y)
        else -> end
    }
}

private fun rotatePoint(p: Offset, pivot: Offset, deg: Float): Offset {
    if (deg == 0f) return p
    val r = Math.toRadians(deg.toDouble())
    val c = cos(r).toFloat()
    val s = sin(r).toFloat()
    val dx = p.x - pivot.x
    val dy = p.y - pivot.y
    return Offset(pivot.x + dx * c - dy * s, pivot.y + dx * s + dy * c)
}

private fun unrotatePoint(p: Offset, pivot: Offset, deg: Float): Offset =
    rotatePoint(p, pivot, -deg)

private fun imageRectPx(img: PlacedImage, w: Float, h: Float): Rect {
    val dw = img.widthFrac * w
    val dh = dw * img.bitmap.height / img.bitmap.width
    val cx = img.center.x * w
    val cy = img.center.y * h
    return Rect(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f)
}

private fun shapeRectPx(s: ShapeItem, w: Float, h: Float): Rect {
    val x1 = s.start.x * w
    val y1 = s.start.y * h
    val x2 = s.end.x * w
    val y2 = s.end.y * h
    return Rect(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2))
}

private fun textRectPx(t: TextItem, w: Float, h: Float): Rect =
    DrawPaint.textBounds(t, w, h)

private fun selectionRect(sel: Selection, doc: DrawDoc, w: Float, h: Float): Rect? =
    when (sel) {
        is Selection.Image -> doc.images.firstOrNull { it.id == sel.id }?.let { imageRectPx(it, w, h) }
        is Selection.Shape -> doc.shapes.firstOrNull { it.id == sel.id }?.let { shapeRectPx(it, w, h) }
        is Selection.Text -> doc.texts.firstOrNull { it.id == sel.id }?.let { textRectPx(it, w, h) }
    }

private fun selectionRotation(sel: Selection, doc: DrawDoc): Float =
    when (sel) {
        is Selection.Image -> doc.images.firstOrNull { it.id == sel.id }?.rotation ?: 0f
        is Selection.Shape -> doc.shapes.firstOrNull { it.id == sel.id }?.rotation ?: 0f
        is Selection.Text -> doc.texts.firstOrNull { it.id == sel.id }?.rotation ?: 0f
    }

private fun selectionCenter(sel: Selection, doc: DrawDoc, w: Float, h: Float): Offset? =
    selectionRect(sel, doc, w, h)?.center

/** 点选：文字 > 图形 > 图片（跟绘制层级一致），slack 是给手指的容差 */
private fun hitTest(p: Offset, doc: DrawDoc, w: Float, h: Float, slack: Float): Selection? {
    doc.texts.asReversed().forEach { t ->
        val box = textRectPx(t, w, h)
        val local = unrotatePoint(p, box.center, t.rotation)
        if (box.inflate(slack * 0.4f).contains(local)) return Selection.Text(t.id)
    }
    doc.shapes.asReversed().forEach { s ->
        val box = shapeRectPx(s, w, h)
        val local = unrotatePoint(p, box.center, s.rotation)
        val pad = maxOf(slack * 0.6f, s.width * w)
        if (box.inflate(pad).contains(local)) return Selection.Shape(s.id)
    }
    doc.images.asReversed().forEach { img ->
        val box = imageRectPx(img, w, h)
        val local = unrotatePoint(p, box.center, img.rotation)
        if (box.inflate(slack * 0.3f).contains(local)) return Selection.Image(img.id)
    }
    return null
}

// ── 变换（纯函数，方便手势里直接算新 doc）──

private fun moveSelection(doc: DrawDoc, sel: Selection, dx: Float, dy: Float): DrawDoc = when (sel) {
    is Selection.Image -> doc.copy(
        images = doc.images.map {
            if (it.id == sel.id) {
                it.copy(
                    center = Offset(
                        (it.center.x + dx).coerceIn(0f, 1f),
                        (it.center.y + dy).coerceIn(0f, 1f)
                    )
                )
            } else it
        }
    )
    is Selection.Shape -> doc.copy(
        shapes = doc.shapes.map {
            if (it.id == sel.id) {
                it.copy(start = it.start + Offset(dx, dy), end = it.end + Offset(dx, dy))
            } else it
        }
    )
    is Selection.Text -> doc.copy(
        texts = doc.texts.map {
            if (it.id == sel.id) {
                it.copy(
                    center = Offset(
                        (it.center.x + dx).coerceIn(0f, 1f),
                        (it.center.y + dy).coerceIn(0f, 1f)
                    )
                )
            } else it
        }
    )
}

private fun scaleSelection(doc: DrawDoc, sel: Selection, factor: Float): DrawDoc {
    val f = factor.coerceIn(0.5f, 2f)
    return when (sel) {
        is Selection.Image -> doc.copy(
            images = doc.images.map {
                if (it.id == sel.id) it.copy(widthFrac = (it.widthFrac * f).coerceIn(0.04f, 3f))
                else it
            }
        )
        is Selection.Shape -> doc.copy(
            shapes = doc.shapes.map { s ->
                if (s.id != sel.id) s else {
                    val c = s.center
                    s.copy(
                        start = Offset(c.x + (s.start.x - c.x) * f, c.y + (s.start.y - c.y) * f),
                        end = Offset(c.x + (s.end.x - c.x) * f, c.y + (s.end.y - c.y) * f)
                    )
                }
            }
        )
        is Selection.Text -> doc.copy(
            texts = doc.texts.map {
                if (it.id == sel.id) it.copy(sizeFrac = (it.sizeFrac * f).coerceIn(0.015f, 0.5f))
                else it
            }
        )
    }
}

private fun rotateSelection(doc: DrawDoc, sel: Selection, deg: Float): DrawDoc = when (sel) {
    is Selection.Image -> doc.copy(
        images = doc.images.map { if (it.id == sel.id) it.copy(rotation = it.rotation + deg) else it }
    )
    is Selection.Shape -> doc.copy(
        shapes = doc.shapes.map { if (it.id == sel.id) it.copy(rotation = it.rotation + deg) else it }
    )
    is Selection.Text -> doc.copy(
        texts = doc.texts.map { if (it.id == sel.id) it.copy(rotation = it.rotation + deg) else it }
    )
}

// ── 图片解码 ──

/** 从相册读一张图，最长边压到 1600 以内（画板用，太大没必要，也省内存） */
private fun decodeUriForBoard(ctx: Context, uri: Uri, maxSide: Int = 1280): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    } catch (t: Throwable) {
        null
    }
}

/** 从壁纸库文件读一张图，同样压到最长边 1600 以内 */
private fun decodeFileForBoard(file: java.io.File, maxSide: Int = 1280): Bitmap? {
    return try {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    } catch (t: Throwable) {
        null
    }
}
