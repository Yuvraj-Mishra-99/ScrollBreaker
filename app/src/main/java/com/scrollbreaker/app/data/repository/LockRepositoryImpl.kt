package com.scrollbreaker.app.data.repository

import androidx.room.withTransaction
import com.scrollbreaker.app.core.TimeProvider
import com.scrollbreaker.app.data.local.LockSessionDao
import com.scrollbreaker.app.data.local.LockSessionEntity
import com.scrollbreaker.app.data.local.ScrollBreakerDatabase
import com.scrollbreaker.app.domain.model.ActiveLock
import com.scrollbreaker.app.domain.policy.BreakerPolicy
import com.scrollbreaker.app.domain.policy.LockTiming
import com.scrollbreaker.app.domain.repository.LockRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Persists cooldowns and keeps their countdown monotonic.
 *
 * A lock's authoritative deadline is [LockSessionEntity.endsAtElapsed] on a given
 * [LockSessionEntity.bootCount]. If the device rebooted, the deadline is re-based using
 * the last observed remaining time - never the wall clock - so moving the system clock
 * or rebooting cannot shorten a lock.
 */
class LockRepositoryImpl(
    private val database: ScrollBreakerDatabase,
    private val timeProvider: TimeProvider,
) : LockRepository {

    private val dao: LockSessionDao = database.lockSessionDao()

    override fun observeActiveLock(): Flow<ActiveLock?> =
        dao.observeActive().map { entity ->
            entity?.let { ensureCurrentBoot(it, touch = false) }
        }

    override suspend fun activeLock(): ActiveLock? =
        dao.active()?.let { ensureCurrentBoot(it, touch = true) }

    override suspend fun startLock(durationMillis: Long): ActiveLock = database.withTransaction {
        // Never allow two active cooldowns; reuse an existing one if a race occurred.
        dao.active()?.let { existing ->
            return@withTransaction ensureCurrentBoot(existing, touch = false)
        }

        val nowWall = timeProvider.nowMillis()
        val nowElapsed = timeProvider.elapsedRealtime()
        val boot = timeProvider.bootCount()
        val duration = durationMillis.coerceAtLeast(1L)

        val id = dao.insert(
            LockSessionEntity(
                startedAt = nowWall,
                endsAt = nowWall + duration,
                startedAtElapsed = nowElapsed,
                endsAtElapsed = nowElapsed + duration,
                lastObservedElapsed = nowElapsed,
                bootCount = boot,
            ),
        )
        ActiveLock(
            id = id,
            startedAtElapsed = nowElapsed,
            endsAtElapsed = nowElapsed + duration,
            bootCount = boot,
            isFromCurrentBoot = true,
        )
    }

    override suspend fun completeLock(id: Long, atWallClockMillis: Long) {
        dao.complete(id, atWallClockMillis)
    }

    override suspend fun touchLock(id: Long, nowElapsedMillis: Long) {
        dao.touch(id, nowElapsedMillis)
    }

    /**
     * Returns a lock whose elapsed deadline is valid for this boot. When the persisted
     * deadline belongs to an earlier boot it is re-based to `now + lastKnownRemaining`,
     * capped at the original duration. The operation is idempotent.
     */
    private suspend fun ensureCurrentBoot(
        entity: LockSessionEntity,
        touch: Boolean,
    ): ActiveLock {
        val nowElapsed = timeProvider.elapsedRealtime()
        val boot = timeProvider.bootCount()

        val bootChanged = when {
            boot >= 0 -> entity.bootCount != boot
            entity.bootCount >= 0 -> true
            entity.lastObservedElapsed > nowElapsed -> true
            else -> false
        }
        val needsRebase = bootChanged ||
            entity.endsAtElapsed <= 0L ||
            entity.lastObservedElapsed > nowElapsed

        if (needsRebase) {
            val duration = (entity.endsAt - entity.startedAt)
                .coerceIn(1L, BreakerPolicy.LOCK_MILLIS)
            val remaining = LockTiming.remainingAtLastObservation(
                endsAtElapsed = entity.endsAtElapsed,
                lastObservedElapsed = entity.lastObservedElapsed,
                durationMillis = duration,
            )
            val newEndsAt = nowElapsed + remaining

            dao.rebase(
                id = entity.id,
                startedAtElapsed = nowElapsed,
                endsAtElapsed = newEndsAt,
                lastObservedElapsed = nowElapsed,
                bootCount = boot,
            )
            return ActiveLock(
                id = entity.id,
                startedAtElapsed = nowElapsed,
                endsAtElapsed = newEndsAt,
                bootCount = boot,
                isFromCurrentBoot = true,
            )
        }

        if (touch) dao.touch(entity.id, nowElapsed)
        return ActiveLock(
            id = entity.id,
            startedAtElapsed = entity.startedAtElapsed,
            endsAtElapsed = entity.endsAtElapsed,
            bootCount = entity.bootCount,
            isFromCurrentBoot = true,
        )
    }
}
