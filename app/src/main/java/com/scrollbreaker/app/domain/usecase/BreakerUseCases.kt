package com.scrollbreaker.app.domain.usecase

import com.scrollbreaker.app.core.TimeProvider
import com.scrollbreaker.app.domain.model.ActiveLock
import com.scrollbreaker.app.domain.model.SessionState
import com.scrollbreaker.app.domain.model.SessionUpdate
import com.scrollbreaker.app.domain.policy.BreakerPolicy
import com.scrollbreaker.app.domain.repository.LockRepository
import com.scrollbreaker.app.domain.repository.SessionStateRepository

/**
 * Tracks one continuous Instagram sitting.
 *
 * Foreground milliseconds accumulate while Instagram is open. When Instagram leaves
 * the foreground the clock pauses; if it stays away for 30 seconds the sitting resets
 * to zero. Hitting 15 minutes starts a 15-minute lock and clears the sitting.
 *
 * Durations are monotonic. The wall clock is only used for the human-readable ledger.
 */
class TrackInstagramSessionUseCase(
    private val sessionStateRepository: SessionStateRepository,
    private val lockRepository: LockRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(foregroundMillis: Long, isForeground: Boolean): SessionUpdate {
        val nowElapsed = timeProvider.elapsedRealtime()
        val bootCount = timeProvider.bootCount()
        val activeLock = lockRepository.activeLock()

        if (activeLock != null) {
            // No session builds up while a cooldown is running.
            val cleared = SessionState(bootCount = bootCount)
            if (sessionStateRepository.current() != cleared) {
                sessionStateRepository.update { cleared }
            }
            return SessionUpdate(
                sessionMillis = 0,
                limitMillis = BreakerPolicy.SESSION_LIMIT_MILLIS,
                activeLock = activeLock,
                lockTriggered = false,
            )
        }

        var state = sessionStateRepository.current()

        // A reboot invalidates elapsedRealtime. The sitting effectively ended while the
        // device was off, so start clean on the new boot.
        if (bootCount >= 0 && state.bootCount != bootCount) {
            state = SessionState(bootCount = bootCount)
        } else if (state.bootCount < 0) {
            state = state.copy(bootCount = bootCount)
        }
        // Fallback when BOOT_COUNT is unavailable: an off-since value in the future can
        // only come from a previous boot.
        if (state.instagramOffSinceElapsed?.let { it > nowElapsed } == true) {
            state = SessionState(bootCount = bootCount)
        }

        val original = state
        val addedMillis = foregroundMillis.coerceAtLeast(0L)

        if (isForeground) {
            val offSince = state.instagramOffSinceElapsed
            if (offSince != null && nowElapsed - offSince >= BreakerPolicy.SESSION_RESET_GRACE_MILLIS) {
                state = state.copy(sessionMillis = 0)
            }
            state = state.copy(
                sessionMillis = state.sessionMillis + addedMillis,
                instagramOffSinceElapsed = null,
            )
        } else {
            state = state.copy(
                sessionMillis = state.sessionMillis + addedMillis,
                instagramOffSinceElapsed = state.instagramOffSinceElapsed ?: nowElapsed,
            )
            val offSince = state.instagramOffSinceElapsed
            if (offSince != null && nowElapsed - offSince >= BreakerPolicy.SESSION_RESET_GRACE_MILLIS) {
                state = state.copy(sessionMillis = 0)
            }
        }

        if (state.sessionMillis >= BreakerPolicy.SESSION_LIMIT_MILLIS) {
            val lock = lockRepository.startLock(BreakerPolicy.LOCK_MILLIS)
            sessionStateRepository.update { SessionState(bootCount = bootCount) }
            return SessionUpdate(
                sessionMillis = 0,
                limitMillis = BreakerPolicy.SESSION_LIMIT_MILLIS,
                activeLock = lock,
                lockTriggered = true,
            )
        }

        if (state != original) {
            sessionStateRepository.update { state }
        }
        return SessionUpdate(
            sessionMillis = state.sessionMillis,
            limitMillis = BreakerPolicy.SESSION_LIMIT_MILLIS,
            activeLock = null,
            lockTriggered = false,
        )
    }
}

/** Completes a cooldown whose monotonic deadline elapsed while the overlay was dead. */
class ReconcileLockUseCase(
    private val lockRepository: LockRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke() {
        val nowElapsed = timeProvider.elapsedRealtime()
        val lock = lockRepository.activeLock() ?: return
        if (lock.remainingMillis(nowElapsed) <= 0L) {
            lockRepository.completeLock(lock.id, timeProvider.nowMillis())
        }
    }
}

/**
 * Called from the BOOT_COMPLETED receiver. Re-bases an active lock onto the new boot
 * (using the last persisted remaining time, never the wall clock) and returns it if it
 * still needs to be enforced.
 */
class RestoreLockAfterBootUseCase(
    private val lockRepository: LockRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(): ActiveLock? {
        val nowElapsed = timeProvider.elapsedRealtime()
        val lock = lockRepository.activeLock() ?: return null
        if (lock.remainingMillis(nowElapsed) <= 0L) {
            lockRepository.completeLock(lock.id, timeProvider.nowMillis())
            return null
        }
        return lock
    }
}
