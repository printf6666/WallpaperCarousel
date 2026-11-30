package com.example.wallpapercarousel.draw

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as StrokeStyle
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 画板绘制引擎（屏幕和导出共用同一份代码）。
 *
 * 关键点：
 * 1. **笔迹平滑**：折线直接 lineTo 会有明显折角，这里用「相邻两点中点做终点、原始点做控制点」
 *    的二次贝塞尔，一笔就从锯齿变成顺滑曲线 —— 这是手写/签名控件的标准做法。
 * 2. **分层**：背景+图片 / 墨迹 / 图形文字，三层分开画。橡皮用 BlendMode.Clear 只擦墨迹层，
 *    不会把底图擦出洞，导出时用同样的分层合成，所见即所得。
 * 3. 文字用 android.graphics.Paint 画到 nativeCanvas 上，屏幕和导出共用同一套字体度量，
 *    不会出现"屏幕上居中、导出后跑偏"。
 */
object DrawPaint {

    /**
     * 把归一化点列转成一条平滑路径（已按画板像素尺寸换算）。
     * 单点会返回一条极短线段，配合圆头线帽就是一个圆点。
     */
    fun buildStrokePath(points: List<Offset>, w: Float, h: Float): Path {
        val path = Path()
        if (points.isEmpty()) return path
        val first = Offset(points[0].x * w, points[0].y * h)
        path.moveTo(first.x, first.y)
        if (points.size == 1) {
            path.lineTo(first.x + 0.01f, first.y)
            return path
        }
        if (points.size == 2) {
            path.lineTo(points[1].x * w, points[1].y * h)
            return path
        }
        for (i in 1 until points.size - 1) {
            val c = Offset(points[i].x * w, points[i].y * h)
            val next = Offset(points[i + 1].x * w, points[i + 1].y * h)
            path.quadraticBezierTo(c.x, c.y, (c.x + next.x) / 2f, (c.y + next.y) / 2f)
        }
        val last = Offset(points.last().x * w, points.last().y * h)
        path.lineTo(last.x, last.y)
        return path
    }

    // ── 文字：屏幕与导出共用同一套字体度量 ──

    // 每帧都会用到，避免反复 new Paint；导出在 IO 线程，用 ThreadLocal 隔离
    private val paintHolder = ThreadLocal.withInitial { Paint(Paint.ANTI_ALIAS_FLAG) }

    fun paintFor(t: TextItem, boardW: Float): Paint = paintHolder.get()!!.apply {
        color = t.color.toArgb()
        textSize = (t.sizeFrac * boardW).coerceAtLeast(4f)
        typeface = Typeface.create(
            Typeface.DEFAULT,
            if (t.bold) Typeface.BOLD else Typeface.NORMAL
        )
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
        isSubpixelText = true
        isDither = true
    }

    private fun lineHeightOf(p: Paint): Float {
        val fm = p.fontMetrics
        return (fm.descent - fm.ascent) * 1.18f
    }

    /** 文字块（多行）的包围盒，用于点选和选中框 */
    fun textBounds(t: TextItem, boardW: Float, boardH: Float): Rect {
        val p = paintFor(t, boardW)
        val lines = t.text.split('\n')
        var maxW = 0f
        lines.forEach { maxW = max(maxW, p.measureText(it)) }
        val lineH = lineHeightOf(p)
        val totalH = lineH * lines.size
        val cx = t.center.x * boardW
        val cy = t.center.y * boardH
        return Rect(cx - maxW / 2f, cy - totalH / 2f, cx + maxW / 2f, cy + totalH / 2f)
    }
}

private fun blendOf(kind: BrushKind): BlendMode =
    if (kind == BrushKind.ERASER) BlendMode.Clear else BlendMode.SrcOver

