package com.scrollbreaker.app.domain.policy

/** Pure timing math shared by the lock repository and its tests. */
object LockTiming {

    /**
     * Remaining cooldown to re-apply after a reboot.
     *
     * [endsAtElapsed] and [lastObservedElapsed] are monotonic values from the previous
     * boot. The lock may not be shortened below zero or stretched beyond its original
     * [durationMillis]. Legacy rows without monotonic data get the full duration, which
     * is conservative. The wall clock is deliberately not an input.
     */
    fun remainingAtLastObservation(
        endsAtElapsed: Long,
        lastObservedElapsed: Long,
        durationMillis: Long,
    ): Long {
        val duration = durationMillis.coerceAtLeast(1L)
        if (endsAtElapsed <= 0L) return duration
        return (endsAtElapsed - lastObservedElapsed).coerceIn(0L, duration)
    }
}
