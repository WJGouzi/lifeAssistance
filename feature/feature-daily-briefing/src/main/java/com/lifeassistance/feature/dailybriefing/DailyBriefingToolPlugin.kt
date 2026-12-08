package com.lifeassistance.feature.dailybriefing

import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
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

@Singleton
class DailyBriefingToolPlugin @Inject constructor(
    private val readingPreferences: BriefingReadingPreferences,
    private val visibility: ToolVisibility,
) : ToolPlugin {
    override val id = "daily_briefing"
    override val title = "每日简报"
    override val subtitle = "天气 · 油价 · 新闻 · 科技"
    override val icon = ToolIconType.NEWS
    override val startRoute = "daily_briefing/home"
    override val defaultLocked = false
    override val homeCardStyle = ToolHomeCardStyle.Status(footerText = "每日 08:30 更新")

    override fun observeDailySummary(): Flow<ToolDailySummary> = readingPreferences.readToday.map { read ->
        ToolDailySummary(
            toolId = id,
            badgeText = if (read) "今日已阅" else "今日待阅",
            maskedBadgeText = "就绪",
        )
    }

    override fun registerNavGraph(navGraphBuilder: NavGraphBuilder, navController: NavHostController) {
        navGraphBuilder.toolDestination(startRoute, id, visibility, navController) {
            LaunchedEffect(Unit) { visibility.tryStartTask(id)?.use { readingPreferences.recordOpened() } }
            DailyBriefingScreen(title = title, onExit = { navController.popBackStack() })
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DailyBriefingPluginModule {
    @Binds
    @IntoSet
    abstract fun bindDailyBriefingPlugin(impl: DailyBriefingToolPlugin): ToolPlugin
}
