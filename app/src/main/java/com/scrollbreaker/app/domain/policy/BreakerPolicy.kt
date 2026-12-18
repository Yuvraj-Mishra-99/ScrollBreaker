package com.scrollbreaker.app.domain.policy

/**
 * The simplified blocking rules.
 *
 * One continuous Instagram sitting of 15 minutes earns a 15-minute lock. Leaving
 * Instagram for at least 3 minutes resets the sitting. The lock always lifts on its
 * own when the countdown reaches zero.
 *
 * All enforcement durations are in milliseconds and are measured with
 * `SystemClock.elapsedRealtime()` so changing the wall clock cannot shorten them.
 */
object BreakerPolicy {
    const val SESSION_LIMIT_MILLIS: Long = 15L * 60L * 1_000L
    const val LOCK_MILLIS: Long = 15L * 60L * 1_000L
    const val SESSION_RESET_GRACE_MILLIS: Long = 180_000L
}
