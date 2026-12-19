package com.lifeassistance.core.notify

import android.util.Log
import java.io.Closeable
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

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
interface ToolReminderHandler {
    fun handles(requestCode: Int): Boolean

    suspend fun currentDaysMask(): Int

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

/** 请求编号必须且只能归属一个工具。复用现有编号，升级后仍能处理已登记的闹钟。 */
@Singleton
class ReminderDeliveryGuard @Inject constructor(
    private val handlers: Set<@JvmSuppressWildcards ToolReminderHandler>,
) {
    fun handlerFor(requestCode: Int): ToolReminderHandler? =
        handlers.singleOrNull { it.handles(requestCode) }

    suspend fun rescheduleAllReminders() {
        for (handler in handlers) {
            try {
                handler.rescheduleAllReminders()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // 一个工具的数据异常不应阻止其他工具恢复闹钟。
                Log.e(ReminderDiagnostics.LOG_TAG, "重排提醒失败 ${handler.javaClass.simpleName}", error)
            }
        }
    }
}
