package com.jeiel.daddylog.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jeiel.daddylog.R

/**
 * 사진관의 색. 피부와 머리카락 색이 달라 보이지 않도록 바탕은 색기 없는 회색으로만 두고,
 * 색은 '맞았다'(match)와 '챙길 때'(soon), '지우기·어긋남'(over)에만 쓴다. 색 옆에는 늘 글이나 아이콘을 둔다.
 */
@Immutable
data class Ink(
    val paper: Color,
    val sheet: Color,
    val ink: Color,
    val soft: Color,
    val line: Color,
    val fill: Color,
    val onInk: Color,
    val match: Color,
    val soon: Color,
    val over: Color,
)

private val Light = Ink(
    paper = Color(0xFFEDEDEC), sheet = Color(0xFFFAFAF9), ink = Color(0xFF1E2022), soft = Color(0xFF5B5E61),
    line = Color(0xFFD2D2D0), fill = Color(0xFFDFDFDD), onInk = Color(0xFFFFFFFF),
    match = Color(0xFF00695C), soon = Color(0xFF8A5200), over = Color(0xFFB3261E),
)

private val Dark = Ink(
    paper = Color(0xFF161718), sheet = Color(0xFF202224), ink = Color(0xFFEDEDEB), soft = Color(0xFFA9ABAD),
    line = Color(0xFF35383A), fill = Color(0xFF2D3032), onInk = Color(0xFF161718),
    match = Color(0xFF4FC3B1), soon = Color(0xFFF0B455), over = Color(0xFFF59087),
)

val LocalInk = staticCompositionLocalOf { Light }

val Sans = FontFamily(
    Font(R.font.sans_regular, FontWeight.Normal),
    Font(R.font.sans_bold, FontWeight.Bold),
)

/** 숫자 폭을 같게 해 숫자의 자릿수가 줄마다 맞는다. */
private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Sans, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, fontFeatureSettings = "tnum")

private val Type = Typography(
    displaySmall = style(34, 42, FontWeight.Bold),
    headlineMedium = style(28, 36, FontWeight.Bold),
    headlineSmall = style(23, 31, FontWeight.Bold),
    titleLarge = style(20, 28, FontWeight.Bold),
    titleMedium = style(17, 24, FontWeight.Bold),
    titleSmall = style(15, 21, FontWeight.Bold),
    bodyLarge = style(17, 25),
    bodyMedium = style(15, 22),
    bodySmall = style(13, 19),
    labelLarge = style(16, 22, FontWeight.Bold),
    labelMedium = style(13, 18, FontWeight.Bold),
    labelSmall = style(12, 16, FontWeight.Bold),
)

@Composable
fun LogTheme(dark: Boolean, content: @Composable () -> Unit) {
    val ink = if (dark) Dark else Light
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = ink.ink, onPrimary = ink.onInk, primaryContainer = ink.fill, onPrimaryContainer = ink.ink,
        secondary = ink.ink, onSecondary = ink.onInk, secondaryContainer = ink.fill, onSecondaryContainer = ink.ink,
        tertiary = ink.match, onTertiary = ink.onInk,
        background = ink.paper, onBackground = ink.ink, surface = ink.sheet, onSurface = ink.ink,
        surfaceVariant = ink.fill, onSurfaceVariant = ink.soft, surfaceTint = ink.sheet,
        surfaceContainerLowest = ink.sheet, surfaceContainerLow = ink.sheet, surfaceContainer = ink.sheet,
        surfaceContainerHigh = ink.sheet, surfaceContainerHighest = ink.fill,
        inverseSurface = ink.ink, inverseOnSurface = ink.onInk, inversePrimary = ink.onInk,
        outline = ink.soft, outlineVariant = ink.line, error = ink.over, onError = ink.onInk,
    )
    CompositionLocalProvider(LocalInk provides ink) {
        MaterialTheme(colorScheme = scheme, typography = Type, content = content)
    }
}
