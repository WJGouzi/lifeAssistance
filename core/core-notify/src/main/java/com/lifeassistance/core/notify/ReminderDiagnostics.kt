package com.lifeassistance.core.notify

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class ReminderScheduleMode {
    EXACT, INEXACT,
}

data class RegisteredReminder(val triggerAtMillis: Long, val mode: ReminderScheduleMode)

enum class ReminderDeliveryOutcome {
    RECEIVED, SUBMITTED, DISABLED, NO_CONTENT, DUPLICATE, NOTIFICATIONS_BLOCKED, CHANNEL_BLOCKED, FAILED,
}

data class ReminderDeliveryAttempt(
    val requestCode: Int,
    val scheduledAtMillis: Long?,
    val receivedAtMillis: Long,
    val outcome: ReminderDeliveryOutcome,
)

data class ReminderDiagnosticState(
    val registrations: Map<Int, RegisteredReminder> = emptyMap(),
    val lastDelivery: ReminderDeliveryAttempt? = null,
)

@Singleton
class ReminderDiagnostics @Inject constructor(@ApplicationContext context: Context) {
    companion object {
        const val LOG_TAG = "ReminderDelivery"
        private const val REGISTRATION_PREFIX = "registered_"
        private const val LAST_DELIVERY = "last_delivery"
    }

    private val prefs = context.getSharedPreferences("reminder_diagnostics", Context.MODE_PRIVATE)
    private val mutableState = MutableStateFlow(
        ReminderDiagnosticState(
            registrations = prefs.all.mapNotNull { (key, value) ->
                if (!key.startsWith(REGISTRATION_PREFIX)) return@mapNotNull null
                val requestCode = key.removePrefix(REGISTRATION_PREFIX).toIntOrNull() ?: return@mapNotNull null
                val (timestamp, mode) = (value as? String)?.split('|')?.takeIf { it.size == 2 }
                    ?: return@mapNotNull null
                val triggerAtMillis = timestamp.toLongOrNull() ?: return@mapNotNull null
                val scheduleMode = ReminderScheduleMode.entries.firstOrNull { it.name == mode }
                    ?: return@mapNotNull null
                requestCode to RegisteredReminder(triggerAtMillis, scheduleMode)
            }.toMap(),
            lastDelivery = restoreLastDelivery(),
        ),
    )
    val state = mutableState.asStateFlow()

    @Synchronized
    internal fun registered(requestCode: Int, triggerAtMillis: Long, mode: ReminderScheduleMode) {
        val previous = mutableState.value.registrations[requestCode]
        Log.i(LOG_TAG, "registered request=$requestCode target=$triggerAtMillis mode=$mode previous=${previous?.triggerAtMillis}")
        prefs.edit().putString("$REGISTRATION_PREFIX$requestCode", "$triggerAtMillis|$mode").apply()
        mutableState.value = mutableState.value.copy(
            registrations = mutableState.value.registrations + (requestCode to RegisteredReminder(triggerAtMillis, mode)),
        )
    }

    @Synchronized
    internal fun cancelled(requestCode: Int) {
        if (requestCode !in mutableState.value.registrations) return
        Log.i(LOG_TAG, "cancelled request=$requestCode")
        prefs.edit().remove("$REGISTRATION_PREFIX$requestCode").apply()
        mutableState.value = mutableState.value.copy(registrations = mutableState.value.registrations - requestCode)
    }

    @Synchronized
    internal fun received(requestCode: Int, scheduledAtMillis: Long?, receivedAtMillis: Long): ReminderDeliveryAttempt {
        val attempt = ReminderDeliveryAttempt(
            requestCode, scheduledAtMillis, receivedAtMillis, ReminderDeliveryOutcome.RECEIVED,
        )
        Log.i(LOG_TAG, "received request=$requestCode target=$scheduledAtMillis at=${attempt.receivedAtMillis}")
        saveDelivery(attempt)
        return attempt
    }

    @Synchronized
    internal fun finished(attempt: ReminderDeliveryAttempt, outcome: ReminderDeliveryOutcome) {
        Log.i(
            LOG_TAG,
            "finished request=${attempt.requestCode} target=${attempt.scheduledAtMillis} at=${System.currentTimeMillis()} outcome=$outcome",
        )
        if (mutableState.value.lastDelivery == attempt) {
            saveDelivery(attempt.copy(outcome = outcome))
        }
    }

    private fun saveDelivery(attempt: ReminderDeliveryAttempt) {
        prefs.edit().putString(
            LAST_DELIVERY,
            "${attempt.requestCode}|${attempt.scheduledAtMillis ?: ""}|${attempt.receivedAtMillis}|${attempt.outcome}",
        ).apply()
        mutableState.value = mutableState.value.copy(lastDelivery = attempt)
    }

    private fun restoreLastDelivery(): ReminderDeliveryAttempt? {
        val (code, target, receivedAt, result) = prefs.getString(LAST_DELIVERY, null)?.split('|')
            ?.takeIf { it.size == 4 } ?: return null
        return ReminderDeliveryAttempt(
            requestCode = code.toIntOrNull() ?: return null,
            scheduledAtMillis = target.toLongOrNull(),
            receivedAtMillis = receivedAt.toLongOrNull() ?: return null,
            outcome = ReminderDeliveryOutcome.entries.firstOrNull { it.name == result } ?: return null,
        )
    }
}
