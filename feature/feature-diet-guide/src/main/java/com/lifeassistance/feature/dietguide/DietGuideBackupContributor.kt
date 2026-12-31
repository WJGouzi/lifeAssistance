package com.lifeassistance.feature.dietguide

import com.lifeassistance.core.toolapi.BackupContributor
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DietGuideBackupContributor @Inject constructor(
    private val prefs: DietGuidePreferences,
) : BackupContributor {
    override val key: String = "diet_guide"
    override val backupFolderName: String = "膳食指南"

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun exportJson(): String =
        json.encodeToString(prefs.exportBackupPayload())

    override fun renderBackupMarkdown(json: String): String {
        val payload = runCatching { this.json.decodeFromString<DietBackupPayload>(json) }
            .getOrElse { return "# 膳食指南备份\n\n备份解析失败。\n" }
        return buildString {
            appendLine("# 膳食指南备份")
            appendLine()
            appendLine("- 地区/口味：${payload.profile.region}")
            appendLine("- 健康诉求：${payload.profile.goals.joinToString("、").ifBlank { "未设置" }}")
            appendLine("- 忌口过敏源：${payload.profile.restrictions.joinToString("、").ifBlank { "无" }}")
            appendLine("- 用餐人数：${payload.profile.servings}")
            appendLine("- 烹饪难度：${payload.profile.difficulty}")
            appendLine("- 收藏菜谱数：${payload.favorites.size}")
            appendLine("- 历史盲盒天数：${payload.savedDays.size}")
            appendLine("- 本地新增常识类别条数：${payload.customKnowledge.size}")
        }
    }

    override suspend fun importJson(json: String) {
        val payload = runCatching { this.json.decodeFromString<DietBackupPayload>(json) }.getOrNull() ?: return
        prefs.importBackupPayload(payload)
    }
}
