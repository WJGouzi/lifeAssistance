package com.lifeassistance.core.backup

import com.lifeassistance.core.toolapi.BackupContributor
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupEnvelope(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val payloads: Map<String, String>,
    val exportedAt: String? = null,
)

data class NasBackup(
    val exportedAt: Instant,
    val tools: List<ToolBackup>,
)

data class ToolBackup(
    val folderName: String,
    val json: String,
    val markdown: String,
)

@Singleton
class BackupManager @Inject constructor(
    private val contributors: Set<@JvmSuppressWildcards BackupContributor>,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportAllAsJson(): String {
        val map = linkedMapOf<String, String>()
        for (contributor in contributors.sortedBy { it.key }) {
            map[contributor.key] = contributor.exportJson()
        }
        return encodeBackup(Instant.now(), map)
    }

    suspend fun exportForNas(): NasBackup {
        val exportedAt = Instant.now()
        val readableTime = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(exportedAt.atZone(ZoneId.systemDefault()))
        val tools = contributors.sortedBy { it.key }.map { contributor ->
            val payload = contributor.exportJson()
            ToolBackup(
                folderName = contributor.backupFolderName,
                json = encodeBackup(exportedAt, mapOf(contributor.key to payload), readableTime),
                markdown = contributor.renderBackupMarkdown(payload),
            )
        }
        return NasBackup(exportedAt, tools)
    }

    private fun encodeBackup(
        exportedAt: Instant,
        payloads: Map<String, String>,
        readableTime: String? = null,
    ): String =
        json.encodeToString(
            BackupEnvelope(exportedAtEpochMs = exportedAt.toEpochMilli(), payloads = payloads, exportedAt = readableTime),
        )

    suspend fun importAllFromJson(rawJson: String) {
        val envelope = json.decodeFromString<BackupEnvelope>(rawJson)
        val byKey = contributors.associateBy { it.key }
        for ((key, payload) in envelope.payloads) {
            byKey[key]?.importJson(payload)
        }
    }
}
