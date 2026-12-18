package com.scrollbreaker.app.domain.usecase

import com.scrollbreaker.app.core.TimeProvider
import com.scrollbreaker.app.domain.model.DashboardData
import com.scrollbreaker.app.domain.model.IntentDaySummary
import com.scrollbreaker.app.domain.model.OpportunityCost
import com.scrollbreaker.app.domain.policy.BreakerPolicy
import com.scrollbreaker.app.domain.repository.LockRepository
import com.scrollbreaker.app.domain.repository.IntentRepository
import com.scrollbreaker.app.domain.repository.SessionStateRepository
import com.scrollbreaker.app.domain.repository.SettingsRepository
import com.scrollbreaker.app.domain.repository.StatsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate

class ComputeOpportunityCostUseCase {
    operator fun invoke(instagramSeconds: Long): OpportunityCost {
        val minutes = (instagramSeconds.coerceAtLeast(0) / 60).toInt()
        return OpportunityCost(
            minutes = minutes,
            bookPages = (minutes / 2.5).toInt(),
            reels = minutes * 5,
            focusBlocks = minutes / 25,
        )
    }
}

/** Combines the Room/DataStore streams and a one-second ticker for the dashboard. */
class ObserveDashboardUseCase(
    private val statsRepository: StatsRepository,
    private val settingsRepository: SettingsRepository,
    private val lockRepository: LockRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val intentRepository: IntentRepository,
    private val timeProvider: TimeProvider,
    private val computeOpportunityCost: ComputeOpportunityCostUseCase,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<DashboardData> {
        val ticker = flow {
            while (true) {
                emit(timeProvider.nowMillis())
                delay(1_000)
            }
        }
        val todayFlow = ticker
            .map { now -> Instant.ofEpochMilli(now).atZone(timeProvider.zone()).toLocalDate() }
            .distinctUntilChanged()

        return todayFlow.flatMapLatest { today: LocalDate ->
            val core = combine(
                statsRepository.observeDay(today),
                settingsRepository.settings,
                lockRepository.observeActiveLock(),
                sessionStateRepository.state,
                ticker,
            ) { day, settings, activeLock, session, now ->
                DashboardData(
                    today = day,
                    settings = settings,
                    activeLock = activeLock,
                    opportunityCost = computeOpportunityCost(day.instagramSeconds),
                    intentSummary = IntentDaySummary(),
                    sessionMillis = session.sessionMillis,
                    sessionLimitMillis = BreakerPolicy.SESSION_LIMIT_MILLIS,
                    nowElapsedMillis = timeProvider.elapsedRealtime(),
                )
            }
            combine(core, intentRepository.observeDay(today)) { data, intents ->
                data.copy(intentSummary = intents)
            }
        }
    }
}
