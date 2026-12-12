package com.lifeassistance.core.notify

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

enum class ReminderRepeatMode(val label: String) {
    EVERY_DAY("每天"),
    WORKDAYS("工作日"),
    CUSTOM("自定义时间"),
}

data class ReminderRepeatSchedule(
    val mode: ReminderRepeatMode = ReminderRepeatMode.EVERY_DAY,
    val customDaysMask: Int = ALL_DAYS_MASK,
) {
    val effectiveDaysMask: Int
        get() = when (mode) {
            ReminderRepeatMode.EVERY_DAY -> ALL_DAYS_MASK
            ReminderRepeatMode.WORKDAYS -> WORKDAYS_MASK
            ReminderRepeatMode.CUSTOM -> customDaysMask.takeIf { it and ALL_DAYS_MASK != 0 } ?: ALL_DAYS_MASK
        }

    val topBarLabel: String
        get() = when (mode) {
            ReminderRepeatMode.EVERY_DAY -> "每天"
            ReminderRepeatMode.WORKDAYS -> "工作日"
            ReminderRepeatMode.CUSTOM -> {
                val mask = effectiveDaysMask
                when (mask) {
                    ALL_DAYS_MASK -> "每天"
                    WORKDAYS_MASK -> "工作日"
                    else -> {
                        val names = listOf("一", "二", "三", "四", "五", "六", "日")
                        val picked = (0..6).filter { (mask and (1 shl it)) != 0 }.map { names[it] }
                        if (picked.size <= 3) "周${picked.joinToString("·")}" else "自定义"
                    }
                }
            }
        }

    fun encode(): String = "${mode.name}:$customDaysMask"

    companion object {
        const val ALL_DAYS_MASK = 0b1111111 // Mon..Sun
        const val WORKDAYS_MASK = 0b0011111 // Mon..Fri

        fun calendarDayBit(calendarDayOfWeek: Int): Int {
            val index = when (calendarDayOfWeek) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                Calendar.SUNDAY -> 6
                else -> 0
            }
            return 1 shl index
        }

        fun matchesCalendarDay(daysMask: Int, calendarDayOfWeek: Int): Boolean {
            val safeMask = if ((daysMask and ALL_DAYS_MASK) == 0) ALL_DAYS_MASK else daysMask
            return (safeMask and calendarDayBit(calendarDayOfWeek)) != 0
        }

        fun decode(raw: String?): ReminderRepeatSchedule {
            if (raw.isNullOrBlank()) return ReminderRepeatSchedule()
            val parts = raw.split(":")
            val mode = ReminderRepeatMode.entries.firstOrNull { it.name == parts.getOrNull(0) }
                ?: ReminderRepeatMode.EVERY_DAY
            val mask = parts.getOrNull(1)?.toIntOrNull()?.and(ALL_DAYS_MASK)?.takeIf { it != 0 }
                ?: ALL_DAYS_MASK
            return ReminderRepeatSchedule(mode = mode, customDaysMask = mask)
        }
    }
}

private val Context.reminderRepeatDataStore by preferencesDataStore(name = "reminder_repeat_prefs")

@Singleton
class ReminderRepeatRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private fun keyFor(toolId: String) = stringPreferencesKey("repeat_$toolId")

    fun observe(toolId: String): Flow<ReminderRepeatSchedule> =
        context.reminderRepeatDataStore.data.map { prefs ->
            ReminderRepeatSchedule.decode(prefs[keyFor(toolId)])
        }

    suspend fun current(toolId: String): ReminderRepeatSchedule = observe(toolId).first()

    suspend fun update(toolId: String, schedule: ReminderRepeatSchedule) {
        context.reminderRepeatDataStore.edit { prefs ->
            prefs[keyFor(toolId)] = schedule.encode()
        }
    }
}
