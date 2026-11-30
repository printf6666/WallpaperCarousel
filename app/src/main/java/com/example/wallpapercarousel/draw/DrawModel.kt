package com.example.wallpapercarousel.draw

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color

/**
 * 笔刷类型。
 *
 * 参考 Google 官方 Cahier 示例（androidx.ink）的笔刷划分：钢笔 / 马克笔 / 荧光笔 + 橡皮，
 * 区别只在「不透明度 + 线帽 + 混合方式」，不用各自实现一套笔迹算法，
 * 这样一套平滑引擎就能覆盖全部手感，也不会出现某种笔刷明显更卡的情况。
 */
enum class BrushKind(
    val label: String,
    /** 绘制不透明度（荧光笔要能透出底下的内容） */
    val alpha: Float,
    /** 相对基础粗细的倍率 */
    val widthScale: Float,
) {
    PEN("钢笔", 1f, 1f),
    MARKER("马克笔", 0.92f, 2.1f),
    HIGHLIGHTER("荧光笔", 0.34f, 3.4f),
    ERASER("橡皮", 1f, 3f),
}

/**
 * 一条笔迹。
 *
 * [points] 全是归一化坐标（0..1，相对画板宽高），换屏幕、换分辨率导出都不会错位。
 * [width] 也是相对画板宽度的比例，所以同一份草稿在任何尺寸下粗细都一致。
 */
data class Stroke(
    val points: List<Offset>,
    val color: Color,
    val width: Float,
    val kind: BrushKind = BrushKind.PEN,
)

enum class ShapeType(val label: String) {
    LINE("直线"), RECT("矩形"), OVAL("椭圆"), ARROW("箭头")
}

/**
 * 几何图形：直线 / 矩形 / 椭圆 / 箭头。
 *
 * [start] / [end] 记的是**未旋转**时的包围盒对角点；[rotation] 是绕自身中心的旋转角（度）。
 * 这样"旋转"只是改一个角度，缩放只需要按比例挪两个点，两者互不干扰。
 */
data class ShapeItem(
    val id: Long,
    val type: ShapeType,
    val start: Offset,
    val end: Offset,
    val color: Color,
    val width: Float,
    val filled: Boolean = false,
    val rotation: Float = 0f,
) {
    val center: Offset
        get() = Offset((start.x + end.x) / 2f, (start.y + end.y) / 2f)
}

/** 文字：位置是中心点，[sizeFrac] 是字号占画板宽度的比例（跟着画板一起缩放） */
data class TextItem(
    val id: Long,
    val text: String,
    val center: Offset,
    val sizeFrac: Float,
    val color: Color,
    val rotation: Float = 0f,
    val bold: Boolean = true,
)

/** 贴到画板上的图片：中心 + 宽度比例 + 旋转角，全部相对画板 */
data class PlacedImage(
    val id: Long,
    val bitmap: Bitmap,
    val center: Offset,
    /** 宽度占画板宽度的比例（缩放就是改这个值） */
    val widthFrac: Float,
    /** 绕中心的旋转角度（度） */
    val rotation: Float = 0f,
) {
    fun heightFrac(boardAspect: Float): Float =
        widthFrac * boardAspect * bitmap.height.toFloat() / bitmap.width.toFloat()
}

/** 画板背景：纯色时 top == bottom，否则从上到下线性渐变 */
data class BoardBackground(
    val top: Color = Color.White,
    val bottom: Color = top,
) {
    val isGradient: Boolean get() = top != bottom
}

/** 一整张画板内容；所有编辑都产出新的 DrawDoc，方便撤销/重做 */
data class DrawDoc(
    val strokes: List<Stroke> = emptyList(),
    val shapes: List<ShapeItem> = emptyList(),
    val images: List<PlacedImage> = emptyList(),
    val texts: List<TextItem> = emptyList(),
    val background: BoardBackground = BoardBackground(),
) {
    val isEmpty: Boolean
        get() = strokes.isEmpty() && shapes.isEmpty() && images.isEmpty() && texts.isEmpty()
}

/** 选中对象：图片 / 图形 / 文字（笔迹不支持选中） */
sealed interface Selection {
    data class Image(val id: Long) : Selection
    data class Shape(val id: Long) : Selection
    data class Text(val id: Long) : Selection
}
