package com.lifeassistance.feature.shouldercare

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.shoulderCareDataStore by preferencesDataStore(name = "shoulder_care_prefs")

@Singleton
class ShoulderCarePreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val selectedPlanKey = stringPreferencesKey("selected_plan_id")

    val selectedPlanId: Flow<String> = context.shoulderCareDataStore.data.map { prefs ->
        prefs[selectedPlanKey] ?: ShoulderCareCatalog.plans.first().id
    }

    suspend fun setSelectedPlanId(planId: String) {
        context.shoulderCareDataStore.edit { prefs ->
            prefs[selectedPlanKey] = planId
        }
    }
}
