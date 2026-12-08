package com.lifeassistance.feature.pctrainer

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import com.lifeassistance.core.notify.ReminderDeliveryGuard
import com.lifeassistance.core.toolapi.BackupContributor
import com.lifeassistance.core.toolapi.ToolDailySummary
import com.lifeassistance.core.toolapi.ToolIconType
import com.lifeassistance.core.toolapi.ToolPlugin
import com.lifeassistance.core.toolapi.ToolVisibility
import com.lifeassistance.core.toolapi.toolDestination
import com.lifeassistance.feature.pctrainer.data.PcTrainerReminderCoordinator
import com.lifeassistance.feature.pctrainer.data.PcTrainerRepository
import com.lifeassistance.feature.pctrainer.ui.PcForceTutorialScreen
import com.lifeassistance.feature.pctrainer.ui.PcPlansScreen
import com.lifeassistance.feature.pctrainer.ui.PcRemindersScreen
import com.lifeassistance.feature.pctrainer.ui.PcTrainerHomeScreen
import com.lifeassistance.feature.pctrainer.ui.PcTrainingActiveScreen
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

object PcTrainerRoutes {
    const val TOOL_ID = "pc_trainer"
    const val HOME = "pc_trainer/home"
    const val PLANS = "pc_trainer/plans"
    const val REMINDERS = "pc_trainer/reminders"
    const val TUTORIAL = "pc_trainer/tutorial"
    const val TRAINING = "pc_trainer/training"
    const val REVEAL_TRAINING_CARD = "reveal_training_card"
    const val OPEN_TRAINING_ACTION = "com.lifeassistance.app.OPEN_PC_TRAINING"
}

@Singleton
class PcTrainerToolPlugin @Inject constructor(
    private val repository: PcTrainerRepository,
    private val visibility: ToolVisibility,
) : ToolPlugin {
    override val id: String = PcTrainerRoutes.TOOL_ID
    override val title: String = "PC 肌训练"
    override val subtitle: String = "科学盆底肌节拍训练 · 零基础引导"
    override val icon: ToolIconType = ToolIconType.FITNESS
    override val startRoute: String = PcTrainerRoutes.HOME
    override val defaultLocked: Boolean = true
    override val hasScheduledReminders: Boolean = true
    override val order: Int = 10

    override fun observeDailySummary(): Flow<ToolDailySummary> = repository.state.map { s ->
        val plan = repository.resolveActivePlan(s)
        if (plan == null) {
            ToolDailySummary(
                toolId = id,
                badgeText = if (s.activePlanId == null) "未选择计划" else "计划待确认",
                maskedBadgeText = "待设定习惯",
                completedCount = 0,
                targetCount = 1,
            )
        } else {
            val trained = s.trainedDaysCount.coerceAtMost(plan.totalDays)
            ToolDailySummary(
                toolId = id,
                badgeText = "${plan.name} · ${trained}/${plan.totalDays}天",
                maskedBadgeText = "习惯进度 ${trained}/${plan.totalDays}",
                completedCount = trained,
                targetCount = plan.totalDays,
            )
        }
    }

    override fun registerNavGraph(
        navGraphBuilder: NavGraphBuilder,
        navController: NavHostController,
    ) {
        navGraphBuilder.toolDestination(PcTrainerRoutes.HOME, id, visibility, navController) {
            PcTrainerHomeScreen(
                onBack = { navController.popBackStack() },
                onOpenPlans = { navController.navigate(PcTrainerRoutes.PLANS) },
                onOpenReminders = { navController.navigate(PcTrainerRoutes.REMINDERS) },
                onOpenTutorial = { navController.navigate(PcTrainerRoutes.TUTORIAL) },
                onStartTraining = { navController.navigate(PcTrainerRoutes.TRAINING) { launchSingleTop = true } },
            )
        }
        navGraphBuilder.toolDestination(PcTrainerRoutes.PLANS, id, visibility, navController) {
            PcPlansScreen(
                onBack = { navController.popBackStack() },
            )
        }
        navGraphBuilder.toolDestination(PcTrainerRoutes.REMINDERS, id, visibility, navController) {
            PcRemindersScreen(
                onBack = { navController.popBackStack() },
            )
        }
        navGraphBuilder.toolDestination(PcTrainerRoutes.TUTORIAL, id, visibility, navController) {
            PcForceTutorialScreen(
                onBack = { navController.popBackStack() },
            )
        }
        navGraphBuilder.toolDestination(PcTrainerRoutes.TRAINING, id, visibility, navController) {
            PcTrainingActiveScreen(
                onExit = { navController.popBackStack() },
                onMinimize = {
                    navController.popBackStack(navController.graph.startDestinationId, inclusive = false)
                    navController.currentBackStackEntry?.savedStateHandle?.set(PcTrainerRoutes.REVEAL_TRAINING_CARD, true)
                },
            )
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PcTrainerPluginModule {
    @Binds
    @IntoSet
    abstract fun bindPcTrainerPlugin(impl: PcTrainerToolPlugin): ToolPlugin

    @Binds
    @IntoSet
    abstract fun bindPcTrainerBackup(impl: PcTrainerRepository): BackupContributor

    @Binds
    @Singleton
    abstract fun bindReminderDeliveryGuard(impl: PcTrainerReminderCoordinator): ReminderDeliveryGuard
}
