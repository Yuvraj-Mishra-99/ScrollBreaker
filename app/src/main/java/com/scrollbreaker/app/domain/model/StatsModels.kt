package com.scrollbreaker.app.domain.model

import com.scrollbreaker.app.domain.policy.BreakerPolicy
import java.time.LocalDate

/** One row per calendar day. */
data class DailyStats(
    val date: LocalDate,
    val instagramSeconds: Long = 0,
    val pickups: Int = 0,
) {
    companion object {
        fun empty(date: LocalDate): DailyStats = DailyStats(date = date)
    }
}

/**
 * What the wasted time could have bought instead.
 * Rates: 2.5 minutes per book page, 12 seconds per Reel, 25 minutes per focus block.
 */
data class OpportunityCost(
    val minutes: Int,
    val bookPages: Int,
    val reels: Int,
    val focusBlocks: Int,
)

data class DashboardData(
    val today: DailyStats,
    val settings: BreakerSettings,
    val activeLock: ActiveLock?,
    val opportunityCost: OpportunityCost,
    val intentSummary: IntentDaySummary,
    val sessionMillis: Long,
    val sessionLimitMillis: Long,
    val nowElapsedMillis: Long,
) {
    companion object {
        fun empty(today: LocalDate, nowElapsedMillis: Long): DashboardData = DashboardData(
            today = DailyStats.empty(today),
            settings = BreakerSettings(),
            activeLock = null,
            opportunityCost = OpportunityCost(minutes = 0, bookPages = 0, reels = 0, focusBlocks = 0),
            intentSummary = IntentDaySummary(),
            sessionMillis = 0,
            sessionLimitMillis = BreakerPolicy.SESSION_LIMIT_MILLIS,
            nowElapsedMillis = nowElapsedMillis,
        )
    }
}
