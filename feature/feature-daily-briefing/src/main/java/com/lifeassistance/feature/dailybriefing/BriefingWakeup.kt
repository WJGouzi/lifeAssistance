package com.lifeassistance.feature.dailybriefing

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import dagger.hilt.android.EntryPointAccessors

/** 每期只唤醒一次。接收器不联网，不直接发送通知。 */
class BriefingWakeup : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updates = EntryPointAccessors.fromApplication(context.applicationContext, BriefingWorkEntry::class.java)
            .coordinator()
        val operation = if (intent.action != null) {
            updates.enqueueSync()
        } else {
            val edition = BriefingEdition.entries.firstOrNull { it.name == intent.getStringExtra("edition") } ?: return
            val slot = BriefingSlot(edition, intent.getLongExtra("start", 0L))
            updates.wake(slot, intent.getStringExtra("test").orEmpty())
        } ?: return
        val pending = goAsync()
        operation.result.addListener({ pending.finish() }, { it.run() })
    }

    internal companion object {
        private fun operation(context: Context, slot: BriefingSlot, test: String): PendingIntent {
            val intent = Intent(context, BriefingWakeup::class.java)
                .putExtra("edition", slot.edition.name).putExtra("start", slot.start).putExtra("test", test)
            val id = (if (test.isEmpty()) 92000 else 92010) + slot.edition.ordinal
            return PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        fun cancel(context: Context, edition: BriefingEdition) {
            context.getSystemService(AlarmManager::class.java).cancel(operation(context, BriefingSlot(edition, 0), ""))
        }

        fun schedule(context: Context, slot: BriefingSlot, test: String) {
            val time = slot.start + firstCheckMs
            if (time <= System.currentTimeMillis()) return
            val alarms = context.getSystemService(AlarmManager::class.java)
            if (Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms()) return
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, operation(context, slot, test))
            } catch (_: SecurityException) {
                Log.w(briefingLog, "精确闹钟权限已撤销，保留系统后台检查")
            }
        }
    }
}
