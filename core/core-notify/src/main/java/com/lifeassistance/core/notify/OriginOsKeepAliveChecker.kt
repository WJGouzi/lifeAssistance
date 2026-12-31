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
    val originOsAutostartConfirmed: Boolean? = null,
    val originOsBackgroundPowerConfirmed: Boolean? = null,
    val configuredOnce: Boolean = false,
) {
    val allReady: Boolean
        get() = notificationGranted && exactAlarmGranted && ignoringBatteryOptimizations
}

enum class OriginOsBackgroundOption(val label: String, val settingsPath: String) {
    AUTOSTART("自启动", "设置 → 应用与权限 → 权限管理 → 自启动"),
    BACKGROUND_POWER("允许后台耗电", "设置 → 电池 → 后台耗电管理"),
}

/**
 * Self-check utility for vivo OriginOS / Android 15 local push reliability:
 * POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, and background battery whitelist.
 */
@Singleton
class OriginOsKeepAliveChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val confirmations = context.getSharedPreferences("origin_os_confirmations", Context.MODE_PRIVATE)
    private val keyConfiguredOnce = "keep_alive_configured_once"

    val isOriginOsDevice: Boolean
        get() = listOf(Build.MANUFACTURER, Build.BRAND).any {
            it.equals("vivo", ignoreCase = true) || it.equals("iqoo", ignoreCase = true)
        }

    private fun confirmed(option: OriginOsBackgroundOption): Boolean? =
        if (confirmations.contains(option.name)) confirmations.getBoolean(option.name, false) else null

    fun confirmOriginOsOption(option: OriginOsBackgroundOption, enabled: Boolean) {
        confirmations.edit().putBoolean(option.name, enabled).apply()
        checkStatus()
    }

    fun markConfiguredOnce() {
        confirmations.edit().putBoolean(keyConfiguredOnce, true).apply()
    }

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
        val autostart = confirmed(OriginOsBackgroundOption.AUTOSTART)
        val backgroundPower = confirmed(OriginOsBackgroundOption.BACKGROUND_POWER)
        val originOsDone = !isOriginOsDevice || (autostart == true && backgroundPower == true)
        val allDoneNow = notificationGranted && exactAlarmGranted && ignoringBattery && originOsDone
        val configuredOnce = confirmations.getBoolean(keyConfiguredOnce, false) || allDoneNow
        if (allDoneNow && !confirmations.getBoolean(keyConfiguredOnce, false)) {
            confirmations.edit().putBoolean(keyConfiguredOnce, true).apply()
        }

        return KeepAliveStatus(
            notificationGranted = notificationGranted,
            exactAlarmGranted = exactAlarmGranted,
            ignoringBatteryOptimizations = ignoringBattery,
            originOsAutostartConfirmed = autostart,
            originOsBackgroundPowerConfirmed = backgroundPower,
            configuredOnce = configuredOnce,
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

    fun originOsSettingsIntents(option: OriginOsBackgroundOption): List<Intent> {
        val candidates = when (option) {
            OriginOsBackgroundOption.AUTOSTART -> listOf(
                Intent().setClassName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                Intent().setClassName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
            )
            OriginOsBackgroundOption.BACKGROUND_POWER -> listOf(
                Intent().setClassName("com.iqoo.powersaving", "com.iqoo.powersaving.PowerSavingManagerActivity"),
                Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
            )
        }
        return (candidates + Intent(Settings.ACTION_SETTINGS)).map {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
