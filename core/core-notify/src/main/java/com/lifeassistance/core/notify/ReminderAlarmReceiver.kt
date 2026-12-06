package com.lifeassistance.core.notify

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate

/**
 * Receives exact local alarms from [LocalAlarmScheduler]:
 * 1. Deduplicates same-day fires per requestCode so notifications never duplicate.
 * 2. Posts a neutral privacy-safe local notification.
 * 3. Automatically reschedules the next day's exact alarm so pushes are never missed.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != LocalAlarmScheduler.ACTION_FIRE_REMINDER) return

        val requestCode = intent.getIntExtra(LocalAlarmScheduler.EXTRA_REQUEST_CODE, 1001)
        val hour = intent.getIntExtra(LocalAlarmScheduler.EXTRA_HOUR, 8)
        val minute = intent.getIntExtra(LocalAlarmScheduler.EXTRA_MINUTE, 0)
        val label = intent.getStringExtra(LocalAlarmScheduler.EXTRA_LABEL).orEmpty()
        val isTest = intent.getBooleanExtra(LocalAlarmScheduler.EXTRA_IS_TEST, false)

        // Deduplication guard: prevent duplicate fire on the same day for the same slot
        if (!isTest) {
            val prefs = context.getSharedPreferences("alarm_dedupe_prefs", Context.MODE_PRIVATE)
            val todayKey = "fired_${requestCode}_${LocalDate.now()}"
            if (prefs.getBoolean(todayKey, false)) {
                return
            }
            prefs.edit().putBoolean(todayKey, true).apply()
        }

        val scheduler = LocalAlarmScheduler(context.applicationContext)
        scheduler.ensureNotificationChannel()

        // Reschedule tomorrow's exact alarm immediately so daily pushes are never missed
        if (!isTest) {
            scheduler.scheduleDailyReminder(
                requestCode = requestCode,
                hour = hour,
                minute = minute,
                label = label,
            )
        }

        val hasPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                requestCode,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val notificationTitle = if (isTest) "生活助手 · 推送测试" else "生活助手"
        val notificationBody = if (isTest) {
            "本地精准推送已生效（支持锁屏脱敏提醒）"
        } else {
            "今日习惯打卡时间到了"
        }

        val notification = NotificationCompat.Builder(context, LocalAlarmScheduler.CHANNEL_REMINDER_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(notificationTitle)
            .setContentText(notificationBody)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .apply { if (contentIntent != null) setContentIntent(contentIntent) }
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(requestCode, notification)
    }
}
