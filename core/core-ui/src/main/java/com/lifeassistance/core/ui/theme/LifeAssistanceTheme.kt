package com.lifeassistance.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val DarkBackground = Color(0xFF0D1117)
private val DarkSurface = Color(0xFF161D26)
private val DarkSurfaceVariant = Color(0xFF1F2937)
private val DarkOutline = Color(0xFF2B3544)

private val LightBackground = Color(0xFFF4F6FA)
private val LightSurface = Color(0xFFFFFFFF)
private val LightSurfaceVariant = Color(0xFFEDF1F7)
private val LightOutline = Color(0xFFD5DEE9)

private val LifeTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 23.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    labelMedium = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun LifeAssistanceTheme(
    themeConfig: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit,
) {
    val isDark = when (themeConfig.mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val accent = themeConfig.accent
    val preset = if (accent == AccentPalette.CUSTOM) AccentPalette.EMERALD else accent
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = preset.primaryDark,
            onPrimary = Color(0xFF051811),
            primaryContainer = preset.primaryDark.copy(alpha = 0.16f),
            onPrimaryContainer = preset.secondaryDark,
            secondary = preset.secondaryDark,
            background = DarkBackground,
            onBackground = Color(0xFFF3F6FA),
            surface = DarkSurface,
            onSurface = Color(0xFFF3F6FA),
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = DarkOutline,
            error = Color(0xFFEF4444),
        )
    } else {
        lightColorScheme(
            primary = preset.primaryLight,
            onPrimary = Color.White,
            primaryContainer = preset.primaryLight.copy(alpha = 0.14f),
            onPrimaryContainer = preset.primaryLight,
            secondary = preset.secondaryLight,
            background = LightBackground,
            onBackground = Color(0xFF0F172A),
            surface = LightSurface,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = Color(0xFF475569),
            outline = LightOutline,
            error = Color(0xFFDC2626),
        )
    }

    val customColor = themeConfig.customAccent.takeIf { accent == AccentPalette.CUSTOM }
    val appliedColorScheme = if (customColor != null) {
        val contrastColor = if (isDark) Color.White else Color.Black
        val primary = readableAccent(customColor, colorScheme.surfaceVariant, contrastColor)
        val secondary = lerp(primary, contrastColor, 0.12f)
        colorScheme.copy(
            primary = primary,
            onPrimary = if (primary.luminance() > 0.179f) Color.Black else Color.White,
            primaryContainer = primary.copy(alpha = if (isDark) 0.16f else 0.14f),
            onPrimaryContainer = secondary,
            secondary = secondary,
            onSecondary = if (secondary.luminance() > 0.179f) Color.Black else Color.White,
        )
    } else {
        colorScheme
    }

    MaterialTheme(
        colorScheme = appliedColorScheme,
        typography = LifeTypography,
        content = content,
    )
}

private fun readableAccent(color: Color, background: Color, contrastColor: Color): Color {
    val backgroundLuminance = background.luminance() + 0.05f
    fun hasContrast(candidate: Color): Boolean {
        val luminance = candidate.luminance() + 0.05f
        return maxOf(luminance, backgroundLuminance) / minOf(luminance, backgroundLuminance) >= 4.5f
    }

    if (hasContrast(color)) return color

    // Find the smallest tone adjustment that keeps accent text readable on the theme surface.
    var lower = 0f
    var upper = 1f
    repeat(8) {
        val fraction = (lower + upper) / 2f
        if (hasContrast(lerp(color, contrastColor, fraction))) {
            upper = fraction
        } else {
            lower = fraction
        }
    }
    return lerp(color, contrastColor, upper)
}
