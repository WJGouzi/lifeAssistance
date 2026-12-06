package com.lifeassistance.core.toolapi

/**
 * Contract for modules that participate in local JSON/ZIP backup and WebDAV NAS sync.
 */
interface BackupContributor {
    val key: String
    suspend fun exportJson(): String
    suspend fun importJson(json: String)
}
