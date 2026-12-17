package com.lifeassistance.feature.knowledgebase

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

object KnowledgeBaseRoutes {
    const val TOOL_ID = "knowledge_base"
    const val HOME = "knowledge_base/home"
}

@Singleton
class KnowledgeBaseToolPlugin @Inject constructor(
    private val prefs: KnowledgeBasePreferences,
    private val visibility: ToolVisibility,
) : ToolPlugin {
    override val id = KnowledgeBaseRoutes.TOOL_ID
    override val title = "知序"
    override val subtitle = "问答 · 检索 · 收藏归档"
    override val icon = ToolIconType.KNOWLEDGE
    override val startRoute = KnowledgeBaseRoutes.HOME
    override val defaultLocked = false
    override val order = 40
    override val homeCardStyle = ToolHomeCardStyle.Status(footerText = "kb.wjlhm.top")

    override fun observeDailySummary(): Flow<ToolDailySummary> = prefs.summaryCache.map { cache ->
        val badge = when {
            !cache.hasSyncedOnce -> "就绪"
            !cache.online -> "离线"
            cache.runningJobs > 0 -> "归档中 ${cache.runningJobs}"
            cache.pendingReviews > 0 -> "待核查 ${cache.pendingReviews}"
            else -> "在线"
        }
        val footerOverride = when {
            !cache.hasSyncedOnce -> null
            !cache.online -> "Mac 服务未连接"
            cache.lanDirect -> "内网直连"
            else -> "kb.wjlhm.top"
        }
        ToolDailySummary(
            toolId = id,
            badgeText = badge,
            maskedBadgeText = "已配置",
            statusFooterOverride = footerOverride,
        )
    }

    override fun registerNavGraph(navGraphBuilder: NavGraphBuilder, navController: NavHostController) {
        navGraphBuilder.toolDestination(startRoute, id, visibility, navController) {
            KnowledgeBaseScreen(onExit = { navController.popBackStack() })
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class KnowledgeBasePluginModule {
    @Binds
    @IntoSet
    abstract fun bindKnowledgeBasePlugin(impl: KnowledgeBaseToolPlugin): ToolPlugin

    @Binds
    @IntoSet
    abstract fun bindKnowledgeBaseBackup(impl: KnowledgeBaseBackupContributor): BackupContributor
}
