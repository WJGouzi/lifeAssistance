package com.lifeassistance.core.backup

import com.lifeassistance.core.toolapi.BackupContributor
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupEnvelope(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val payloads: Map<String, String>,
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
        val envelope = BackupEnvelope(
            exportedAtEpochMs = System.currentTimeMillis(),
            payloads = map,
        )
        return json.encodeToString(envelope)
    }

    suspend fun importAllFromJson(rawJson: String) {
        val envelope = json.decodeFromString<BackupEnvelope>(rawJson)
        val byKey = contributors.associateBy { it.key }
        for ((key, payload) in envelope.payloads) {
            byKey[key]?.importJson(payload)
        }
    }
}
