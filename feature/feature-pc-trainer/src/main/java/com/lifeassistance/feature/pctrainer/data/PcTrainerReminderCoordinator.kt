package com.lifeassistance.feature.pctrainer.data

import com.lifeassistance.core.notify.LocalAlarmScheduler
import com.lifeassistance.core.notify.ToolReminderHandler
import com.lifeassistance.core.notify.ReminderNotificationContent
import com.lifeassistance.core.notify.ReminderRepeatRepository
import com.lifeassistance.core.notify.ReminderRepeatSchedule
import com.lifeassistance.core.security.PrivacyPreferencesRepository
import com.lifeassistance.core.toolapi.ToolVisibility
import java.io.Closeable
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
    private val repeatRepository: ReminderRepeatRepository,
    private val privacyPreferencesRepository: PrivacyPreferencesRepository,
    private val visibility: ToolVisibility,
) : ToolReminderHandler {

    companion object {
        const val TOOL_ID = "pc_trainer"
        private const val CODE_CUSTOM_BASE = 2000
        private val reminderTimeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

        fun formatTime(time: LocalTime): String = time.format(reminderTimeFormat)

        private fun customRequestCode(time: LocalTime): Int = CODE_CUSTOM_BASE + time.hour * 60 + time.minute
    }

    private val schedulingMutex = Mutex()

    val repeatSchedule = repeatRepository.observe(TOOL_ID)

    suspend fun setRepeatSchedule(schedule: ReminderRepeatSchedule) = updateSchedule(Unit) {
        repeatRepository.update(TOOL_ID, schedule)
        val state = repository.state.first()
        val mask = schedule.effectiveDaysMask
        PcReminderPreset.entries.forEach { schedulePreset(state, it, mask) }
        state.customReminderTimes.forEach { scheduleCustom(state, it, mask) }
    }

    suspend fun setPresetEnabled(preset: PcReminderPreset, enabled: Boolean) = updateSchedule(Unit) {
        repository.setPresetEnabled(preset, enabled)
        schedulePreset(repository.state.first(), preset, repeatRepository.current(TOOL_ID).effectiveDaysMask)
    }

    suspend fun savePreset(preset: PcReminderPreset, time: LocalTime, title: String) = updateSchedule(Unit) {
        repository.savePresetReminder(preset, formatTime(time), title)
        schedulePreset(repository.state.first(), preset, repeatRepository.current(TOOL_ID).effectiveDaysMask)
    }

    suspend fun deletePreset(preset: PcReminderPreset) = updateSchedule(Unit) {
        repository.deletePresetReminder(preset)
        alarmScheduler.cancelDailyReminder(preset.requestCode)
    }

    suspend fun saveCustom(oldTime: String?, time: LocalTime, title: String): Boolean = updateSchedule(false) {
        val formatted = formatTime(time)
        if (!repository.saveCustomReminder(oldTime, formatted, title)) return@updateSchedule false
        if (oldTime != null && oldTime != formatted) {
            alarmScheduler.cancelDailyReminder(customRequestCode(LocalTime.parse(oldTime)))
        }
        scheduleCustom(repository.state.first(), formatted, repeatRepository.current(TOOL_ID).effectiveDaysMask)
        true
    }

    suspend fun setCustomEnabled(time: String, enabled: Boolean) = updateSchedule(Unit) {
        repository.setCustomReminderEnabled(time, enabled)
        scheduleCustom(repository.state.first(), time, repeatRepository.current(TOOL_ID).effectiveDaysMask)
    }

    suspend fun deleteCustom(time: String) = updateSchedule(Unit) {
        repository.deleteCustomReminder(time)
        alarmScheduler.cancelDailyReminder(customRequestCode(LocalTime.parse(time)))
    }

    private suspend fun <T> updateSchedule(whenHidden: T, action: suspend () -> T): T {
        val task = visibility.tryStartTask(TOOL_ID) ?: return whenHidden
        return task.use {
            schedulingMutex.withLock {
                // Finish reconciling the alarm even if the user leaves the screen during an edit.
                withContext(NonCancellable) { action() }
            }
        }
    }

    override fun handles(requestCode: Int): Boolean =
        presetFor(requestCode) != null || customTimeFor(requestCode) != null

    override suspend fun currentDaysMask(): Int = repeatRepository.current(TOOL_ID).effectiveDaysMask

    override fun beginDelivery(requestCode: Int, scheduledAtMillis: Long?): Closeable? {
        if (!handles(requestCode)) return null
        return visibility.tryStartTask(TOOL_ID, scheduledAtMillis)
    }

    override suspend fun isReminderEnabled(requestCode: Int): Boolean =
        !visibility.isHidden(TOOL_ID) && isSlotEnabledInState(repository.state.first(), requestCode)

    override suspend fun resolveNotificationContent(
        requestCode: Int,
        label: String,
    ): ReminderNotificationContent? {
        val state = repository.state.first()
        if (visibility.isHidden(TOOL_ID) || !isSlotEnabledInState(state, requestCode)) return null
        val plan = repository.resolveActivePlan(state) ?: return null

        val privacyMode = privacyPreferencesRepository.settings.first().maskHomeOverview
        val preset = presetFor(requestCode)

        // Copy synchronized with docs/工具文档/PC肌训练/提醒文案规范.md.
        val (title, body) = if (privacyMode) {
            when (preset) {
                PcReminderPreset.MORNING -> "生活助手" to "早安，今日晨间节奏打卡时间到了"
                PcReminderPreset.NOON -> "生活助手" to "午间小憩片刻，花几分钟完成今日习惯"
                PcReminderPreset.NIGHT -> "生活助手" to "睡前放松时刻，完成今日最后一组习惯打卡"
                null -> "生活助手" to "你预约的今日习惯打卡时间到了"
            }
        } else {
            val progress = "「${plan.name}」已打卡 ${state.completedDaysFor(plan)}/${plan.totalDays} 天"
            when (preset) {
                PcReminderPreset.MORNING -> "PC 肌训练 · 早间唤醒" to "$progress，先来一组晨间仰卧激活"
                PcReminderPreset.NOON -> "PC 肌训练 · 午间训练" to "$progress，坐姿即可轻松完成午间训练"
                PcReminderPreset.NIGHT -> "PC 肌训练 · 晚间耐力" to "$progress，睡前巩固耐力并做好逆向放松"
                null -> "PC 肌训练 · 定时提醒" to "$progress，预约的训练时间到了"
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
        val mask = repeatRepository.current(TOOL_ID).effectiveDaysMask
        PcReminderPreset.entries.forEach { schedulePreset(state, it, mask) }
        state.customReminderTimes.forEach { scheduleCustom(state, it, mask) }
    }

    private fun schedulePreset(state: PcTrainerState, preset: PcReminderPreset, daysMask: Int) {
        if (!visibility.isHidden(TOOL_ID) && state.presetEnabled(preset)) {
            val time = LocalTime.parse(state.presetTime(preset))
            alarmScheduler.scheduleDailyReminder(preset.requestCode, time.hour, time.minute, state.presetTitle(preset), daysMask = daysMask)
        } else {
            alarmScheduler.cancelDailyReminder(preset.requestCode)
        }
    }

    private fun scheduleCustom(state: PcTrainerState, storedTime: String, daysMask: Int) {
        val time = runCatching { LocalTime.parse(storedTime) }.getOrNull() ?: return
        val requestCode = customRequestCode(time)
        if (!visibility.isHidden(TOOL_ID) && state.customReminderEnabled(storedTime)) {
            alarmScheduler.scheduleDailyReminder(requestCode, time.hour, time.minute, state.customTitle(storedTime), daysMask = daysMask)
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
