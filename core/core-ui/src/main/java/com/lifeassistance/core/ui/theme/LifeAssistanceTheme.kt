package com.lifeassistance.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accent.primaryDark,
            onPrimary = Color(0xFF051811),
            primaryContainer = accent.primaryDark.copy(alpha = 0.16f),
            onPrimaryContainer = accent.secondaryDark,
            secondary = accent.secondaryDark,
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
            primary = accent.primaryLight,
            onPrimary = Color.White,
            primaryContainer = accent.primaryLight.copy(alpha = 0.14f),
            onPrimaryContainer = accent.primaryLight,
            secondary = accent.secondaryLight,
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

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LifeTypography,
        content = content,
    )
}
