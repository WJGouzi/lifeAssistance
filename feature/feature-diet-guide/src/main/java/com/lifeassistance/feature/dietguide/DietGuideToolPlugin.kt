package com.lifeassistance.feature.dietguide

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import com.lifeassistance.core.toolapi.BackupContributor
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

object DietGuideRoutes {
    const val TOOL_ID = "diet_guide"
    const val HOME = "diet_guide/home"
}

@Singleton
class DietGuideToolPlugin @Inject constructor(
    private val prefs: DietGuidePreferences,
    private val visibility: ToolVisibility,
) : ToolPlugin {
    override val id = DietGuideRoutes.TOOL_ID
    override val title = "膳食指南"
    override val subtitle = "三餐盲盒 · 营养搭配"
    override val icon = ToolIconType.DIET
    override val startRoute = DietGuideRoutes.HOME
    override val defaultLocked = false
    override val order = 50
    override val homeCardStyle = ToolHomeCardStyle.Status(footerText = "家常三餐")

    override fun observeDailySummary(): Flow<ToolDailySummary> = prefs.summaryCache.map { cache ->
        val badge = when {
            cache.offline -> "离线缓存"
            cache.openedToday -> "已开 · ${cache.activeMealLabel}"
            else -> "待拆盲盒"
        }
        val regionShort = cache.region.removeSuffix("地区").removeSuffix("风味")
        val footer = buildString {
            append(regionShort)
            if (cache.primaryGoal.isNotBlank()) {
                append(" · ").append(cache.primaryGoal)
            }
        }.ifBlank { "家常三餐" }
        ToolDailySummary(
            toolId = id,
            badgeText = badge,
            maskedBadgeText = "今日已备",
            statusFooterOverride = footer,
        )
    }

    override fun registerNavGraph(navGraphBuilder: NavGraphBuilder, navController: NavHostController) {
        navGraphBuilder.toolDestination(startRoute, id, visibility, navController) {
            DietGuideScreen(onExit = { navController.popBackStack() })
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DietGuidePluginModule {
    @Binds
    @IntoSet
    abstract fun bindDietGuidePlugin(impl: DietGuideToolPlugin): ToolPlugin

    @Binds
    @IntoSet
    abstract fun bindDietGuideBackup(impl: DietGuideBackupContributor): BackupContributor
}
