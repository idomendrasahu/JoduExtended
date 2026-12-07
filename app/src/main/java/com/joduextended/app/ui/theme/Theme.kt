package com.joduextended.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.joduextended.app.data.OnyxThemeMode

@Immutable
data class OnyxPalette(
    val isDark: Boolean,
    val bg: Color,
    val bgBar: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val subCardBg: Color,
    val border: Color,
    val borderSubtle: Color,
    val trackBg: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val textDim: Color,
    val blue: Color,
    val teal: Color,
    val green: Color,
    val amber: Color,
    val rose: Color,
    val purple: Color,
    val neutral: Color,
)

val DarkOnyxPalette = OnyxPalette(
    isDark = true,
    bg = Color(0xFF0B1220),
    bgBar = Color(0xFF090F1B),
    surface = Color(0xFF111A2E),
    surfaceElevated = Color(0xFF17223B),
    subCardBg = Color(0xFF0E1627),
    border = Color(0xFF21304F),
    borderSubtle = Color(0xFF1A2640),
    trackBg = Color(0xFF1D2A45),
    textPrimary = Color(0xFFF8FAFC),
    textMuted = Color(0xFF94A3B8),
    textDim = Color(0xFF64748B),
    blue = Color(0xFF38BDF8),
    teal = Color(0xFF2EE5C8),
    green = Color(0xFF4ADE80),
    amber = Color(0xFFFBBF24),
    rose = Color(0xFFF43F5E),
    purple = Color(0xFFA78BFA),
    neutral = Color(0xFF94A3B8),
)

val WrtTealPalette = OnyxPalette(
    isDark = true,
    bg = Color(0xFF0E1413),
    bgBar = Color(0xFF0C1110),
    surface = Color(0xFF131B19),
    surfaceElevated = Color(0xFF1A2522),
    subCardBg = Color(0xFF101614),
    border = Color(0xFF20302B),
    borderSubtle = Color(0xFF16201C),
    trackBg = Color(0xFF1B2622),
    textPrimary = Color(0xFFE8F4EF),
    textMuted = Color(0xFF93A8A0),
    textDim = Color(0xFF5C7169),
    blue = Color(0xFF5CA9F2),
    teal = Color(0xFF2EE5C8),
    green = Color(0xFF46D97E),
    amber = Color(0xFFF2B24C),
    rose = Color(0xFFF26D5E),
    purple = Color(0xFFA78BFA),
    neutral = Color(0xFF8FA69E),
)

val AmoledOnyxPalette = OnyxPalette(
    isDark = true,
    bg = Color(0xFF000000),
    bgBar = Color(0xFF050505),
    surface = Color(0xFF0A0D14),
    surfaceElevated = Color(0xFF121722),
    subCardBg = Color(0xFF06080D),
    border = Color(0xFF1E2638),
    borderSubtle = Color(0xFF141926),
    trackBg = Color(0xFF181F2E),
    textPrimary = Color(0xFFF8FAFC),
    textMuted = Color(0xFF94A3B8),
    textDim = Color(0xFF64748B),
    blue = Color(0xFF38BDF8),
    teal = Color(0xFF2DD4BF),
    green = Color(0xFF4ADE80),
    amber = Color(0xFFFBBF24),
    rose = Color(0xFFF43F5E),
    purple = Color(0xFFC084FC),
    neutral = Color(0xFF94A3B8),
)

val CyberAmberPalette = OnyxPalette(
    isDark = true,
    bg = Color(0xFF100D08),
    bgBar = Color(0xFF0C0A06),
    surface = Color(0xFF1A150E),
    surfaceElevated = Color(0xFF241D14),
    subCardBg = Color(0xFF14100A),
    border = Color(0xFF33291A),
    borderSubtle = Color(0xFF261E13),
    trackBg = Color(0xFF292115),
    textPrimary = Color(0xFFFAF5EC),
    textMuted = Color(0xFFB5A48B),
    textDim = Color(0xFF7D6E59),
    blue = Color(0xFF60A5FA),
    teal = Color(0xFFFBBF24),
    green = Color(0xFF4ADE80),
    amber = Color(0xFFF59E0B),
    rose = Color(0xFFF43F5E),
    purple = Color(0xFFC084FC),
    neutral = Color(0xFFA89882),
)

val LightOnyxPalette = OnyxPalette(
    isDark = false,
    bg = Color(0xFFF2F5F3),
    bgBar = Color(0xFFFBFCFB),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF7F9F8),
    subCardBg = Color(0xFFF5F8F6),
    border = Color(0xFFD3DDD8),
    borderSubtle = Color(0xFFE8EEEB),
    trackBg = Color(0xFFE3EAE6),
    textPrimary = Color(0xFF0F1B17),
    textMuted = Color(0xFF45584F),
    textDim = Color(0xFF63776E),
    blue = Color(0xFF0284C7),
    teal = Color(0xFF0A7F6E),
    green = Color(0xFF1A8F4C),
    amber = Color(0xFFB45309),
    rose = Color(0xFFC63D2D),
    purple = Color(0xFF6D28D9),
    neutral = Color(0xFF63776E),
)

val LocalOnyxPalette = staticCompositionLocalOf { DarkOnyxPalette }

object OnyxColors {
    val current: OnyxPalette
        @Composable get() = LocalOnyxPalette.current
}

@Composable
fun JoduExtendedTheme(
    themeMode: OnyxThemeMode = OnyxThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val palette = when (themeMode) {
        OnyxThemeMode.SYSTEM -> if (systemDark) DarkOnyxPalette else LightOnyxPalette
        OnyxThemeMode.WRT_NAVY -> DarkOnyxPalette
        OnyxThemeMode.WRT_TEAL -> WrtTealPalette
        OnyxThemeMode.AMOLED_ONYX -> AmoledOnyxPalette
        OnyxThemeMode.CYBER_AMBER -> CyberAmberPalette
        OnyxThemeMode.SLATE_LIGHT -> LightOnyxPalette
    }
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.blue,
            secondary = palette.teal,
            tertiary = palette.purple,
            background = palette.bg,
            surface = palette.surface,
            surfaceVariant = palette.surfaceElevated,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.rose,
        )
    } else {
        lightColorScheme(
            primary = palette.blue,
            secondary = palette.teal,
            tertiary = palette.purple,
            background = palette.bg,
            surface = palette.surface,
            surfaceVariant = palette.surfaceElevated,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.rose,
        )
    }

    CompositionLocalProvider(LocalOnyxPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
