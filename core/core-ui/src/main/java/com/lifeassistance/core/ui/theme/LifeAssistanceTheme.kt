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

private val DarkBackground = Color(0xFF0B0F17)
private val DarkSurface = Color(0xFF131926)
private val DarkSurfaceVariant = Color(0xFF1B2335)
private val DarkOutline = Color(0xFF283248)

private val LightBackground = Color(0xFFF6F8FB)
private val LightSurface = Color(0xFFFFFFFF)
private val LightSurfaceVariant = Color(0xFFEEF2F7)
private val LightOutline = Color(0xFFD6DEE9)

private val LifeTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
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
            onPrimary = Color(0xFF06130E),
            primaryContainer = accent.primaryDark.copy(alpha = 0.18f),
            onPrimaryContainer = accent.secondaryDark,
            secondary = accent.secondaryDark,
            background = DarkBackground,
            onBackground = Color(0xFFF1F5F9),
            surface = DarkSurface,
            onSurface = Color(0xFFF1F5F9),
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
