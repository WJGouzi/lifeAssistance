package com.lifeassistance.feature.shouldercare

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.lifeassistance.core.notify.ToolReminderHandler
import com.lifeassistance.core.toolapi.ToolDailySummary
import com.lifeassistance.core.toolapi.ToolHomeCardStyle
import com.lifeassistance.core.toolapi.ToolIconType
import com.lifeassistance.core.toolapi.ToolPlugin
import com.lifeassistance.core.toolapi.ToolVisibility
import com.lifeassistance.core.toolapi.toolDestination
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

object ShoulderCareRoutes {
    const val HOME = "shoulder_care/home"
    const val PLANS = "shoulder_care/plans"
    const val PLAN_DETAIL = "shoulder_care/plan/{planId}"
    const val LESSON_DETAIL = "shoulder_care/lesson/{lessonId}"
    const val WORKOUT = "shoulder_care/workout/{planId}"
    const val SETTINGS = "shoulder_care/settings"
    const val REMINDERS = "shoulder_care/reminders"
    const val HANDBOOK = "shoulder_care/handbook"
    const val CHAPTER = "shoulder_care/chapter/{chapterId}"
    const val SYSTEM_ROLE_SETTINGS = "role_settings"
}

@Singleton
class ShoulderCareToolPlugin @Inject constructor(
    private val preferences: ShoulderCarePreferences,
    private val visibility: ToolVisibility,
) : ToolPlugin {
    override val id = SHOULDER_TOOL_ID
    override val title = "肩颈保健"
    override val subtitle = "颈肩放松 · 前侧肌群"
    override val icon = ToolIconType.HEALTH
    override val startRoute = ShoulderCareRoutes.HOME
    override val defaultLocked = false
    override val hasScheduledReminders = true
    override val order = 30
    override val homeCardStyle = ToolHomeCardStyle.Status(footerText = "日常轻柔跟练")

    override fun observeDailySummary(): Flow<ToolDailySummary> = preferences.selectedPlanId.map { planId ->
        val plan = ShoulderCareCatalog.planById(planId)
        ToolDailySummary(
            toolId = id,
            badgeText = plan.name,
            maskedBadgeText = "就绪",
        )
    }

    override fun registerNavGraph(navGraphBuilder: NavGraphBuilder, navController: NavHostController) {
        navGraphBuilder.toolDestination(ShoulderCareRoutes.HOME, id, visibility, navController) {
            ShoulderCareHomeScreen(
                onBack = { navController.popBackStack() },
                onOpenPlans = { navController.navigate(ShoulderCareRoutes.PLANS) },
                onOpenHandbook = { navController.navigate(ShoulderCareRoutes.HANDBOOK) },
                onOpenSettings = { navController.navigate(ShoulderCareRoutes.SETTINGS) },
                onStartWorkout = { planId -> navController.navigate("shoulder_care/workout/$planId") },
            )
        }
        navGraphBuilder.composable(ShoulderCareRoutes.PLANS) {
            ShoulderPlansScreen(
                onBack = { navController.popBackStack() },
                onOpenPlanDetail = { planId -> navController.navigate("shoulder_care/plan/$planId") },
            )
        }
        navGraphBuilder.composable(
            route = ShoulderCareRoutes.PLAN_DETAIL,
            arguments = listOf(navArgument("planId") { type = NavType.StringType }),
        ) { entry ->
            val planId = entry.arguments?.getString("planId") ?: "neck"
            ShoulderPlanDetailScreen(
                planId = planId,
                onBack = { navController.popBackStack() },
                onOpenLesson = { lessonId -> navController.navigate("shoulder_care/lesson/$lessonId") },
                onAppliedPlan = { navController.popBackStack(ShoulderCareRoutes.HOME, inclusive = false) },
            )
        }
        navGraphBuilder.composable(
            route = ShoulderCareRoutes.LESSON_DETAIL,
            arguments = listOf(navArgument("lessonId") { type = NavType.StringType }),
        ) { entry ->
            val lessonId = entry.arguments?.getString("lessonId") ?: "chin"
            ShoulderLessonDetailScreen(
                lessonId = lessonId,
                onBack = { navController.popBackStack() },
            )
        }
        navGraphBuilder.composable(
            route = ShoulderCareRoutes.WORKOUT,
            arguments = listOf(navArgument("planId") { type = NavType.StringType }),
        ) { entry ->
            val planId = entry.arguments?.getString("planId") ?: "neck"
            ShoulderWorkoutScreen(
                planId = planId,
                onExitToHome = { navController.popBackStack(ShoulderCareRoutes.HOME, inclusive = false) },
            )
        }
        navGraphBuilder.composable(ShoulderCareRoutes.SETTINGS) {
            ShoulderSettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenSystemRoleSettings = { navController.navigate(ShoulderCareRoutes.SYSTEM_ROLE_SETTINGS) },
                onOpenReminders = { navController.navigate(ShoulderCareRoutes.REMINDERS) },
            )
        }
        navGraphBuilder.composable(ShoulderCareRoutes.REMINDERS) {
            ShoulderRemindersScreen(
                onBack = { navController.popBackStack() },
            )
        }
        navGraphBuilder.composable(ShoulderCareRoutes.HANDBOOK) {
            ShoulderHandbookScreen(
                onBack = { navController.popBackStack() },
                onOpenChapter = { chapterId -> navController.navigate("shoulder_care/chapter/$chapterId") },
            )
        }
        navGraphBuilder.composable(
            route = ShoulderCareRoutes.CHAPTER,
            arguments = listOf(navArgument("chapterId") { type = NavType.StringType }),
        ) { entry ->
            val chapterId = entry.arguments?.getString("chapterId") ?: "front"
            ShoulderChapterScreen(
                chapterId = chapterId,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ShoulderCarePluginModule {
    @Binds
    @IntoSet
    abstract fun bindShoulderCarePlugin(impl: ShoulderCareToolPlugin): ToolPlugin

    @Binds
    @IntoSet
    abstract fun bindShoulderReminders(impl: ShoulderCarePreferences): ToolReminderHandler
}
