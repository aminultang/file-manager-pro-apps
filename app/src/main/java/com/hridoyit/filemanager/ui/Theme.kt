package com.hridoyit.filemanager.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R

enum class AppTheme(@StringRes val label: Int) {
    DEFAULT(R.string.theme_default),
    VIOLET(R.string.theme_violet),
    TEAL(R.string.theme_teal),
    RASPBERRY(R.string.theme_raspberry),
    GRAPHITE(R.string.theme_graphite),
}

enum class ThemeMode(@StringRes val label: Int) {
    LIGHT(R.string.mode_light),
    DARK(R.string.mode_dark),
    SYSTEM(R.string.mode_system),
}

/** Every colour a screen uses. */
data class Palette(
    val brand: List<Color>,
    val accent: List<Color>,
    val page: List<Color>,
    val highlight: List<Color>,
    val art: List<Color>,
    val text: Color,
    val muted: Color,
    val card: Color,
    val nav: Color,
    val line: Color,
    val primary: Color,
    val onAccent: Color,
    val isDark: Boolean,
) {
    val brandBrush: Brush get() = diagonal(brand)
    val accentBrush: Brush get() = Brush.horizontalGradient(accent)
    val pageBrush: Brush get() = Brush.verticalGradient(page)
    val highlightBrush: Brush get() = Brush.horizontalGradient(highlight)
}

fun diagonal(colors: List<Color>): Brush =
    Brush.linearGradient(colors, start = Offset.Zero, end = Offset.Infinite)

fun paletteOf(theme: AppTheme, dark: Boolean): Palette {
    val pair = Palettes.getValue(theme)
    return if (dark) pair.second else pair.first
}

val LocalPalette = staticCompositionLocalOf { Palettes.getValue(AppTheme.DEFAULT).first }

val Anek = FontFamily(
    Font(R.font.anek_bangla_regular, FontWeight.Normal),
    Font(R.font.anek_bangla_medium, FontWeight.Medium),
    Font(R.font.anek_bangla_semibold, FontWeight.SemiBold),
    Font(R.font.anek_bangla_bold, FontWeight.Bold),
    Font(R.font.anek_bangla_extrabold, FontWeight.ExtraBold),
)

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun FileManagerTheme(palette: Palette, content: @Composable () -> Unit) {
    val base = if (palette.isDark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = palette.primary,
        background = palette.page[1],
        onBackground = palette.text,
        surface = palette.card,
        onSurface = palette.text,
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalPalette provides palette,
            LocalContentColor provides palette.text,
            LocalTextStyle provides TextStyle(fontFamily = Anek, fontSize = 16.sp, lineHeight = 21.sp),
            content = content,
        )
    }
}
