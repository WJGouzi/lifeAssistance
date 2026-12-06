package com.lifeassistance.app

import android.app.Application
import com.lifeassistance.core.notify.LocalAlarmScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class LifeAssistanceApplication : Application() {

    @Inject
    lateinit var alarmScheduler: LocalAlarmScheduler

    override fun onCreate() {
        super.onCreate()
        alarmScheduler.ensureNotificationChannel()
    }
}
