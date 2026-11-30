package com.example.wallpapercarousel.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

/** 常用色：黑白灰 + 一组饱和度较高、适合当壁纸配色的颜色 */
val DRAW_PALETTE = listOf(
    Color(0xFF111111), Color(0xFFFFFFFF), Color(0xFF9E9E9E),
    Color(0xFFE53935), Color(0xFFFB8C00), Color(0xFFFDD835),
    Color(0xFF43A047), Color(0xFF00ACC1), Color(0xFF1E88E5),
    Color(0xFF5E35B1), Color(0xFFD81B60), Color(0xFF6D4C41),
)

/**
 * HSV 取色器：饱和度/明度方块 + 色相条 + hex 输入 + 预设/最近颜色。
 *
 * 比原来只有 9 个固定色点强得多 —— 做壁纸时经常需要和图片里某个颜色对齐，
 * 这时能直接输入 hex 或者拖一个精确的颜色就很关键。
 */
@Composable
fun ColorPickerDialog(
    initial: Color,
    recent: List<Color> = emptyList(),
    onDismiss: () -> Unit,
    onPick: (Color) -> Unit,
) {
    val hsv = remember(initial) {
        val arr = FloatArray(3)
        android.graphics.Color.colorToHSV(initial.toArgbInt(), arr)
        arr
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    var hexText by remember { mutableStateOf(hexOf(Color.hsv(hue, sat, value))) }

    val color = Color.hsv(hue, sat, value)

    fun applyColor(c: Color) {
        val arr = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgbInt(), arr)
        hue = arr[0]
        sat = arr[1]
        value = arr[2]
        hexText = hexOf(c)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("选择颜色", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))

                // 饱和度（横）× 明度（纵）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                fun set(p: Offset) {
                                    sat = (p.x / size.width).coerceIn(0f, 1f)
                                    value = (1f - p.y / size.height).coerceIn(0f, 1f)
                                    hexText = hexOf(Color.hsv(hue, sat, value))
                                }
                                set(down.position)
                                down.consume()
                                do {
                                    val e = awaitPointerEvent()
                                    e.changes.firstOrNull()?.let {
                                        if (it.pressed) {
                                            set(it.position)
                                            it.consume()
                                        }
                                    }
                                } while (e.changes.any { it.pressed })
                            }
                        }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        val p = Offset(sat * size.width, (1f - value) * size.height)
                        drawCircle(Color.Black.copy(alpha = 0.35f), 9.dp.toPx(), p, style = Stroke(3.dp.toPx()))
                        drawCircle(Color.White, 8.dp.toPx(), p, style = Stroke(2.dp.toPx()))
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 色相条
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                fun set(p: Offset) {
                                    hue = (p.x / size.width).coerceIn(0f, 0.9999f) * 360f
                                    hexText = hexOf(Color.hsv(hue, sat, value))
                                }
                                set(down.position)
                                down.consume()
                                do {
                                    val e = awaitPointerEvent()
                                    e.changes.firstOrNull()?.let {
                                        if (it.pressed) {
                                            set(it.position)
                                            it.consume()
                                        }
                                    }
                                } while (e.changes.any { it.pressed })
                            }
                        }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(
                            Brush.horizontalGradient(
                                (0..12).map { Color.hsv(it * 30f % 360f, 1f, 1f) }
                            )
                        )
                        val x = (hue / 360f) * size.width
                        drawCircle(Color.White, size.height * 0.5f, Offset(x, size.height / 2f), style = Stroke(3.dp.toPx()))
                        drawCircle(Color.Black.copy(alpha = 0.3f), size.height * 0.5f, Offset(x, size.height / 2f), style = Stroke(1.dp.toPx()))
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { raw ->
                            val t = raw.uppercase().filter { it in "0123456789ABCDEF#" }.take(7)
                            hexText = t
                            parseHex(t)?.let { c ->
                                val arr = FloatArray(3)
                                android.graphics.Color.colorToHSV(c.toArgbInt(), arr)
                                hue = arr[0]
                                sat = arr[1]
                                value = arr[2]
                            }
                        },
                        singleLine = true,
                        label = { Text("色值") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text("预设", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DRAW_PALETTE.take(6).forEach { c -> SwatchDot(c, c == color) { applyColor(c) } }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DRAW_PALETTE.drop(6).forEach { c -> SwatchDot(c, c == color) { applyColor(c) } }
                }

                if (recent.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text("最近使用", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        recent.take(6).forEach { c -> SwatchDot(c, c == color) { applyColor(c) } }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    TextButton(onClick = { onPick(color) }) { Text("使用") }
                }
            }
        }
    }
}

@Composable
private fun SwatchDot(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    )
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255).roundToInt(), (red * 255).roundToInt(),
    (green * 255).roundToInt(), (blue * 255).roundToInt()
)

fun hexOf(c: Color): String {
    val argb = c.toArgbInt()
    return String.format("#%06X", 0xFFFFFF and argb)
}

fun parseHex(raw: String): Color? {
    val s = raw.removePrefix("#")
    if (s.length != 6) return null
    val v = s.toLongOrNull(16) ?: return null
    return Color((0xFF000000L or v).toInt())
}
