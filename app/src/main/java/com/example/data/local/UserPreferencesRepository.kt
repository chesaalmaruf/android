package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "suara_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val IS_FIRST_LAUNCH = booleanPreferencesKey("is_first_launch")
        val DEVICE_UID = stringPreferencesKey("device_uid")
        val IS_SIMULATED_OFFLINE = booleanPreferencesKey("is_simulated_offline")
        val API_BASE_URL = stringPreferencesKey("api_base_url")
    }

    val isFirstLaunch: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.IS_FIRST_LAUNCH] ?: true
    }

    val isSimulatedOffline: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.IS_SIMULATED_OFFLINE] ?: false
    }

    val apiBaseUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.API_BASE_URL]?.ifBlank { BuildConfig.API_BASE_URL } ?: BuildConfig.API_BASE_URL
    }

    suspend fun completeOnboarding() {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_FIRST_LAUNCH] = false
        }
    }

    suspend fun setSimulatedOffline(offline: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_SIMULATED_OFFLINE] = offline
        }
    }

    suspend fun setApiBaseUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.API_BASE_URL] = url.trim()
        }
    }

    suspend fun getOrCreateDeviceUid(): String {
        val current = context.dataStore.data.first()[Keys.DEVICE_UID]
        if (!current.isNullOrBlank()) return current
        val created = UUID.randomUUID().toString()
        context.dataStore.edit { prefs ->
            prefs[Keys.DEVICE_UID] = created
        }
        return created
    }
}
