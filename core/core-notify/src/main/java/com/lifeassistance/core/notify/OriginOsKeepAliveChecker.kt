package com.lifeassistance.core.notify

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class KeepAliveStatus(
    val notificationGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean,
) {
    val allReady: Boolean
        get() = notificationGranted && exactAlarmGranted && ignoringBatteryOptimizations
}

/**
 * Self-check utility for vivo OriginOS / Android 15 local push reliability:
 * POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, and background battery whitelist.
 */
@Singleton
class OriginOsKeepAliveChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun checkStatus(): KeepAliveStatus {
        val notificationGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val exactAlarmGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val ignoringBattery = powerManager.isIgnoringBatteryOptimizations(context.packageName)

        return KeepAliveStatus(
            notificationGranted = notificationGranted,
            exactAlarmGranted = exactAlarmGranted,
            ignoringBatteryOptimizations = ignoringBattery,
        )
    }

    fun notificationSettingsIntent(): Intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun exactAlarmSettingsIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            notificationSettingsIntent()
        }

    fun batteryOptimizationSettingsIntent(): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
