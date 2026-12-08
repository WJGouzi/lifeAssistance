package com.lifeassistance.feature.dailybriefing

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lifeassistance.core.toolapi.observeLocalDay
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private val Context.briefingDataStore by preferencesDataStore(name = "daily_briefing")
private val lastOpenedDayKey = longPreferencesKey("last_opened_day")

@Singleton
class BriefingReadingPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val readToday: Flow<Boolean> = context.briefingDataStore.data
        .catch { error ->
            if (error !is IOException) throw error
            emit(emptyPreferences())
        }
        .combine(observeLocalDay(context)) { preferences, today ->
            preferences[lastOpenedDayKey] == today.toEpochDay()
        }
        .distinctUntilChanged()

    suspend fun recordOpened() {
        val today = LocalDate.now().toEpochDay()
        try {
            context.briefingDataStore.edit { it[lastOpenedDayKey] = today }
        } catch (error: IOException) {
            Log.w("DailyBriefing", "Failed to save the opening date", error)
        }
    }
}
