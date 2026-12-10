package com.example.wallpapercarousel.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 品牌色板：靛紫为主色，洋红作点缀（与启动图标 #4F46E5 同一族）。
 *
 * Android 12+ 仍然优先用系统动态取色（跟随用户壁纸），这样桌面和 App 是一套色；
 * 没有动态取色的系统（Android 10 / 11）落到这里的品牌色板上，观感一致。
 */
object BrandColor {
    val Indigo = Color(0xFF4F46E5)
    val Violet = Color(0xFF7C5CFF)
    val Magenta = Color(0xFFD64BC0)

    /** 状态色：运行正常 / 需要注意 */
    val Green = Color(0xFF2FBF71)
    val Amber = Color(0xFFFF9F1C)
    val Red = Color(0xFFFF5A5F)
}

private val LightScheme = lightColorScheme(
    primary = BrandColor.Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E1FF),
    onPrimaryContainer = Color(0xFF16075E),
    inversePrimary = Color(0xFFC3BDFF),
    secondary = Color(0xFF5C5A78),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE5E2F6),
    onSecondaryContainer = Color(0xFF191735),
    tertiary = Color(0xFFB03AAE),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD7F6),
    onTertiaryContainer = Color(0xFF3A0037),
    background = Color(0xFFFAF9FF),
    onBackground = Color(0xFF1A1826),
    surface = Color(0xFFFAF9FF),
    onSurface = Color(0xFF1A1826),
    surfaceVariant = Color(0xFFE7E2F1),
    onSurfaceVariant = Color(0xFF605C77),
    surfaceTint = BrandColor.Indigo,
    inverseSurface = Color(0xFF2F2C3C),
    inverseOnSurface = Color(0xFFF3EFFA),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF7C7896),
    outlineVariant = Color(0xFFDDD8E8),
    surfaceBright = Color(0xFFFFFBFF),
    surfaceDim = Color(0xFFDAD6E6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F1FC),
    surfaceContainer = Color(0xFFEEEAF8),
    surfaceContainerHigh = Color(0xFFE8E4F3),
    surfaceContainerHighest = Color(0xFFE2DEEC),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFC6C0FF),
    onPrimary = Color(0xFF2A1E8C),
    primaryContainer = Color(0xFF4133C9),
    onPrimaryContainer = Color(0xFFE5E0FF),
    inversePrimary = BrandColor.Indigo,
    secondary = Color(0xFFC9C4E4),
    onSecondary = Color(0xFF2F2C48),
    secondaryContainer = Color(0xFF45425F),
    onSecondaryContainer = Color(0xFFE5E1F5),
    tertiary = Color(0xFFFFAFEA),
    onTertiary = Color(0xFF5C0055),
    tertiaryContainer = Color(0xFF8A2C8F),
    onTertiaryContainer = Color(0xFFFFD7F6),
    background = Color(0xFF0E0D16),
    onBackground = Color(0xFFE7E3F2),
    surface = Color(0xFF0E0D16),
    onSurface = Color(0xFFE7E3F2),
    surfaceVariant = Color(0xFF48445C),
    onSurfaceVariant = Color(0xFFB4AFC8),
    surfaceTint = Color(0xFFC6C0FF),
    inverseSurface = Color(0xFFE7E3F2),
    inverseOnSurface = Color(0xFF2F2C3C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF807C96),
    outlineVariant = Color(0xFF35323F),
    surfaceBright = Color(0xFF35323F),
    surfaceDim = Color(0xFF0E0D16),
    surfaceContainerLowest = Color(0xFF09080F),
    surfaceContainerLow = Color(0xFF16151F),
    surfaceContainer = Color(0xFF1A1924),
    surfaceContainerHigh = Color(0xFF25232F),
    surfaceContainerHighest = Color(0xFF302D3C),
)

/**
 * 字号层级：比 Material 默认收紧一档标题、加粗小标题，
 * 让"卡片标题 / 状态 / 辅助说明"三级一眼能分清。
 */
private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp, lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp, lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp, lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp
    ),
    titleSmall = TextStyle(
        fontSize = 14.5.sp, lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(
        fontSize = 13.sp, lineHeight = 17.sp,
        fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp, lineHeight = 15.sp,
        fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp, lineHeight = 14.sp,
        fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp
    ),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> DarkScheme
        else -> LightScheme
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
