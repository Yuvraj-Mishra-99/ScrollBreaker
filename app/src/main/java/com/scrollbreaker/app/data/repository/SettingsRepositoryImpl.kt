package com.scrollbreaker.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.scrollbreaker.app.data.local.SettingsKeys
import com.scrollbreaker.app.domain.model.BreakerSettings
import com.scrollbreaker.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

class SettingsRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<BreakerSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it.toSettings() }
        .distinctUntilChanged()

    override suspend fun current(): BreakerSettings = settings.first()

    override suspend fun update(transform: (BreakerSettings) -> BreakerSettings) {
        dataStore.edit { prefs ->
            prefs.writeSettings(transform(prefs.toSettings()))
        }
    }
}

private fun Preferences.toSettings(): BreakerSettings = BreakerSettings(
    monitoringEnabled = this[SettingsKeys.MONITORING_ENABLED] ?: true,
    intentPromptEnabled = this[SettingsKeys.INTENT_PROMPT_ENABLED] ?: true,
)

private fun MutablePreferences.writeSettings(settings: BreakerSettings) {
    this[SettingsKeys.MONITORING_ENABLED] = settings.monitoringEnabled
    this[SettingsKeys.INTENT_PROMPT_ENABLED] = settings.intentPromptEnabled
}
