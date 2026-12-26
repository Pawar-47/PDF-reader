package com.luciddocs.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Semantic colour tokens for Lucid Docs. The palette follows the reference blue-on-pearl
 * identity: a clean cool-pearl canvas, translucent glass surfaces with hairline specular borders,
 * deep navy ink and one confident blue accent, with an obsidian-navy dark twin. File-format colours
 * are reserved for document identity.
 */
@Immutable
data class LucidPalette(
    val background: Color,
    val backgroundSecondary: Color,
    val card: Color,
    val surfaceRaised: Color,
    val cardMuted: Color,
    val chrome: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    val outline: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val onPrimarySoft: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val onGradient: Color,
    val accent: Color,
    val accentSoft: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val pdf: Color,
    val epub: Color,
    val word: Color,
    val slides: Color,
    val excel: Color,
    val scrim: Color,
    val glassFillTop: Color,
    val glassFillMid: Color,
    val glassFillBottom: Color,
    val glassSheen: Color,
    val glassBorderStart: Color,
    val glassBorderMid: Color,
    val glassBorderEnd: Color,
    val navFillTop: Color,
    val navFillBottom: Color,
    val navBorderStart: Color,
    val navBorderEnd: Color,
)

private val LightPalette = LucidPalette(
    background = Color(0xFFEEF2F9),
    backgroundSecondary = Color(0xFFE3ECF8),
    card = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFFFFFFF),
    cardMuted = Color(0xFFE4EBF6),
    chrome = Color(0xFFF8FAFF),
    text = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textTertiary = Color(0xFF7B8BA5),
    divider = Color(0xFFDCE3F0),
    outline = Color(0xFFBCC8DC),
    primary = Color(0xFF1D6BFF),
    onPrimary = Color(0xFFFFFFFF),
    primarySoft = Color(0xFFDBEAFE),
    onPrimarySoft = Color(0xFF0F264E),
    gradientStart = Color(0xFF38BDF8),
    gradientEnd = Color(0xFF1D4ED8),
    onGradient = Color(0xFFFFFFFF),
    accent = Color(0xFF0284C7),
    accentSoft = Color(0xFFE0F2FE),
    success = Color(0xFF16A34A),
    warning = Color(0xFFD97706),
    error = Color(0xFFDC2626),
    pdf = Color(0xFFEF4444),
    epub = Color(0xFF7C3AED),
    word = Color(0xFF2563EB),
    slides = Color(0xFFF97316),
    excel = Color(0xFF16A34A),
    scrim = Color(0x99070C17),
    glassFillTop = Color(0xBAFFFFFF),
    glassFillMid = Color(0xB2ECF2FB),
    glassFillBottom = Color(0xBCE1EAF8),
    glassSheen = Color(0x38FFFFFF),
    glassBorderStart = Color(0xCCFFFFFF),
    glassBorderMid = Color(0x2E64748B),
    glassBorderEnd = Color(0x42475569),
    navFillTop = Color(0xCCFFFFFF),
    navFillBottom = Color(0xCFE2EBF9),
    navBorderStart = Color(0xCCFFFFFF),
    navBorderEnd = Color(0x44475569),
)

