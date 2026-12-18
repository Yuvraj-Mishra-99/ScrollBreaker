package com.scrollbreaker.app.domain.repository

import com.scrollbreaker.app.domain.model.ActiveLock
import com.scrollbreaker.app.domain.model.BreakerSettings
import com.scrollbreaker.app.domain.model.DailyStats
import com.scrollbreaker.app.domain.model.IntentDaySummary
import com.scrollbreaker.app.domain.model.IntentReason
import com.scrollbreaker.app.domain.model.SessionState
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface SettingsRepository {
    val settings: Flow<BreakerSettings>
    suspend fun current(): BreakerSettings
    suspend fun update(transform: (BreakerSettings) -> BreakerSettings)
}

interface StatsRepository {
    fun observeDay(date: LocalDate): Flow<DailyStats>
    suspend fun snapshot(at: Long): DailyStats
    suspend fun recordUsage(seconds: Long, pickups: Int, at: Long)
}

interface LockRepository {
    fun observeActiveLock(): Flow<ActiveLock?>
    suspend fun activeLock(): ActiveLock?
    suspend fun startLock(durationMillis: Long): ActiveLock
    suspend fun completeLock(id: Long, atWallClockMillis: Long)
    suspend fun touchLock(id: Long, nowElapsedMillis: Long)
}

interface SessionStateRepository {
    val state: Flow<SessionState>
    suspend fun current(): SessionState
    suspend fun update(transform: (SessionState) -> SessionState): SessionState
}

interface IntentRepository {
    fun observeDay(date: LocalDate): Flow<IntentDaySummary>
    suspend fun record(reason: IntentReason, at: Long)
}
