package com.lifeassistance.core.ui.theme

import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    DARK("深邃暗夜"),
    LIGHT("极简浅色"),
    SYSTEM("跟随系统"),
}

enum class AccentPalette(
    val label: String,
    val primaryDark: Color = Color.Unspecified,
    val primaryLight: Color = Color.Unspecified,
    val secondaryDark: Color = Color.Unspecified,
    val secondaryLight: Color = Color.Unspecified,
) {
    EMERALD(
        label = "翡翠绿",
        primaryDark = Color(0xFF10B981),
        primaryLight = Color(0xFF059669),
        secondaryDark = Color(0xFF34D399),
        secondaryLight = Color(0xFF10B981),
    ),
    TECH_BLUE(
        label = "科技蓝",
        primaryDark = Color(0xFF38BDF8),
        primaryLight = Color(0xFF0284C7),
        secondaryDark = Color(0xFF60A5FA),
        secondaryLight = Color(0xFF2563EB),
    ),
    AMBER(
        label = "琥珀金",
        primaryDark = Color(0xFFF59E0B),
        primaryLight = Color(0xFFD97706),
        secondaryDark = Color(0xFFFBBF24),
        secondaryLight = Color(0xFFF59E0B),
    ),
    VIOLET(
        label = "紫罗兰",
        primaryDark = Color(0xFFA78BFA),
        primaryLight = Color(0xFF7C3AED),
        secondaryDark = Color(0xFFC084FC),
        secondaryLight = Color(0xFF8B5CF6),
    ),
    CUSTOM(label = "自定义"),
}

data class ThemeConfig(
    val mode: ThemeMode = ThemeMode.DARK,
    val accent: AccentPalette = AccentPalette.EMERALD,
    val customAccent: Color? = null,
)
