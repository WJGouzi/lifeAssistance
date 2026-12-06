package com.lifeassistance.core.ui.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "theme_prefs")

@Singleton
class ThemeRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyMode = stringPreferencesKey("theme_mode")
    private val keyAccent = stringPreferencesKey("accent_palette")

    val themeConfig: Flow<ThemeConfig> = context.themeDataStore.data.map { prefs ->
        val mode = prefs[keyMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.DARK
        val accent = prefs[keyAccent]?.let { runCatching { AccentPalette.valueOf(it) }.getOrNull() }
            ?: AccentPalette.EMERALD
        ThemeConfig(mode = mode, accent = accent)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.themeDataStore.edit { it[keyMode] = mode.name }
    }

    suspend fun setAccentPalette(accent: AccentPalette) {
        context.themeDataStore.edit { it[keyAccent] = accent.name }
    }
}
