package com.lifeassistance.feature.dailybriefing

import android.Manifest
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.lifeassistance.core.security.PrivacyPreferencesRepository
import com.lifeassistance.core.toolapi.ToolVisibility
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject

object BriefingLink {
    const val tool = briefingTool
    internal const val route = "daily_briefing/issue"
    internal const val action = "com.lifeassistance.OPEN_BRIEFING_ISSUE"

    fun destination(intent: Intent, debug: Boolean): String? {
        if (intent.action != action) return null
        val file = intent.getStringExtra("file") ?: return null
        val test = intent.getStringExtra("test").orEmpty()
        if (!archiveName.matches(file)) return null
        if (test.isNotEmpty() && (!debug || !testDirectory.matches(test))) return null
        return "$route/${test.ifEmpty { "site" }}/$file"
    }
}

private const val channel = "briefing_publication"
private const val notificationTag = "daily_briefing"

internal class BriefingNotifications @Inject constructor(
    @ApplicationContext private val context: Context,
    private val privacy: PrivacyPreferencesRepository,
    private val visibility: ToolVisibility,
    private val reading: BriefingReadingPreferences,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val prefs = context.getSharedPreferences("briefing_delivery", Context.MODE_PRIVATE)

    fun allowed(): Boolean = manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(channel)?.importance != NotificationManager.IMPORTANCE_NONE

    fun cancel() {
        BriefingEdition.entries.forEach { manager.cancel(notificationTag, it.ordinal) }
    }

    fun handled(slot: BriefingSlot, test: String) =
        prefs.getString(slot.key + test, null) == slot.date.toString()

    fun markHandled(slot: BriefingSlot, test: String) {
        prefs.edit().putString(slot.key + test, slot.date.toString()).commit()
    }

    suspend fun post(slot: BriefingSlot, result: Publication.Ready, test: String, checked: Long) {
        val settings = privacy.settings.first()
        val masked = settings.maskNotificationText || settings.maskHomeOverview || briefingTool in settings.lockedToolIds
        val debug = context.packageName.endsWith(".debug")
        val prefix = if (debug) "测试版 · " else ""
        val title = if (masked) "生活助手" else "每日简报"
        val edition = if (slot.edition == BriefingEdition.MORNING) "早报" else "晚报"
        val body = if (masked) "你关注的内容已更新，点击查看" else "第 ${result.issue} 期${edition}已更新，点击阅读"
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        intent.action = BriefingLink.action
        intent.putExtra("file", result.file).putExtra("test", test)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        val pending = PendingIntent.getActivity(context, 91000 + slot.edition.ordinal, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.createNotificationChannel(NotificationChannel(channel, "简报更新", NotificationManager.IMPORTANCE_DEFAULT))
        val notice = NotificationCompat.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(prefix + title).setContentText(body)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true).setOnlyAlertOnce(true).setContentIntent(pending).build()
        visibility.tryStartTask(briefingTool, slot.start)?.use {
            if (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            if (!allowed() || handled(slot, test) || slot.expired(System.currentTimeMillis())) return
            val locked = context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
            val interactive = context.getSystemService(PowerManager::class.java).isInteractive
            if (test.isEmpty()) {
                reading.update(BriefingIssue(slot.date, slot.edition, result.issue), viewed = false, scheduledAt = slot.start)
            }
            manager.notify(notificationTag, slot.edition.ordinal, notice)
            val submitted = System.currentTimeMillis()
            if (debug && test.isNotEmpty()) {
                // 调试日志仅保留最后一条样本的时刻及提交瞬间的锁屏状态。
                context.getSharedPreferences("briefing_probe", Context.MODE_PRIVATE).edit()
                    .putLong("checked", checked).putLong("submitted", submitted)
                    .putBoolean("locked", locked).putBoolean("interactive", interactive)
                    .putInt("issue", result.issue).commit()
            }
            markHandled(slot, test)
            Log.i(briefingLog, "提交 ${slot.key} issue=${result.issue} assembled=${result.assembled} " +
                "published=${result.published} checked=$checked submitted=$submitted")
        }
    }
}
