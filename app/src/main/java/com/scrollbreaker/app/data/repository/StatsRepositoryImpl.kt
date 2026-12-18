package com.scrollbreaker.app.data.repository

import com.scrollbreaker.app.core.TimeProvider
import com.scrollbreaker.app.data.local.UsageDayDao
import com.scrollbreaker.app.data.local.UsageDayEntity
import com.scrollbreaker.app.domain.model.DailyStats
import com.scrollbreaker.app.domain.repository.StatsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate

class StatsRepositoryImpl(
    private val dao: UsageDayDao,
    private val timeProvider: TimeProvider,
) : StatsRepository {

    override fun observeDay(date: LocalDate): Flow<DailyStats> =
        dao.observe(date.toString()).map { it?.toDomain() ?: DailyStats.empty(date) }

    override suspend fun snapshot(at: Long): DailyStats {
        val key = dateKey(at)
        return dao.get(key)?.toDomain() ?: DailyStats.empty(LocalDate.parse(key))
    }

    override suspend fun recordUsage(seconds: Long, pickups: Int, at: Long) {
        if (seconds <= 0 && pickups <= 0) return
        val date = dateKey(at)
        dao.insertIfMissing(UsageDayEntity(date = date))
        dao.addUsage(date, seconds, pickups)
    }

    private fun dateKey(at: Long): String =
        Instant.ofEpochMilli(at).atZone(timeProvider.zone()).toLocalDate().toString()
}

private fun UsageDayEntity.toDomain(): DailyStats = DailyStats(
    date = LocalDate.parse(date),
    instagramSeconds = instagramSeconds,
    pickups = pickups,
)
