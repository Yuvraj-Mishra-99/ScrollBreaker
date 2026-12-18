package com.scrollbreaker.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

// User rules and the continuous-session window. Both stay on the device.
val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "scrollbreaker_settings",
)

val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "scrollbreaker_session",
)

object SettingsKeys {
    val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
    val INTENT_PROMPT_ENABLED = booleanPreferencesKey("intent_prompt_enabled")
}

object SessionKeys {
    val SESSION_MILLIS = longPreferencesKey("session_millis")
    val INSTAGRAM_OFF_SINCE_ELAPSED = longPreferencesKey("instagram_off_since_elapsed")
    val BOOT_COUNT = intPreferencesKey("boot_count")
}
