package com.lifeassistance.core.toolapi

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Icon identifier for tool cards rendered on the Home Dashboard.
 */
enum class ToolIconType {
    FITNESS,
    TIMER,
    HEALTH,
    UTILITY,
    NEWS,
    KNOWLEDGE,
    DIET,
}

sealed interface ToolHomeCardStyle {
    data object Progress : ToolHomeCardStyle
    data class Status(val footerText: String) : ToolHomeCardStyle
}

/**
 * Lightweight status summary shown on the Home Dashboard card and Today Overview.
 */
data class ToolDailySummary(
    val toolId: String,
    val badgeText: String,
    val maskedBadgeText: String = "今日待完成",
    val completedCount: Int = 0,
    val targetCount: Int = 1,
    val statusFooterOverride: String? = null,
)

/**
 * Contract that every pluggable feature-* tool module implements and binds into [ToolRegistry]
 * via Hilt `@Binds @IntoSet`.
 */
interface ToolPlugin {
    val id: String
    val title: String
    val subtitle: String
    val icon: ToolIconType
    val startRoute: String
    val defaultLocked: Boolean get() = false
    val hasScheduledReminders: Boolean get() = false
    val order: Int get() = 100
    val homeCardStyle: ToolHomeCardStyle get() = ToolHomeCardStyle.Progress

    fun observeDailySummary(): Flow<ToolDailySummary> = flowOf(
        ToolDailySummary(toolId = id, badgeText = "就绪")
    )

    fun registerNavGraph(
        navGraphBuilder: NavGraphBuilder,
        navController: NavHostController,
    )
}
