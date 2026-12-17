package com.lifeassistance.feature.knowledgebase

import com.lifeassistance.core.toolapi.BackupContributor
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KnowledgeBaseBackupContributor @Inject constructor(
    private val prefs: KnowledgeBasePreferences,
) : BackupContributor {
    override val key: String = "knowledge_base"
    override val backupFolderName: String = "知序问答"

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val timeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(ZoneId.systemDefault())

    override suspend fun exportJson(): String =
        json.encodeToString(prefs.exportBackupPayload())

    override fun renderBackupMarkdown(json: String): String {
        val payload = runCatching { this.json.decodeFromString<KbBackupPayload>(json) }
            .getOrElse { return "# 知序问答备份\n\n备份解析失败。\n" }
        return buildString {
            appendLine("# 知序问答对话备份")
            appendLine()
            appendLine("- 会话总数：${payload.conversations.size}")
            appendLine("- 问答总轮次：${payload.conversations.sumOf { it.turns.size }}")
            appendLine()
            for (conv in payload.conversations) {
                if (conv.isBlankSession) continue
                val timeStr = if (conv.updatedAtEpochMs > 0L) {
                    timeFormatter.format(Instant.ofEpochMilli(conv.updatedAtEpochMs))
                } else {
                    "未知时间"
                }
                val modeLabel = if (conv.mode == KbQaSubMode.SEARCH) "关键词快搜" else "AI 提问"
                appendLine("## ${conv.title}")
                appendLine()
                appendLine("- 模式：$modeLabel")
                appendLine("- 更新时间：$timeStr")
                appendLine("- 范围分类：${conv.scopeCategoryId ?: "全库"}")
                if (conv.searchQuery.isNotBlank() && conv.turns.isEmpty()) {
                    appendLine("- 检索词：${conv.searchQuery}")
                }
                if (conv.draftInput.isNotBlank()) {
                    appendLine("- 未发送草稿：${conv.draftInput}")
                }
                appendLine()
                for (turn in conv.turns) {
                    appendLine("### 问：${turn.question}")
                    appendLine()
                    appendLine(turn.content)
                    if (turn.evidence.isNotEmpty()) {
                        appendLine()
                        appendLine("**参考依据：**")
                        turn.evidence.forEachIndexed { idx, ev ->
                            appendLine("- [${idx + 1}] ${ev.title} (${ev.location})")
                        }
                    }
                    appendLine()
                }
            }
        }
    }

    override suspend fun importJson(json: String) {
        val payload = runCatching { this.json.decodeFromString<KbBackupPayload>(json) }.getOrNull() ?: return
        prefs.importBackupPayload(payload)
    }
}
