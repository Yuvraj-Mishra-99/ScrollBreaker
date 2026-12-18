package com.scrollbreaker.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Test

class LockTimingTest {

    private val fifteenMinutes = 15 * 60_000L

    @Test
    fun `reboot preserves the last observed remaining time`() {
        assertEquals(
            5 * 60_000L,
            LockTiming.remainingAtLastObservation(
                endsAtElapsed = 20 * 60_000L,
                lastObservedElapsed = 15 * 60_000L,
                durationMillis = fifteenMinutes,
            ),
        )
    }

    @Test
    fun `legacy row without monotonic data gets a full lock`() {
        assertEquals(
            fifteenMinutes,
            LockTiming.remainingAtLastObservation(
                endsAtElapsed = 0L,
                lastObservedElapsed = 0L,
                durationMillis = fifteenMinutes,
            ),
        )
    }

    @Test
    fun `remaining is capped to the original duration`() {
        assertEquals(
            fifteenMinutes,
            LockTiming.remainingAtLastObservation(
                endsAtElapsed = 99 * 60_000L,
                lastObservedElapsed = 1L,
                durationMillis = fifteenMinutes,
            ),
        )
    }

    @Test
    fun `an already elapsed lock stays at zero`() {
        assertEquals(
            0L,
            LockTiming.remainingAtLastObservation(
                endsAtElapsed = 10 * 60_000L,
                lastObservedElapsed = 12 * 60_000L,
                durationMillis = fifteenMinutes,
            ),
        )
    }
}
