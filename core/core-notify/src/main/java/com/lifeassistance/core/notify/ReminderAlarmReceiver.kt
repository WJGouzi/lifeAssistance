package com.lifeassistance.core.notify

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.Closeable
import java.time.LocalDate
import javax.inject.Inject

/**
 * Receives exact local alarms from [LocalAlarmScheduler]:
 * 1. Holds a short partial WakeLock while [goAsync] reads DataStore on locked devices.
 * 2. Verifies the reminder slot is still enabled and reschedules tomorrow's exact alarm.
 * 3. Resolves per-tool customized notification content via [ReminderDeliveryGuard]
 *    (returning null when delivery preconditions such as an active training plan are not met).
 * 4. Deduplicates same-day fires per slot & time so notifications never duplicate.
 */
@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {
    private companion object {
        val notificationLock = Any()
    }

    @Inject
    lateinit var alarmScheduler: LocalAlarmScheduler

    @Inject
    lateinit var deliveryGuard: ReminderDeliveryGuard

    @Inject
    lateinit var diagnostics: ReminderDiagnostics

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != LocalAlarmScheduler.ACTION_FIRE_REMINDER) return

        val requestCode = intent.getIntExtra(LocalAlarmScheduler.EXTRA_REQUEST_CODE, -1)
        val hour = intent.getIntExtra(LocalAlarmScheduler.EXTRA_HOUR, 8)
        val minute = intent.getIntExtra(LocalAlarmScheduler.EXTRA_MINUTE, 0)
        val label = intent.getStringExtra(LocalAlarmScheduler.EXTRA_LABEL).orEmpty()
        val scheduledAt = intent.getLongExtra(LocalAlarmScheduler.EXTRA_TRIGGER_AT, 0L).takeIf { it > 0L }
        val receivedAt = System.currentTimeMillis()

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "lifeAssistance:ReminderAlarmWakeLock",
        )?.apply {
            setReferenceCounted(false)
            runCatching { acquire(10_000L) }
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            var attempt: ReminderDeliveryAttempt? = null
            var delivery: Closeable? = null
            var outcome = ReminderDeliveryOutcome.FAILED
            try {
                attempt = diagnostics.received(requestCode, scheduledAt, receivedAt)
                val handler = deliveryGuard.handlerFor(requestCode)
                delivery = handler?.beginDelivery(requestCode, scheduledAt)
                if (handler == null || delivery == null) {
                    outcome = ReminderDeliveryOutcome.DISABLED
                    return@launch
                }
                if (!handler.isReminderEnabled(requestCode)) {
                    alarmScheduler.cancelDailyReminder(requestCode)
                    outcome = ReminderDeliveryOutcome.DISABLED
                    return@launch
                }

                // 修改周期后，已送达的旧 Intent 不能把下一次闹钟改回旧规则。
                val daysMask = handler.currentDaysMask()
                alarmScheduler.ensureNotificationChannel()

                // Reschedule the next matching day's exact alarm immediately so scheduled pushes are never missed.
                alarmScheduler.scheduleDailyReminder(
                    requestCode = requestCode,
                    hour = hour,
                    minute = minute,
                    label = label,
                    forceNextDay = true,
                    daysMask = daysMask,
                )

                val todayDow = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
                if (!ReminderRepeatSchedule.matchesCalendarDay(daysMask, todayDow)) {
                    outcome = ReminderDeliveryOutcome.DISABLED
                    return@launch
                }

                // Resolve per-tool customized content (returns null if no active training plan)
                val content = handler.resolveNotificationContent(requestCode, label)
                if (content == null) {
                    outcome = ReminderDeliveryOutcome.NO_CONTENT
                    return@launch
                }

                val manager = context.getSystemService(NotificationManager::class.java)
                val hasPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                if (!hasPermission || !manager.areNotificationsEnabled()) {
                    outcome = ReminderDeliveryOutcome.NOTIFICATIONS_BLOCKED
                    return@launch
                }
                val channel = manager.getNotificationChannel(LocalAlarmScheduler.CHANNEL_REMINDER_ID)
                if (channel == null || channel.importance == NotificationManager.IMPORTANCE_NONE) {
                    outcome = ReminderDeliveryOutcome.CHANNEL_BLOCKED
                    return@launch
                }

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

                val notification = NotificationCompat.Builder(context, LocalAlarmScheduler.CHANNEL_REMINDER_ID)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle(content.title)
                    .setContentText(content.body)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setAutoCancel(true)
                    .apply { if (contentIntent != null) setContentIntent(contentIntent) }
                    .build()

                val prefs = context.getSharedPreferences("alarm_dedupe_prefs", Context.MODE_PRIVATE)
                val todayKey = "fired_${requestCode}_${hour}_${minute}_${LocalDate.now()}"
                synchronized(notificationLock) {
                    outcome = if (prefs.getBoolean(todayKey, false)) {
                        ReminderDeliveryOutcome.DUPLICATE
                    } else {
                        manager.notify(requestCode, notification)
                        prefs.edit().putBoolean(todayKey, true).apply()
                        ReminderDeliveryOutcome.SUBMITTED
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: RuntimeException) {
                Log.e(ReminderDiagnostics.LOG_TAG, "reminder failed request=$requestCode", error)
            } finally {
                delivery?.close()
                try {
                    attempt?.let { diagnostics.finished(it, outcome) }
                } finally {
                    if (wakeLock?.isHeld == true) {
                        runCatching { wakeLock.release() }
                    }
                    pendingResult.finish()
                }
            }
        }
    }
}
