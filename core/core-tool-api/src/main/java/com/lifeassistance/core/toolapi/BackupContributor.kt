package com.lifeassistance.core.toolapi

/**
 * Contract for modules that participate in local JSON export and WebDAV backups.
 */
interface BackupContributor {
    val key: String
    val backupFolderName: String
    suspend fun exportJson(): String
    fun renderBackupMarkdown(json: String): String
    suspend fun importJson(json: String)
}