private val DarkPalette = LucidPalette(
    background = Color(0xFF070C17),
    backgroundSecondary = Color(0xFF0D1628),
    card = Color(0xFF131D30),
    surfaceRaised = Color(0xFF1A263D),
    cardMuted = Color(0xFF1A263D),
    chrome = Color(0xFF0B1322),
    text = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFB8C4D9),
    textTertiary = Color(0xFF8494AE),
    divider = Color(0xFF26344D),
    outline = Color(0xFF3A4C6B),
    primary = Color(0xFF2B84FF),
    onPrimary = Color(0xFFFFFFFF),
    primarySoft = Color(0xFF122C54),
    onPrimarySoft = Color(0xFFDCEBFF),
    gradientStart = Color(0xFF64C8FF),
    gradientEnd = Color(0xFF2B84FF),
    onGradient = Color(0xFFFFFFFF),
    accent = Color(0xFF64C8FF),
    accentSoft = Color(0xFF0E324D),
    success = Color(0xFF4ADE80),
    warning = Color(0xFFFBBF24),
    error = Color(0xFFFF6B6B),
    pdf = Color(0xFFF87171),
    epub = Color(0xFFA78BFA),
    word = Color(0xFF60A5FA),
    slides = Color(0xFFFB923C),
    excel = Color(0xFF4ADE80),
    scrim = Color(0xB3070C17),
    glassFillTop = Color(0x4D2C3A52),
    glassFillMid = Color(0x5C1B2538),
    glassFillBottom = Color(0x6B121A2A),
    glassSheen = Color(0x16FFFFFF),
    glassBorderStart = Color(0x47FFFFFF),
    glassBorderMid = Color(0x17FFFFFF),
    glassBorderEnd = Color(0x28FFFFFF),
    navFillTop = Color(0x663B4961),
    navFillBottom = Color(0x7D1B2436),
    navBorderStart = Color(0x52FFFFFF),
    navBorderEnd = Color(0x26FFFFFF),
)

val LocalLucidPalette = staticCompositionLocalOf { LightPalette }

object LucidTheme {
    val palette: LucidPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalLucidPalette.current
}

/** Spacing, dimensions and component tokens shared by every screen. */
object LucidSpace {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
    val huge = 36.dp
    val page = 16.dp
    val touch = 48.dp
    val icon = 22.dp
    val iconLarge = 28.dp
    val tileMin = 108.dp
    val readerMaxWidth = 680.dp
    val sheetMaxWidth = 620.dp
    val contentMax = 620.dp

    /** Fixed component heights so equivalent cards and rows always align. */
    val rowHeight = 74.dp
    val tileHeight = 104.dp
    val tileRowHeight = 94.dp
    val heroHeight = 184.dp
    val badge = 46.dp
    val badgeSmall = 32.dp
    val badgeLarge = 52.dp
    val topBar = 56.dp
    val navBar = 68.dp
    val fab = 56.dp
    val glassBorder = 1.dp
}

private val LucidTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
    ),
)

private val LucidShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LucidTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val colors = if (darkTheme) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primarySoft,
            onPrimaryContainer = palette.onPrimarySoft,
            secondary = palette.accent,
            onSecondary = palette.card,
            secondaryContainer = palette.cardMuted,
            onSecondaryContainer = palette.text,
            tertiary = palette.accent,
            onTertiary = palette.card,
            tertiaryContainer = palette.accentSoft,
            onTertiaryContainer = palette.text,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.card,
            onSurface = palette.text,
            surfaceVariant = palette.cardMuted,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.card,
            surfaceContainerLow = palette.card,
            surfaceContainer = palette.surfaceRaised,
            surfaceContainerHigh = palette.cardMuted,
            surfaceContainerHighest = palette.cardMuted,
            outline = palette.outline,
            outlineVariant = palette.divider,
            error = palette.error,
            onError = palette.card,
            scrim = palette.scrim,
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primarySoft,
            onPrimaryContainer = palette.onPrimarySoft,
            secondary = palette.accent,
            onSecondary = palette.card,
            secondaryContainer = palette.cardMuted,
            onSecondaryContainer = palette.text,
            tertiary = palette.accent,
            onTertiary = palette.card,
            tertiaryContainer = palette.accentSoft,
            onTertiaryContainer = palette.text,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.card,
            onSurface = palette.text,
            surfaceVariant = palette.cardMuted,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.card,
            surfaceContainerLow = palette.card,
            surfaceContainer = palette.surfaceRaised,
            surfaceContainerHigh = palette.cardMuted,
            surfaceContainerHighest = palette.cardMuted,
            outline = palette.outline,
            outlineVariant = palette.divider,
            error = palette.error,
            onError = palette.onPrimary,
            scrim = palette.scrim,
        )
    }
    CompositionLocalProvider(LocalLucidPalette provides palette) {
        MaterialTheme(
            colorScheme = colors,
            typography = LucidTypography,
            shapes = LucidShapes,
            content = content,
        )
    }
}
