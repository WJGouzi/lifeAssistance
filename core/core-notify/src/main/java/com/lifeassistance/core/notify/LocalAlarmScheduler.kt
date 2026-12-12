package com.lifeassistance.core.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val diagnostics: ReminderDiagnostics,
) {
    companion object {
        const val CHANNEL_REMINDER_ID = "life_assistance_local_reminders_v2"
        const val CHANNEL_REMINDER_NAME = "本地习惯定时提醒"
        const val ACTION_FIRE_REMINDER = "com.lifeassistance.ACTION_FIRE_REMINDER"
        const val EXTRA_REQUEST_CODE = "extra_request_code"
        const val EXTRA_HOUR = "extra_hour"
        const val EXTRA_MINUTE = "extra_minute"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_TRIGGER_AT = "extra_trigger_at"
        const val EXTRA_DAYS_MASK = "extra_days_mask"
    }

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun ensureNotificationChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_REMINDER_ID,
            CHANNEL_REMINDER_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "纯本地精准定时提醒通道，支持锁屏隐私提醒"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            enableLights(true)
            setBypassDnd(true)
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * Schedules a daily exact alarm at [hour]:[minute]. Uses a deterministic [requestCode]
     * so re-scheduling replaces any existing PendingIntent without duplicates.
     *
     * When [forceNextDay] is true (used when rescheduling right after an alarm fires),
     * always schedules for tomorrow to prevent same-day re-firing if Android delivers
     * the alarm a few milliseconds early.
     */
    @Synchronized
    fun scheduleDailyReminder(
        requestCode: Int,
        hour: Int,
        minute: Int,
        label: String,
        forceNextDay: Boolean = false,
        daysMask: Int = ReminderRepeatSchedule.ALL_DAYS_MASK,
    ) {
        ensureNotificationChannel()
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (forceNextDay || !after(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            var guard = 0
            while (!ReminderRepeatSchedule.matchesCalendarDay(daysMask, get(Calendar.DAY_OF_WEEK)) && guard < 7) {
                add(Calendar.DAY_OF_YEAR, 1)
                guard++
            }
        }
        val triggerAtMillis = target.timeInMillis
        val intent = buildReceiverIntent(requestCode, hour, minute, label, daysMask)
            .putExtra(EXTRA_TRIGGER_AT, triggerAtMillis)
        val mode = scheduleAlarm(requestCode, triggerAtMillis, intent)
        diagnostics.registered(requestCode, triggerAtMillis, mode)
    }

    @Synchronized
    fun cancelDailyReminder(requestCode: Int) {
        val intent = buildReceiverIntent(requestCode, 0, 0, "")
        cancelReminder(requestCode, intent)
        diagnostics.cancelled(requestCode)
    }

    private fun scheduleAlarm(
        requestCode: Int,
        triggerAtMillis: Long,
        receiverIntent: Intent,
    ): ReminderScheduleMode {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            receiverIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            try {
                // Use setAlarmClock for highest-priority, Doze-exempt exact delivery on Android / OriginOS
                val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                val showIntent = launchIntent?.let {
                    PendingIntent.getActivity(
                        context,
                        requestCode,
                        it,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                }
                val clockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                alarmManager.setAlarmClock(clockInfo, pendingIntent)
                return ReminderScheduleMode.EXACT
            } catch (_: SecurityException) {
                Log.w(ReminderDiagnostics.LOG_TAG, "exact alarm rejected request=$requestCode")
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        return ReminderScheduleMode.INEXACT
    }

    private fun cancelReminder(requestCode: Int, receiverIntent: Intent) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            receiverIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun buildReceiverIntent(
        requestCode: Int,
        hour: Int,
        minute: Int,
        label: String,
        daysMask: Int = ReminderRepeatSchedule.ALL_DAYS_MASK,
    ): Intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
        action = ACTION_FIRE_REMINDER
        putExtra(EXTRA_REQUEST_CODE, requestCode)
        putExtra(EXTRA_HOUR, hour)
        putExtra(EXTRA_MINUTE, minute)
        putExtra(EXTRA_LABEL, label)
        putExtra(EXTRA_DAYS_MASK, daysMask)
    }
}
