package com.lifeassistance.feature.dailybriefing

import androidx.compose.runtime.remember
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
    override val id = briefingTool
    override val title = "每日简报"
    override val subtitle = "天气 · 油价 · 新闻 · 科技"
    override val icon = ToolIconType.NEWS
    override val startRoute = "daily_briefing/home"
    override val defaultLocked = false
    override val homeCardStyle = ToolHomeCardStyle.Status(footerText = "按计划更新")

    override fun observeDailySummary(): Flow<ToolDailySummary> = readingPreferences.badge.map { badge ->
        // 已读或尚无简报时角标留空，首页不显示。
        ToolDailySummary(
            toolId = id,
            badgeText = badge.orEmpty(),
            maskedBadgeText = "就绪",
        )
    }

    override fun registerNavGraph(navGraphBuilder: NavGraphBuilder, navController: NavHostController) {
        navGraphBuilder.toolDestination(startRoute, id, visibility, navController) {
            DailyBriefingScreen(onExit = { navController.popBackStack() }, onViewed = ::markRead)
        }
        navGraphBuilder.toolDestination("${BriefingLink.route}/{source}/{file}", id, visibility, navController) {
            val url = remember {
                val args = navController.currentBackStackEntry?.arguments
                val source = args?.getString("source").orEmpty()
                val file = args?.getString("file").orEmpty()
                val prefix = if (testDirectory.matches(source)) "$source/" else ""
                if (archiveName.matches(file)) "${latestBriefingUrl}${prefix}archive/$file" else latestBriefingUrl
            }
            DailyBriefingScreen(onExit = { navController.popBackStack() }, onViewed = ::markRead, initialUrl = url)
        }
    }

    private suspend fun markRead(issue: BriefingIssue) {
        visibility.tryStartTask(id)?.use { readingPreferences.update(issue, viewed = true) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DailyBriefingPluginModule {
    @Binds
    @IntoSet
    abstract fun bindDailyBriefingPlugin(impl: DailyBriefingToolPlugin): ToolPlugin
}
