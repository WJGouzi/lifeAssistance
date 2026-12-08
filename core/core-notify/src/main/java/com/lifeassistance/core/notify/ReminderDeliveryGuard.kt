package com.lifeassistance.core.notify

import java.io.Closeable

/**
 * Tool-specific notification payload resolved right before posting a local reminder.
 */
data class ReminderNotificationContent(
    val toolId: String,
    val title: String,
    val body: String,
)

/**
 * Coordinates reminder state checks, per-tool customized copy resolution,
 * and rescheduling between :core:core-notify and feature modules.
 */
interface ReminderDeliveryGuard {
    /** Reserves this tool for delivery or rejects a suppressed or stale alarm. */
    fun beginDelivery(requestCode: Int, scheduledAtMillis: Long?): Closeable?

    /**
     * Returns true if the reminder slot identified by [requestCode] is still enabled/configured.
     */
    suspend fun isReminderEnabled(requestCode: Int): Boolean

    /**
     * Resolves the tool-customized notification content right before delivery.
     * Return null if the reminder must NOT be delivered right now (e.g., no active training plan).
     */
    suspend fun resolveNotificationContent(requestCode: Int, label: String): ReminderNotificationContent?

    /**
     * Synchronizes all enabled preset and custom reminders with [LocalAlarmScheduler].
     */
    suspend fun rescheduleAllReminders()
}
