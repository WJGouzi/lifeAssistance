package com.lifeassistance.feature.dietguide

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dietGuideDataStore by preferencesDataStore(name = "diet_guide_prefs")

@Singleton
class DietGuidePreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val payloadKey = stringPreferencesKey("diet_payload_json")

    val payloadFlow: Flow<DietBackupPayload> = context.dietGuideDataStore.data.map { prefs ->
        prefs[payloadKey]?.let { raw ->
            runCatching { json.decodeFromString<DietBackupPayload>(raw) }.getOrNull()
        } ?: DietBackupPayload()
    }

    val summaryCache: Flow<DietSummaryCache> = payloadFlow.map { payload ->
        val todayKey = LocalDate.now().toString()
        val todayPlan = payload.savedDays.firstOrNull { it.dateKey == todayKey }
        val hour = LocalTime.now().hour
        val mealLabel = when {
            hour in 5..9 -> "早餐"
            hour in 10..13 -> "午餐"
            else -> "晚餐"
        }
        DietSummaryCache(
            openedToday = todayPlan?.opened == true,
            activeMealLabel = mealLabel,
            region = payload.profile.region,
            primaryGoal = payload.profile.goals.firstOrNull()?.substringBefore('/').orEmpty(),
        )
    }

    suspend fun getPayload(): DietBackupPayload = payloadFlow.first()

    /**
     * 读取随包内置的官方部委食养指南 JSON 菜谱资产（可由 scripts/导入官方食养菜谱.py 持续扩容）。
     */
    fun loadBundledOfficialRecipes(): List<DietRecipe> = runCatching {
        context.assets.open("official_ministry_recipes.json").bufferedReader().use { reader ->
            RemoteJsonRecipeSource.parseRemoteJson(reader.readText(), json, "卫健委食养指南示例")
        }
    }.getOrDefault(emptyList())

    suspend fun updatePayload(transform: (DietBackupPayload) -> DietBackupPayload) {
        context.dietGuideDataStore.edit { prefs ->
            val current = prefs[payloadKey]?.let { raw ->
                runCatching { json.decodeFromString<DietBackupPayload>(raw) }.getOrNull()
            } ?: DietBackupPayload()
            val updated = transform(current)
            prefs[payloadKey] = json.encodeToString(updated)
        }
    }

    suspend fun exportBackupPayload(): DietBackupPayload = getPayload()

    suspend fun importBackupPayload(payload: DietBackupPayload) {
        context.dietGuideDataStore.edit { prefs ->
            prefs[payloadKey] = json.encodeToString(payload)
        }
    }
}
