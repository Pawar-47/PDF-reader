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
 * Semantic colour tokens for Lucid Docs. Warm ivory paper, charcoal ink and a restrained gold
 * accent; light and dark themes are designed independently rather than inverted.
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
)

private val LightPalette = LucidPalette(
    background = Color(0xFFFAF6EF),
    backgroundSecondary = Color(0xFFF3EDE1),
    card = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFFFFFFF),
    cardMuted = Color(0xFFF5F0E5),
    chrome = Color(0xFFFDFBF6),
    text = Color(0xFF1E2126),
    textSecondary = Color(0xFF6C685F),
    textTertiary = Color(0xFF9C9589),
    divider = Color(0xFFEDE5D6),
    outline = Color(0xFFE3DAC8),
    primary = Color(0xFFC2862B),
    onPrimary = Color(0xFFFFFFFF),
    primarySoft = Color(0xFFFBEEDA),
    onPrimarySoft = Color(0xFF7A4F10),
    gradientStart = Color(0xFFE9B45C),
    gradientEnd = Color(0xFFC7882A),
    onGradient = Color(0xFFFFFFFF),
    accent = Color(0xFFE3A94A),
    accentSoft = Color(0xFFF7E4C0),
    success = Color(0xFF2F9E5F),
    warning = Color(0xFFD98A1B),
    error = Color(0xFFD0483F),
    pdf = Color(0xFFE24C4B),
    epub = Color(0xFF7A55D6),
    word = Color(0xFF2F6BE0),
    slides = Color(0xFFF0763A),
    excel = Color(0xFF2E9E5B),
    scrim = Color(0x66000000),
)

private val DarkPalette = LucidPalette(
    background = Color(0xFF14120F),
    backgroundSecondary = Color(0xFF1A1713),
    card = Color(0xFF201C17),
    surfaceRaised = Color(0xFF272219),
    cardMuted = Color(0xFF26211B),
    chrome = Color(0xFF191612),
    text = Color(0xFFF6F1E7),
    textSecondary = Color(0xFFB6AE9F),
    textTertiary = Color(0xFF8B8375),
    divider = Color(0xFF332D24),
    outline = Color(0xFF3D362B),
    primary = Color(0xFFE9B65C),
    onPrimary = Color(0xFF2A1D06),
    primarySoft = Color(0xFF3A2D16),
    onPrimarySoft = Color(0xFFF5D9A4),
    gradientStart = Color(0xFFE3A94A),
    gradientEnd = Color(0xFFB47F28),
    onGradient = Color(0xFF221605),
    accent = Color(0xFFE9B65C),
    accentSoft = Color(0xFF3A2D16),
    success = Color(0xFF6FC98E),
    warning = Color(0xFFF0B25E),
    error = Color(0xFFF08B7C),
    pdf = Color(0xFFF17F79),
    epub = Color(0xFFAD93EE),
    word = Color(0xFF7EA6F2),
    slides = Color(0xFFF5A271),
    excel = Color(0xFF74C998),
    scrim = Color(0x99000000),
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
    val page = 20.dp
    val touch = 48.dp
    val icon = 22.dp
    val iconLarge = 28.dp
    val tileMin = 108.dp
    val readerMaxWidth = 680.dp
    val sheetMaxWidth = 680.dp

    /** Fixed component heights so equivalent cards and rows always align. */
    val rowHeight = 76.dp
    val tileHeight = 104.dp
    val tileRowHeight = 94.dp
    val heroHeight = 108.dp
    val badge = 46.dp
    val badgeSmall = 32.dp
    val badgeLarge = 52.dp
    val topBar = 56.dp
    val navBar = 66.dp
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
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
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
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 13.sp,
    ),
)

private val LucidShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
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
            secondary = palette.textSecondary,
            onSecondary = palette.card,
            secondaryContainer = palette.cardMuted,
            onSecondaryContainer = palette.text,
            tertiary = palette.accent,
            onTertiary = palette.onPrimary,
            tertiaryContainer = palette.accentSoft,
            onTertiaryContainer = palette.text,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.card,
            onSurface = palette.text,
            surfaceVariant = palette.cardMuted,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.textSecondary,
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
            secondary = palette.textSecondary,
            onSecondary = palette.card,
            secondaryContainer = palette.cardMuted,
            onSecondaryContainer = palette.text,
            tertiary = palette.accent,
            onTertiary = palette.onPrimary,
            tertiaryContainer = palette.accentSoft,
            onTertiaryContainer = palette.text,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.card,
            onSurface = palette.text,
            surfaceVariant = palette.cardMuted,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.textSecondary,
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
