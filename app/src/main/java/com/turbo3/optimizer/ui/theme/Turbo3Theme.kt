package com.turbo3.optimizer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class AppThemeStyle(val titleVi: String) {
    BANG_LAM("Băng Lam"),
    NGOC_LUC_BAO("Ngọc Lục Bảo"),
    TIM_TINH_VAN("Tím Tinh Vân"),
    HO_PHACH("Hổ Phách"),
    PHA_LE_SANG("Pha Lê Sáng")
}

@Immutable
data class TurboPalette(
    val bg: Color,
    val card: Color,
    val glassBorder: Color,
    val accent: Color,
    val warm: Color,
    val text: Color,
    val subtext: Color,
    val isLight: Boolean = false
)

fun paletteFor(style: AppThemeStyle): TurboPalette = when (style) {
    AppThemeStyle.BANG_LAM -> TurboPalette(
        bg = Color(0xFF060B12),
        card = Color(0x9E131D2B),
        glassBorder = Color(0x33FFFFFF),
        accent = Color(0xFF28D7E8),
        warm = Color(0xFFFF8A3D),
        text = Color(0xFFEAF2F8),
        subtext = Color(0xFF93A8BE)
    )
    AppThemeStyle.NGOC_LUC_BAO -> TurboPalette(
        bg = Color(0xFF05110D),
        card = Color(0x9E0E241C),
        glassBorder = Color(0x33A7FFD8),
        accent = Color(0xFF2CE59B),
        warm = Color(0xFFFFB74D),
        text = Color(0xFFE9FBF3),
        subtext = Color(0xFF90B8A6)
    )
    AppThemeStyle.TIM_TINH_VAN -> TurboPalette(
        bg = Color(0xFF0B0716),
        card = Color(0x9E1B1330),
        glassBorder = Color(0x36E0C3FF),
        accent = Color(0xFFB37BFF),
        warm = Color(0xFFFF6E9C),
        text = Color(0xFFF3ECFF),
        subtext = Color(0xFFA99BC7)
    )
    AppThemeStyle.HO_PHACH -> TurboPalette(
        bg = Color(0xFF120B06),
        card = Color(0x9E271910),
        glassBorder = Color(0x33FFD1A6),
        accent = Color(0xFFFF9E3D),
        warm = Color(0xFFFF5E57),
        text = Color(0xFFFFF2E6),
        subtext = Color(0xFFC2A38A)
    )
    AppThemeStyle.PHA_LE_SANG -> TurboPalette(
        bg = Color(0xFFEEF4FA),
        card = Color(0xCCFFFFFF),
        glassBorder = Color(0x66103050),
        accent = Color(0xFF0088A8),
        warm = Color(0xFFD9651C),
        text = Color(0xFF0D1B2A),
        subtext = Color(0xFF4B627A),
        isLight = true
    )
}

val LocalTurboPalette = staticCompositionLocalOf { paletteFor(AppThemeStyle.BANG_LAM) }

val TurboColors: TurboPalette
    @Composable get() = LocalTurboPalette.current

// Typography tối ưu dấu tiếng Việt (includeFontPadding = true + lineHeight thoáng không cắt dấu mũ/hỏi/ngã)
private val VietnameseTextStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    platformStyle = PlatformTextStyle(includeFontPadding = true)
)

private val VietnameseTypography = Typography(
    headlineSmall = VietnameseTextStyle.copy(
        fontSize = 23.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = VietnameseTextStyle.copy(
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold
    ),
    bodyLarge = VietnameseTextStyle.copy(
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = VietnameseTextStyle.copy(
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = VietnameseTextStyle.copy(
        fontSize = 12.5.sp,
        lineHeight = 18.5.sp
    ),
    labelMedium = VietnameseTextStyle.copy(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Bold
    ),
    labelSmall = VietnameseTextStyle.copy(
        fontSize = 11.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun Turbo3Theme(
    themeStyle: AppThemeStyle = AppThemeStyle.BANG_LAM,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(themeStyle)
    val scheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            secondary = palette.warm,
            background = palette.bg,
            surface = palette.card,
            onPrimary = Color.White,
            onSecondary = Color.White,
            onBackground = palette.text,
            onSurface = palette.text
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            secondary = palette.warm,
            background = palette.bg,
            surface = palette.card,
            onPrimary = Color(0xFF06131A),
            onSecondary = Color(0xFF1B0D04),
            onBackground = palette.text,
            onSurface = palette.text
        )
    }

    CompositionLocalProvider(LocalTurboPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = VietnameseTypography,
            content = content
        )
    }
}
