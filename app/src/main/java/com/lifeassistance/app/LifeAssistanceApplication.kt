package com.lifeassistance.app

import android.app.Application
import com.lifeassistance.core.notify.LocalAlarmScheduler
import com.lifeassistance.core.notify.ReminderDeliveryGuard
import com.lifeassistance.core.toolapi.ToolVisibility
import com.lifeassistance.feature.dailybriefing.BriefingLink
import com.lifeassistance.feature.dailybriefing.BriefingUpdates
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class LifeAssistanceApplication : Application() {

    @Inject
    lateinit var alarmScheduler: LocalAlarmScheduler

    @Inject
    lateinit var reminderDeliveryGuard: ReminderDeliveryGuard

    @Inject
    lateinit var toolVisibility: ToolVisibility

    @Inject
    lateinit var briefingUpdates: BriefingUpdates

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()

        alarmScheduler.ensureNotificationChannel()
        appScope.launch {
            toolVisibility.state.map { BriefingLink.tool !in it.hiddenIds }.distinctUntilChanged().collect {
                briefingUpdates.setVisible(it)
            }
        }
        appScope.launch {
            toolVisibility.state.map { it.hiddenIds }.distinctUntilChanged().collect {
                reminderDeliveryGuard.rescheduleAllReminders()
            }
        }
    }
}
