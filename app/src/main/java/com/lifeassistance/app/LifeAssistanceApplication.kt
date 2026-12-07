package com.lifeassistance.app

import android.app.Application
import com.lifeassistance.core.notify.LocalAlarmScheduler
import com.lifeassistance.core.notify.ReminderDeliveryGuard
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class LifeAssistanceApplication : Application() {

    @Inject
    lateinit var alarmScheduler: LocalAlarmScheduler

    @Inject
    lateinit var reminderDeliveryGuard: ReminderDeliveryGuard

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()

        alarmScheduler.ensureNotificationChannel()
        appScope.launch {
            reminderDeliveryGuard.rescheduleAllReminders()
        }
    }
}
