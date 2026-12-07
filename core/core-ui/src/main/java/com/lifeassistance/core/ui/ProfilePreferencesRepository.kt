package com.lifeassistance.core.ui

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ProfileGender(val label: String) {
    MALE("男性"),
    FEMALE("女性"),
}

private val Context.profileDataStore by preferencesDataStore(name = "profile_prefs")

@Singleton
class ProfilePreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val genderKey = stringPreferencesKey("gender")

    val gender = context.profileDataStore.data.map { prefs ->
        ProfileGender.entries.firstOrNull { it.name == prefs[genderKey] }
    }

    suspend fun setGender(gender: ProfileGender?) {
        context.profileDataStore.edit { prefs ->
            if (gender == null) prefs.remove(genderKey) else prefs[genderKey] = gender.name
        }
    }
}