/** 画一条笔迹；橡皮必须在离屏图层里画（否则会把背景擦穿） */
fun DrawScope.drawStrokeItem(s: Stroke) {
    if (s.points.isEmpty()) return
    val w = size.width
    val h = size.height
    val px = (s.width * w * s.kind.widthScale).coerceAtLeast(0.6f)
    val alpha = s.kind.alpha
    val blend = blendOf(s.kind)

    if (s.points.size == 1) {
        drawCircle(
            color = s.color,
            radius = px / 2f,
            center = Offset(s.points[0].x * w, s.points[0].y * h),
            alpha = alpha,
            blendMode = blend
        )
        return
    }
    val path = DrawPaint.buildStrokePath(s.points, w, h)
    val style = if (s.kind == BrushKind.HIGHLIGHTER) {
        // 荧光笔用平头，更像真实荧光笔划过的一道
        StrokeStyle(width = px, cap = StrokeCap.Square)
    } else {
        StrokeStyle(width = px, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    drawPath(path = path, color = s.color, alpha = alpha, style = style, blendMode = blend)
}

/** 墨迹层：已提交的笔迹 + 正在画的那一笔 */
fun DrawScope.drawInkLayer(strokes: List<Stroke>, live: Stroke? = null) {
    strokes.forEach { drawStrokeItem(it) }
    live?.let { drawStrokeItem(it) }
}

fun DrawScope.drawBoardBackground(bg: BoardBackground) {
    if (bg.isGradient) {
        drawRect(Brush.verticalGradient(listOf(bg.top, bg.bottom)))
    } else {
        drawRect(bg.top)
    }
}

fun DrawScope.drawBoardImages(images: List<PlacedImage>) {
    val w = size.width
    val h = size.height
    images.forEach { img ->
        val dw = img.widthFrac * w
        val dh = dw * img.bitmap.height / img.bitmap.width
        val cx = img.center.x * w
        val cy = img.center.y * h
        rotate(degrees = img.rotation, pivot = Offset(cx, cy)) {
            drawImage(
                image = img.bitmap.asImageBitmap(),
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(img.bitmap.width, img.bitmap.height),
                dstOffset = IntOffset((cx - dw / 2f).roundToInt(), (cy - dh / 2f).roundToInt()),
                dstSize = IntSize(dw.roundToInt().coerceAtLeast(1), dh.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.Medium
            )
        }
    }
}

fun DrawScope.drawShapeItem(s: ShapeItem) {
    val w = size.width
    val h = size.height
    val x1 = s.start.x * w
    val y1 = s.start.y * h
    val x2 = s.end.x * w
    val y2 = s.end.y * h
    val sw = (s.width * w).coerceAtLeast(0.6f)
    val topLeft = Offset(minOf(x1, x2), minOf(y1, y2))
    val sz = androidx.compose.ui.geometry.Size(abs(x2 - x1), abs(y2 - y1))
    val style = if (s.filled) {
        androidx.compose.ui.graphics.drawscope.Fill
    } else {
        StrokeStyle(sw)
    }

    when (s.type) {
        ShapeType.LINE -> drawLine(
            s.color, Offset(x1, y1), Offset(x2, y2),
            strokeWidth = sw, cap = StrokeCap.Round
        )
        ShapeType.RECT -> drawRect(s.color, topLeft, sz, style = style)
        ShapeType.OVAL -> drawOval(s.color, topLeft, sz, style = style)
        ShapeType.ARROW -> {
            drawLine(s.color, Offset(x1, y1), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
            val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
            val head = max(sw * 4.2f, w * 0.022f)
            listOf(angle - Math.PI / 7, angle + Math.PI / 7).forEach { a ->
                drawLine(
                    s.color,
                    Offset(x2, y2),
                    Offset(x2 - (head * cos(a)).toFloat(), y2 - (head * sin(a)).toFloat()),
                    strokeWidth = sw,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

fun DrawScope.drawShapes(shapes: List<ShapeItem>, live: ShapeItem? = null) {
    shapes.forEach { s ->
        rotate(degrees = s.rotation, pivot = Offset(s.center.x * size.width, s.center.y * size.height)) {
            drawShapeItem(s)
        }
    }
    live?.let { s ->
        rotate(degrees = s.rotation, pivot = Offset(s.center.x * size.width, s.center.y * size.height)) {
            drawShapeItem(s)
        }
    }
}

fun DrawScope.drawTextItem(t: TextItem) {
    if (t.text.isBlank()) return
    val w = size.width
    val h = size.height
    val cx = t.center.x * w
    val cy = t.center.y * h
    val p = DrawPaint.paintFor(t, w)
    val lines = t.text.split('\n')
    val fm = p.fontMetrics
    val lineH = (fm.descent - fm.ascent) * 1.18f
    val totalH = lineH * lines.size
    rotate(degrees = t.rotation, pivot = Offset(cx, cy)) {
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            var baseline = cy - totalH / 2f - fm.ascent
            lines.forEach { line ->
                native.drawText(line, cx, baseline, p)
                baseline += lineH
            }
        }
    }
}

fun DrawScope.drawTexts(texts: List<TextItem>) {
    texts.forEach { drawTextItem(it) }
}

/** 图形 + 文字（都在墨迹之上） */
fun DrawScope.drawOverlay(
    shapes: List<ShapeItem>,
    texts: List<TextItem>,
    liveShape: ShapeItem? = null,
) {
    drawShapes(shapes, liveShape)
    drawTexts(texts)
}
