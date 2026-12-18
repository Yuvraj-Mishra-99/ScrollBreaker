package com.scrollbreaker.app.domain.model

/** User-controlled settings, persisted in DataStore. */
data class BreakerSettings(
    val monitoringEnabled: Boolean = true,
    val intentPromptEnabled: Boolean = true,
)

/**
 * Continuous Instagram session state, persisted in DataStore.
 *
 * Times are monotonic (`elapsedRealtime`) and tagged with the boot that produced them.
 * [instagramOffSinceElapsed] is set when Instagram leaves the foreground. If it stays
 * off for [com.scrollbreaker.app.domain.policy.BreakerPolicy.SESSION_RESET_GRACE_MILLIS]
 * the sitting resets; a quicker return resumes where it left off.
 */
data class SessionState(
    val sessionMillis: Long = 0,
    val instagramOffSinceElapsed: Long? = null,
    val bootCount: Int = -1,
)

/**
 * A currently enforced cooldown.
 *
 * The countdown is driven by [endsAtElapsed] on the current boot. After a reboot the
 * persisted remaining time is re-based onto the new boot; the wall clock is never used
 * to shorten a lock.
 */
data class ActiveLock(
    val id: Long,
    val startedAtElapsed: Long,
    val endsAtElapsed: Long,
    val bootCount: Int,
    val isFromCurrentBoot: Boolean,
) {
    fun remainingMillis(nowElapsed: Long): Long =
        if (isFromCurrentBoot) {
            (endsAtElapsed - nowElapsed).coerceAtLeast(0L)
        } else {
            // The persisted deadline belongs to an earlier boot. Until the repository
            // re-bases it, report a conservative full lock rather than 00:00.
            com.scrollbreaker.app.domain.policy.BreakerPolicy.LOCK_MILLIS
        }

    fun totalMillis(): Long =
        if (isFromCurrentBoot) {
            (endsAtElapsed - startedAtElapsed).coerceAtLeast(1L)
        } else {
            com.scrollbreaker.app.domain.policy.BreakerPolicy.LOCK_MILLIS
        }
}

/** Result of one continuous-session evaluation. */
data class SessionUpdate(
    val sessionMillis: Long,
    val limitMillis: Long,
    val activeLock: ActiveLock?,
    val lockTriggered: Boolean,
)
