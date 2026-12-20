package com.lifeassistance.feature.dailybriefing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.EntryPointAccessors
import java.time.Instant

/** 仅调试包。ADB 只能安排同站隔离样本的检查，无法直接发布通知。 */
class BriefingProbeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val probe = intent.getStringExtra("probe") ?: return
        if (!testDirectory.matches(probe)) return
        val start = intent.getLongExtra("start", 0)
        val now = System.currentTimeMillis()
        if (start !in (now - 10 * 60_000)..(now + 60_000) || start % 60_000 != 0L) return
        val hour = Instant.ofEpochMilli(start).atZone(briefingZone).hour
        val edition = if (hour < 16) BriefingEdition.MORNING else BriefingEdition.EVENING
        val coordinator = EntryPointAccessors.fromApplication(context.applicationContext, BriefingWorkEntry::class.java).coordinator()
        coordinator.schedule(BriefingSlot(edition, start), probe)
        coordinator.refresh()
    }
}
