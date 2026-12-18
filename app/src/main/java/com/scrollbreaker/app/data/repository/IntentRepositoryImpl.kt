package com.scrollbreaker.app.data.repository

import com.scrollbreaker.app.core.TimeProvider
import com.scrollbreaker.app.data.local.IntentEventDao
import com.scrollbreaker.app.data.local.IntentEventEntity
import com.scrollbreaker.app.domain.model.IntentDaySummary
import com.scrollbreaker.app.domain.model.IntentReason
import com.scrollbreaker.app.domain.repository.IntentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class IntentRepositoryImpl(
    private val dao: IntentEventDao,
    private val timeProvider: TimeProvider,
) : IntentRepository {

    override fun observeDay(date: LocalDate): Flow<IntentDaySummary> {
        val zone = timeProvider.zone()
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return dao.observeCounts(start, end).map { rows ->
            val counts = rows.mapNotNull { row ->
                IntentReason.fromStorageKey(row.reason)?.let { it to row.count }
            }.toMap()
            IntentDaySummary(total = counts.values.sum(), counts = counts)
        }
    }

    override suspend fun record(reason: IntentReason, at: Long) {
        dao.insert(
            IntentEventEntity(
                reason = reason.storageKey,
                occurredAt = at,
            ),
        )
    }
}
