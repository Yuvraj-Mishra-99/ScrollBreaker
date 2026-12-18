package com.scrollbreaker.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.scrollbreaker.app.data.local.SessionKeys
import com.scrollbreaker.app.domain.model.SessionState
import com.scrollbreaker.app.domain.repository.SessionStateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

class SessionStateRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
) : SessionStateRepository {

    override val state: Flow<SessionState> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it.toSessionState() }
        .distinctUntilChanged()

    override suspend fun current(): SessionState = state.first()

    override suspend fun update(
        transform: (SessionState) -> SessionState,
    ): SessionState {
        var result: SessionState? = null
        dataStore.edit { prefs ->
            val next = transform(prefs.toSessionState())
            result = next
            prefs[SessionKeys.SESSION_MILLIS] = next.sessionMillis
            prefs[SessionKeys.BOOT_COUNT] = next.bootCount
            val offSince = next.instagramOffSinceElapsed
            if (offSince == null) {
                prefs.remove(SessionKeys.INSTAGRAM_OFF_SINCE_ELAPSED)
            } else {
                prefs[SessionKeys.INSTAGRAM_OFF_SINCE_ELAPSED] = offSince
            }
        }
        return checkNotNull(result)
    }
}

private fun Preferences.toSessionState(): SessionState = SessionState(
    sessionMillis = this[SessionKeys.SESSION_MILLIS] ?: 0,
    instagramOffSinceElapsed = this[SessionKeys.INSTAGRAM_OFF_SINCE_ELAPSED],
    bootCount = this[SessionKeys.BOOT_COUNT] ?: -1,
)
