package com.lifeassistance.feature.shouldercare

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lifeassistance.core.notify.LocalAlarmScheduler
import com.lifeassistance.core.notify.ReminderDiagnostics
import com.lifeassistance.core.notify.ReminderNotificationContent
import com.lifeassistance.core.notify.ReminderRepeatRepository
import com.lifeassistance.core.notify.ReminderRepeatSchedule
import com.lifeassistance.core.notify.ToolReminderHandler
import com.lifeassistance.core.security.PrivacyPreferencesRepository
import com.lifeassistance.core.toolapi.ToolVisibility
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.Closeable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

internal const val SHOULDER_TOOL_ID = "neck_shoulder_care"
private const val REQUEST_BASE = 31_000

internal fun isShoulderRequest(code: Int) = code in REQUEST_BASE until REQUEST_BASE + 24 * 60

internal fun List<ShoulderReminder>.activeSlot(code: Int, hidden: Boolean): ShoulderReminder? =
    if (hidden) null else firstOrNull { it.requestCode == code && it.enabled }

data class ShoulderReminder(
    val id: String,
    val title: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean,
) {
    val timeText: String
        get() = "%02d:%02d".format(hour, minute)

    val requestCode: Int
        get() = REQUEST_BASE + (hour * 60 + minute)

    fun notification(masked: Boolean): ReminderNotificationContent =
        if (masked) {
            ReminderNotificationContent(SHOULDER_TOOL_ID, "生活助手", "你预约的今日习惯打卡时间到了")
        } else {
            ReminderNotificationContent(SHOULDER_TOOL_ID, title.ifBlank { "肩颈活动提醒" }, "休息一下，跟着课程轻轻活动肩颈吧")
        }
}

private val Context.shoulderCareDataStore by preferencesDataStore(name = "shoulder_care_prefs")

