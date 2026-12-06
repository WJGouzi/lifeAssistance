package com.lifeassistance.feature.pctrainer

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.lifeassistance.core.toolapi.ToolDailySummary
import com.lifeassistance.core.toolapi.ToolIconType
import com.lifeassistance.core.toolapi.ToolPlugin
import com.lifeassistance.feature.pctrainer.ui.PcTrainerHomeScreen
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

object PcTrainerRoutes {
    const val HOME = "pc_trainer/home"
}

@Singleton
class PcTrainerToolPlugin @Inject constructor() : ToolPlugin {
    override val id: String = "pc_trainer"
    override val title: String = "PC 肌训练"
    override val subtitle: String = "科学盆底肌节拍训练 · 零基础引导"
    override val icon: ToolIconType = ToolIconType.FITNESS
    override val startRoute: String = PcTrainerRoutes.HOME
    override val defaultLocked: Boolean = true
    override val order: Int = 10

    override fun observeDailySummary(): Flow<ToolDailySummary> = flowOf(
        ToolDailySummary(
            toolId = id,
            badgeText = "今日 0/3 组",
            maskedBadgeText = "今日 0/3 项",
            completedCount = 0,
            targetCount = 3,
        )
    )

    override fun registerNavGraph(
        navGraphBuilder: NavGraphBuilder,
        navController: NavHostController,
    ) {
        navGraphBuilder.composable(PcTrainerRoutes.HOME) {
            PcTrainerHomeScreen(
                onBack = { navController.popBackStack() },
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
}
