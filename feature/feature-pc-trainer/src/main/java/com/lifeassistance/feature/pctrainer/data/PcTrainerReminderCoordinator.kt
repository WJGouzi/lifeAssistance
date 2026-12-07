package com.lifeassistance.feature.pctrainer.data

import com.lifeassistance.core.notify.LocalAlarmScheduler
import com.lifeassistance.core.notify.ReminderDeliveryGuard
import com.lifeassistance.core.notify.ReminderNotificationContent
import com.lifeassistance.core.security.PrivacyPreferencesRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PcTrainerReminderCoordinator @Inject constructor(
    private val repository: PcTrainerRepository,
    private val alarmScheduler: LocalAlarmScheduler,
    private val privacyPreferencesRepository: PrivacyPreferencesRepository,
) : ReminderDeliveryGuard {

    companion object {
        const val TOOL_ID = "pc_trainer"
        private const val CODE_CUSTOM_BASE = 2000
        private val reminderTimeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

        fun formatTime(time: LocalTime): String = time.format(reminderTimeFormat)

        private fun customRequestCode(time: LocalTime): Int = CODE_CUSTOM_BASE + time.hour * 60 + time.minute
    }

    private val schedulingMutex = Mutex()

    suspend fun setPresetEnabled(preset: PcReminderPreset, enabled: Boolean) = updateSchedule {
        repository.setPresetEnabled(preset, enabled)
        schedulePreset(repository.state.first(), preset)
    }

    suspend fun savePreset(preset: PcReminderPreset, time: LocalTime, title: String) = updateSchedule {
        repository.savePresetReminder(preset, formatTime(time), title)
        schedulePreset(repository.state.first(), preset)
    }

    suspend fun deletePreset(preset: PcReminderPreset) = updateSchedule {
        repository.deletePresetReminder(preset)
        alarmScheduler.cancelDailyReminder(preset.requestCode)
    }

    suspend fun saveCustom(oldTime: String?, time: LocalTime, title: String): Boolean = updateSchedule {
        val formatted = formatTime(time)
        if (!repository.saveCustomReminder(oldTime, formatted, title)) return@updateSchedule false
        if (oldTime != null && oldTime != formatted) {
            alarmScheduler.cancelDailyReminder(customRequestCode(LocalTime.parse(oldTime)))
        }
        scheduleCustom(repository.state.first(), formatted)
        true
    }

    suspend fun setCustomEnabled(time: String, enabled: Boolean) = updateSchedule {
        repository.setCustomReminderEnabled(time, enabled)
        scheduleCustom(repository.state.first(), time)
    }

    suspend fun deleteCustom(time: String) = updateSchedule {
        repository.deleteCustomReminder(time)
        alarmScheduler.cancelDailyReminder(customRequestCode(LocalTime.parse(time)))
    }

    private suspend fun <T> updateSchedule(action: suspend () -> T): T = schedulingMutex.withLock {
        // Once the edit starts, finish reconciling the alarm even if the user leaves the screen.
        withContext(NonCancellable) { action() }
    }

    override suspend fun isReminderEnabled(requestCode: Int): Boolean =
        isSlotEnabledInState(repository.state.first(), requestCode)

    override suspend fun resolveNotificationContent(
        requestCode: Int,
        label: String,
    ): ReminderNotificationContent? {
        val state = repository.state.first()
        val planId = state.activePlanId
        if (planId.isNullOrBlank() || !isSlotEnabledInState(state, requestCode)) return null

        val privacyMode = privacyPreferencesRepository.settings.first().maskHomeOverview
        val plan = repository.resolvePlan(state, planId)
        val dayIndex = (state.trainedDaysCount + 1).coerceIn(1, plan.totalDays)
        val preset = presetFor(requestCode)

        // Copy synchronized with docs/工具文档/PC肌训练/REMINDER_COPY.md.
        val (title, body) = if (privacyMode) {
            when (preset) {
                PcReminderPreset.MORNING -> "生活助手" to "早安，今日晨间节奏打卡时间到了"
                PcReminderPreset.NOON -> "生活助手" to "午间小憩片刻，花几分钟完成今日习惯"
                PcReminderPreset.NIGHT -> "生活助手" to "睡前放松时刻，完成今日最后一组习惯打卡"
                null -> "生活助手" to "你预约的今日习惯打卡时间到了"
            }
        } else {
            when (preset) {
                PcReminderPreset.MORNING -> "PC 肌训练 · 早间唤醒" to "「${plan.name}」第 $dayIndex 天，先来一组晨间仰卧激活"
                PcReminderPreset.NOON -> "PC 肌训练 · 午间快收" to "「${plan.name}」第 $dayIndex 天，坐姿即可轻松完成午间训练"
                PcReminderPreset.NIGHT -> "PC 肌训练 · 晚间耐力" to "「${plan.name}」第 $dayIndex 天，睡前巩固耐力并做好逆向放松"
                null -> "PC 肌训练 · 定时提醒" to "「${plan.name}」第 $dayIndex 天，预约的训练时间到了"
            }
        }
        val storedTitle = if (preset == null) {
            customTimeFor(requestCode)?.let { state.customReminderTitles[it] }
        } else {
            state.presetReminderTitles[preset.id]
        }

        return ReminderNotificationContent(
            toolId = TOOL_ID,
            title = if (privacyMode) title else storedTitle ?: title,
            body = body,
        )
    }

    override suspend fun rescheduleAllReminders() = schedulingMutex.withLock {
        val state = repository.state.first()
        PcReminderPreset.entries.forEach { schedulePreset(state, it) }
        state.customReminderTimes.forEach { scheduleCustom(state, it) }
    }

    private fun schedulePreset(state: PcTrainerState, preset: PcReminderPreset) {
        if (state.presetEnabled(preset)) {
            val time = LocalTime.parse(state.presetTime(preset))
            alarmScheduler.scheduleDailyReminder(preset.requestCode, time.hour, time.minute, state.presetTitle(preset))
        } else {
            alarmScheduler.cancelDailyReminder(preset.requestCode)
        }
    }

    private fun scheduleCustom(state: PcTrainerState, storedTime: String) {
        val time = runCatching { LocalTime.parse(storedTime) }.getOrNull() ?: return
        val requestCode = customRequestCode(time)
        if (state.customReminderEnabled(storedTime)) {
            alarmScheduler.scheduleDailyReminder(requestCode, time.hour, time.minute, state.customTitle(storedTime))
        } else {
            alarmScheduler.cancelDailyReminder(requestCode)
        }
    }

    private fun isSlotEnabledInState(state: PcTrainerState, requestCode: Int): Boolean =
        presetFor(requestCode)?.let(state::presetEnabled)
            ?: (customTimeFor(requestCode)?.let(state::customReminderEnabled) == true)

    private fun presetFor(requestCode: Int): PcReminderPreset? =
        PcReminderPreset.entries.firstOrNull { it.requestCode == requestCode }

    private fun customTimeFor(requestCode: Int): String? {
        if (requestCode !in CODE_CUSTOM_BASE until CODE_CUSTOM_BASE + 24 * 60) return null
        val minutes = requestCode - CODE_CUSTOM_BASE
        return formatTime(LocalTime.of(minutes / 60, minutes % 60))
    }
}
