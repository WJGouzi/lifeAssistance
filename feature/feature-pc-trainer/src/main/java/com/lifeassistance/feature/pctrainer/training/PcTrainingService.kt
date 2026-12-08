package com.lifeassistance.feature.pctrainer.training

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.lifeassistance.feature.pctrainer.PcTrainerRoutes
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PcTrainingService : Service() {
    @Inject lateinit var training: PcTrainingSession

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sessionId: Long? = null
    private var loop: Job? = null
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:training")
    }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "训练进行状态", NotificationManager.IMPORTANCE_LOW),
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val session = training.state.value
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification(session?.isBlocked == true),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } catch (error: RuntimeException) {
            Log.w("PcTrainingService", "Unable to enter foreground", error)
            training.discardUnfinished(session?.id)
            training.releaseAudioIfIdle()
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (session == null || session.progress.phase == TrainingPhase.COMPLETED) {
            training.releaseAudioIfIdle()
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val previousLoop = loop
        sessionId = session.id
        val wakeTimeoutMs = (session.stage.exercises.sumOf { it.estimatedSeconds.toLong() + 20 } + 60) * 1_000
        loop = scope.launch {
            previousLoop?.cancelAndJoin()
            try {
                coroutineScope {
                    val notice = launch {
                        training.state.map { current -> current?.isBlocked == true }
                            .distinctUntilChanged().collect { paused ->
                                notifications.notify(NOTIFICATION_ID, notification(paused))
                            }
                    }
                    try {
                        training.runSession(session) { active ->
                            if (active && !wakeLock.isHeld) {
                                wakeLock.acquire(wakeTimeoutMs)
                            } else if (!active) {
                                releaseWakeLock()
                            }
                        }
                    } finally {
                        notice.cancel()
                    }
                }
            } finally {
                training.releaseAudio(session.id)
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        training.discardUnfinished(sessionId)
        super.onDestroy()
    }

    private fun releaseWakeLock() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    private fun notification(paused: Boolean): Notification {
        val resume = packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            intent.action = PcTrainerRoutes.OPEN_TRAINING_ACTION
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(applicationInfo.loadLabel(packageManager))
            .setContentText(if (paused) "训练已暂停 · 点按返回" else "训练进行中 · 点按返回")
            .setContentIntent(resume)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private companion object {
        const val CHANNEL_ID = "pc_training_playback"
        const val NOTIFICATION_ID = 8105
    }
}
