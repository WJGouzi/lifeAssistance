package com.lifeassistance.feature.shouldercare

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lifeassistance.core.notify.LocalAlarmScheduler
import com.lifeassistance.core.notify.ReminderRepeatRepository
import com.lifeassistance.core.notify.ReminderRepeatSchedule
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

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
        get() = 31_000 + (hour * 60 + minute)
}

private val Context.shoulderCareDataStore by preferencesDataStore(name = "shoulder_care_prefs")

@Singleton
class ShoulderCarePreferences @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alarmScheduler: LocalAlarmScheduler,
    private val repeatRepository: ReminderRepeatRepository,
) {
    private val toolId = "neck_shoulder_care"
    private val selectedPlanKey = stringPreferencesKey("selected_plan_id")
    private val remindersKey = stringPreferencesKey("reminders_v1")

    val repeatSchedule: Flow<ReminderRepeatSchedule> = repeatRepository.observe(toolId)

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

    suspend fun setSelectedPlanId(planId: String) {
        context.shoulderCareDataStore.edit { prefs ->
            prefs[selectedPlanKey] = planId
        }
    }

    suspend fun toggleReminder(id: String, enabled: Boolean) {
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
    ): String? {
        val current = reminders.first()
        if (current.any { it.id != existingId && it.hour == hour && it.minute == minute }) {
            return "该时刻已有提醒，请选择其他时间。"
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
        return null
    }

    suspend fun setRepeatSchedule(schedule: ReminderRepeatSchedule) {
        repeatRepository.update(toolId, schedule)
        val current = reminders.first()
        saveAndSync(current, current, schedule.effectiveDaysMask)
    }

    suspend fun deleteReminder(id: String) {
        val current = reminders.first()
        val updated = current.filterNot { it.id == id }
        saveAndSync(current, updated)
    }

    private suspend fun saveAndSync(
        previous: List<ShoulderReminder>,
        next: List<ShoulderReminder>,
        daysMaskOverride: Int? = null,
    ) {
        val daysMask = daysMaskOverride ?: repeatRepository.current(toolId).effectiveDaysMask
        context.shoulderCareDataStore.edit { prefs ->
            prefs[remindersKey] = encodeReminders(next)
        }
        previous.forEach { old ->
            if (next.none { it.requestCode == old.requestCode && it.enabled }) {
                runCatching { alarmScheduler.cancelDailyReminder(old.requestCode) }
            }
        }
        next.filter { it.enabled }.forEach { item ->
            runCatching {
                alarmScheduler.scheduleDailyReminder(
                    requestCode = item.requestCode,
                    hour = item.hour,
                    minute = item.minute,
                    label = item.title,
                    daysMask = daysMask,
                )
            }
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
