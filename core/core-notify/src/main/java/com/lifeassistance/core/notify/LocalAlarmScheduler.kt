package com.lifeassistance.core.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        const val CHANNEL_REMINDER_ID = "life_assistance_local_reminders"
        const val CHANNEL_REMINDER_NAME = "本地习惯定时提醒"
        const val ACTION_FIRE_REMINDER = "com.lifeassistance.ACTION_FIRE_REMINDER"
        const val EXTRA_REQUEST_CODE = "extra_request_code"
        const val EXTRA_HOUR = "extra_hour"
        const val EXTRA_MINUTE = "extra_minute"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_IS_TEST = "extra_is_test"
    }

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun ensureNotificationChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_REMINDER_ID,
            CHANNEL_REMINDER_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "纯本地精准定时提醒通道，支持锁屏脱敏文案"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * Schedules a daily exact alarm at [hour]:[minute]. Uses a deterministic [requestCode]
     * so re-scheduling replaces any existing PendingIntent without duplicates.
     */
    fun scheduleDailyReminder(
        requestCode: Int,
        hour: Int,
        minute: Int,
        label: String,
    ) {
        ensureNotificationChannel()
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val intent = buildReceiverIntent(requestCode, hour, minute, label, isTest = false)
        scheduleExactReminder(requestCode, target.timeInMillis, intent)
    }

    /**
     * Schedules a one-shot verification push [delaySeconds] seconds from now.
     */
    fun scheduleTestReminder(delaySeconds: Int = 5) {
        ensureNotificationChannel()
        val triggerAt = System.currentTimeMillis() + delaySeconds * 1000L
        val requestCode = 9999
        val intent = buildReceiverIntent(
            requestCode = requestCode,
            hour = 0,
            minute = 0,
            label = "定时推送链路自检成功",
            isTest = true,
        )
        scheduleExactReminder(requestCode, triggerAt, intent)
    }

    fun cancelDailyReminder(requestCode: Int) {
        val intent = buildReceiverIntent(requestCode, 0, 0, "", isTest = false)
        cancelReminder(requestCode, intent)
    }

    fun scheduleExactReminder(
        requestCode: Int,
        triggerAtMillis: Long,
        receiverIntent: Intent,
    ) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            receiverIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent,
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent,
            )
        }
    }

    fun cancelReminder(requestCode: Int, receiverIntent: Intent) {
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
        isTest: Boolean,
    ): Intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
        action = ACTION_FIRE_REMINDER
        putExtra(EXTRA_REQUEST_CODE, requestCode)
        putExtra(EXTRA_HOUR, hour)
        putExtra(EXTRA_MINUTE, minute)
        putExtra(EXTRA_LABEL, label)
        putExtra(EXTRA_IS_TEST, isTest)
    }
}