@Singleton
class ShoulderCarePreferences @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alarmScheduler: LocalAlarmScheduler,
    private val repeatRepository: ReminderRepeatRepository,
    private val visibility: ToolVisibility,
    private val privacy: PrivacyPreferencesRepository,
) : ToolReminderHandler {
    private val schedulingMutex = Mutex()
    private val selectedPlanKey = stringPreferencesKey("selected_plan_id")
    private val remindersKey = stringPreferencesKey("reminders_v1")

    val repeatSchedule: Flow<ReminderRepeatSchedule> = repeatRepository.observe(SHOULDER_TOOL_ID)

    private val defaultReminders = listOf(
        ShoulderReminder("default_morning", "上午肩颈活动", 10, 30, false),
        ShoulderReminder("default_afternoon", "下午肩颈放松", 15, 30, false),
        ShoulderReminder("default_evening", "晚间舒展放松", 20, 30, false),
    )

    val selectedPlanId: Flow<String> = context.shoulderCareDataStore.data.map { prefs ->
        prefs[selectedPlanKey] ?: ShoulderCareCatalog.plans.first().id
    }

    val reminders: Flow<List<ShoulderReminder>> = context.shoulderCareDataStore.data.map { prefs ->
        val raw = prefs[remindersKey]
        if (raw == null) defaultReminders else decodeReminders(raw)
    }

    override fun handles(requestCode: Int) = isShoulderRequest(requestCode)

    override suspend fun currentDaysMask(): Int = repeatRepository.current(SHOULDER_TOOL_ID).effectiveDaysMask

    override fun beginDelivery(requestCode: Int, scheduledAtMillis: Long?): Closeable? =
        if (handles(requestCode)) visibility.tryStartTask(SHOULDER_TOOL_ID, scheduledAtMillis) else null

    private suspend fun activeSlot(requestCode: Int) =
        reminders.first().activeSlot(requestCode, visibility.isHidden(SHOULDER_TOOL_ID))

    override suspend fun isReminderEnabled(requestCode: Int) = activeSlot(requestCode) != null

    override suspend fun resolveNotificationContent(requestCode: Int, label: String): ReminderNotificationContent? =
        activeSlot(requestCode)?.notification(privacy.settings.first().maskHomeOverview)

    override suspend fun rescheduleAllReminders() = schedulingMutex.withLock {
        val slots = reminders.first()
        syncAlarms(slots, slots, currentDaysMask())
    }

    suspend fun setSelectedPlanId(planId: String) {
        context.shoulderCareDataStore.edit { prefs ->
            prefs[selectedPlanKey] = planId
        }
    }

    suspend fun toggleReminder(id: String, enabled: Boolean) = schedulingMutex.withLock {
        val current = reminders.first()
        val updated = current.map { if (it.id == id) it.copy(enabled = enabled) else it }
        saveAndSync(current, updated)
    }

    /**
     * Adds or updates a reminder. Returns an error message if the target time duplicates another slot.
     */
    suspend fun upsertReminder(
        existingId: String?,
        title: String,
        hour: Int,
        minute: Int,
    ): String? = schedulingMutex.withLock {
        val current = reminders.first()
        if (current.any { it.id != existingId && it.hour == hour && it.minute == minute }) {
            return@withLock "该时刻已有提醒，请选择其他时间。"
        }
        val cleanTitle = title.trim().ifEmpty { "肩颈活动提醒" }
        val updated = if (existingId != null) {
            current.map {
                if (it.id == existingId) it.copy(title = cleanTitle, hour = hour, minute = minute) else it
            }
        } else {
            current + ShoulderReminder(
                id = "custom_${System.currentTimeMillis()}",
                title = cleanTitle,
                hour = hour,
                minute = minute,
                enabled = true,
            )
        }.sortedWith(compareBy<ShoulderReminder> { it.hour }.thenBy { it.minute })
        saveAndSync(current, updated)
        null
    }

    suspend fun setRepeatSchedule(schedule: ReminderRepeatSchedule) = schedulingMutex.withLock {
        repeatRepository.update(SHOULDER_TOOL_ID, schedule)
        val current = reminders.first()
        syncAlarms(current, current, schedule.effectiveDaysMask)
    }

    suspend fun deleteReminder(id: String) = schedulingMutex.withLock {
        val current = reminders.first()
        val updated = current.filterNot { it.id == id }
        saveAndSync(current, updated)
    }

    private suspend fun saveAndSync(
        previous: List<ShoulderReminder>,
        next: List<ShoulderReminder>,
    ) {
        context.shoulderCareDataStore.edit { prefs ->
            prefs[remindersKey] = encodeReminders(next)
        }
        syncAlarms(previous, next, currentDaysMask())
    }

    private fun syncAlarms(previous: List<ShoulderReminder>, next: List<ShoulderReminder>, daysMask: Int) {
        val hidden = visibility.isHidden(SHOULDER_TOOL_ID)
        previous.forEach { old ->
            if (next.activeSlot(old.requestCode, hidden) == null) {
                runCatching { alarmScheduler.cancelDailyReminder(old.requestCode) }
                    .onFailure { Log.e(ReminderDiagnostics.LOG_TAG, "取消肩颈提醒失败 ${old.requestCode}", it) }
            }
        }
        if (hidden) return
        next.filter { it.enabled }.forEach { item ->
            runCatching {
                alarmScheduler.scheduleDailyReminder(
                    requestCode = item.requestCode,
                    hour = item.hour,
                    minute = item.minute,
                    label = item.title,
                    daysMask = daysMask,
                )
            }.onFailure { Log.e(ReminderDiagnostics.LOG_TAG, "登记肩颈提醒失败 ${item.requestCode}", it) }
        }
    }

    private fun encodeReminders(list: List<ShoulderReminder>): String =
        list.joinToString("\n") { r ->
            val safeTitle = r.title.replace("|", " ").replace("\n", " ")
            "${r.id}|$safeTitle|${r.hour}|${r.minute}|${if (r.enabled) 1 else 0}"
        }

    private fun decodeReminders(raw: String): List<ShoulderReminder> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 5) return@mapNotNull null
            val h = parts[2].toIntOrNull() ?: return@mapNotNull null
            val m = parts[3].toIntOrNull() ?: return@mapNotNull null
            ShoulderReminder(
                id = parts[0],
                title = parts[1],
                hour = h.coerceIn(0, 23),
                minute = m.coerceIn(0, 59),
                enabled = parts[4] == "1",
            )
        }.sortedWith(compareBy<ShoulderReminder> { it.hour }.thenBy { it.minute }).toList()
    }
}
