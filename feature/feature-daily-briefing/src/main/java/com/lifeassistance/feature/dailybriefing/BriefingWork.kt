package com.lifeassistance.feature.dailybriefing

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.lifeassistance.core.toolapi.ToolVisibility
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

internal const val briefingTool = "daily_briefing"
internal const val briefingLog = "BriefingDelivery"
private const val workTag = "briefing-publication"
private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface BriefingWorkEntry {
    fun coordinator(): BriefingUpdates
}

class BriefingWork(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val coordinator = EntryPointAccessors.fromApplication(applicationContext, BriefingWorkEntry::class.java).coordinator()
        val edition = inputData.getString("edition")
        val slot = edition?.let { BriefingSlot(BriefingEdition.valueOf(it), inputData.getLong("start", 0)) }
        val test = inputData.getString("test").orEmpty()
        try {
            val again = if (slot == null) {
                coordinator.sync()
                false
            } else {
                // 已唤醒的短窗口内复用同一任务，避免每次重试都被系统延后。
                var pending = coordinator.check(slot, test)
                val deadline = minOf(slot.start + 8 * 60_000, System.currentTimeMillis() + 5 * 60_000)
                while (pending && System.currentTimeMillis() + 15_000 < deadline) {
                    delay(15_000)
                    pending = coordinator.check(slot, test)
                }
                pending
            }
            if (again) Result.retry() else Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(briefingLog, "联网检查未完成 ${e.javaClass.simpleName}")
            if (slot?.expired(System.currentTimeMillis()) == false || (slot == null && runAttemptCount < 3)) {
                Result.retry()
            } else {
                Result.success()
            }
        }
    }
}

@Singleton
class BriefingUpdates @Inject internal constructor(
    @ApplicationContext private val context: Context,
    private val visibility: ToolVisibility,
    private val notifications: BriefingNotifications,
) {
    private val work get() = WorkManager.getInstance(context)
    private val prefs = context.getSharedPreferences("briefing_schedule", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val http by lazy {
        OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).build()
    }

    fun setVisible(visible: Boolean) {
        if (!visible) {
            work.cancelAllWorkByTag(workTag)
            BriefingEdition.entries.forEach { BriefingWakeup.cancel(context, it) }
            notifications.cancel()
            return
        }
        // 系统持久化计划并负责重启恢复。低频同步覆盖在其他设备修改的早晚报时刻。
        val request = PeriodicWorkRequestBuilder<BriefingWork>(3, TimeUnit.HOURS)
            .setConstraints(network).addTag(workTag).build()
        work.enqueueUniquePeriodicWork("$workTag-plan", ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun refresh() { enqueueSync() }

    internal fun enqueueSync(): Operation? {
        if (visibility.isHidden(briefingTool)) return null
        val request = OneTimeWorkRequestBuilder<BriefingWork>().setConstraints(network).addTag(workTag).build()
        return work.enqueueUniqueWork("$workTag-sync", ExistingWorkPolicy.REPLACE, request)
    }

    private fun read(path: String): String {
        val request = Request.Builder().url(latestBriefingUrl + path + "?at=" + System.currentTimeMillis())
            .header("Cache-Control", "no-cache").build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException()
            val source = body.source()
            if (source.request(16_385)) throw IOException("简报状态过大")
            source.readUtf8()
        }
    }

    private fun name(slot: BriefingSlot, test: String) = "$workTag-$test-${slot.key}-${slot.start}"

    internal fun wake(slot: BriefingSlot, test: String): Operation? {
        if (visibility.isHidden(briefingTool) || !notifications.allowed() || slot.expired(System.currentTimeMillis())) return null
        if (test.isEmpty() && prefs.getLong(slot.key, 0) != slot.start) return null
        val request = checkRequest(slot, test)
        if (Build.VERSION.SDK_INT >= 31) request.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        return work.enqueueUniqueWork(name(slot, test), ExistingWorkPolicy.REPLACE, request.build())
    }

    private fun checkRequest(slot: BriefingSlot, test: String) =
        OneTimeWorkRequestBuilder<BriefingWork>()
            .setInputData(workDataOf("start" to slot.start, "edition" to slot.edition.name, "test" to test))
            .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
            .setConstraints(network).addTag(workTag)

    internal fun schedule(slot: BriefingSlot, test: String = "") {
        if (visibility.isHidden(briefingTool) || !notifications.allowed()) return
        val delay = (slot.start + firstCheckMs - System.currentTimeMillis()).coerceAtLeast(0)
        val request = checkRequest(slot, test).setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        work.enqueueUniqueWork(name(slot, test), ExistingWorkPolicy.KEEP, request)
        BriefingWakeup.schedule(context, slot, test)
        Log.i(briefingLog, "排队 ${slot.key} start=${slot.start} delay=$delay test=${test.isNotEmpty()}")
    }

    internal suspend fun sync() = mutex.withLock {
        if (visibility.isHidden(briefingTool) || !notifications.allowed()) return@withLock
        val settings = read("api/push-settings")
        for (slot in briefingSlots(settings, System.currentTimeMillis())) {
            val current = if (notifications.handled(slot, "")) slot.tomorrow() else slot
            val previous = prefs.getLong(slot.key, 0)
            if (previous != current.start && previous != 0L) {
                work.cancelUniqueWork(name(slot.copy(start = previous), ""))
                BriefingWakeup.cancel(context, slot.edition)
            }
            prefs.edit().putLong(slot.key, current.start).apply()
            schedule(current)
        }
    }

    internal suspend fun check(slot: BriefingSlot, test: String): Boolean = mutex.withLock {
        val now = System.currentTimeMillis()
        if (visibility.isHidden(briefingTool)) return@withLock false
        if (test.isNotEmpty()) {
            if (!context.packageName.endsWith(".debug") || !testDirectory.matches(test)) return@withLock false
        } else if (prefs.getLong(slot.key, 0) != slot.start) return@withLock false
        if (now < slot.start) return@withLock true
        if (!slot.expired(now) && !notifications.handled(slot, test) && notifications.allowed()) {
            val prefix = if (test.isEmpty()) "" else "$test/"
            val response = read(prefix + "briefing-ready.json")
            val checked = System.currentTimeMillis()
            val result = slot.publication(response, checked)
            Log.i(briefingLog, "查询 ${slot.key} at=$checked result=${result.javaClass.simpleName}")
            when (result) {
                Publication.Pending -> return@withLock true
                Publication.Skipped -> notifications.markHandled(slot, test)
                is Publication.Ready -> notifications.post(slot, result, test, checked)
            }
        }
        if (test.isEmpty()) {
            val next = slot.tomorrow()
            prefs.edit().putLong(slot.key, next.start).apply()
            schedule(next)
        }
        false
    }
}
