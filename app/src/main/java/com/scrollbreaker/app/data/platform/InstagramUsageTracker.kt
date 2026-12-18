package com.scrollbreaker.app.data.platform

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.os.Build
import com.scrollbreaker.app.core.MonitoredApps
import com.scrollbreaker.app.core.TimeProvider

/**
 * Turns raw [UsageEvents] into Instagram foreground time and pickup counts.
 *
 * Multiple Instagram activities can be resumed at once (multi-window, PiP) and
 * activities inside the app hand off to each other constantly. A resumed-activity set
 * is therefore tracked instead of a single boolean: the app counts as foreground while
 * at least one Instagram activity is resumed, and internal hand-offs do not end the
 * interval. `ACTIVITY_STOPPED` counts as leaving, in addition to PAUSED/BACKGROUND.
 *
 * Sub-second remainders are carried between polls so 3-second polling does not shave
 * time off the 15-minute threshold.
 */
class InstagramUsageTracker(
    private val usageStatsManager: UsageStatsManager?,
    private val timeProvider: TimeProvider,
) {
    data class Tick(
        val foregroundSeconds: Long,
        val pickups: Int,
        val isForeground: Boolean,
    )

    private var lastQueryEnd: Long = 0L
    private val resumedActivities = mutableSetOf<String>()
    private var foregroundSince: Long? = null
    private var lastBackgroundAt: Long? = null
    private var pendingMillis: Long = 0L

    fun poll(): Tick {
        val manager = usageStatsManager ?: return Tick(0, 0, false)
        val now = timeProvider.nowMillis()

        if (lastQueryEnd == 0L || now < lastQueryEnd) {
            warmStart(manager, now)
            lastQueryEnd = now
            return Tick(
                foregroundSeconds = 0,
                pickups = 0,
                isForeground = resumedActivities.isNotEmpty(),
            )
        }

        var pickups = 0
        val events = manager.queryEvents(lastQueryEnd, now)
        if (events != null) {
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.packageName != MonitoredApps.INSTAGRAM) continue

                val timestamp = event.timeStamp.coerceIn(lastQueryEnd, now)
                val activityKey = event.className ?: FALLBACK_ACTIVITY_KEY
                val type = event.eventType

                if (isResume(type)) {
                    val wasEmpty = resumedActivities.isEmpty()
                    resumedActivities.add(activityKey)
                    if (wasEmpty) {
                        val backgroundedAt = lastBackgroundAt
                        if (backgroundedAt == null ||
                            timestamp - backgroundedAt >= PICKUP_MIN_BACKGROUND_MILLIS
                        ) {
                            pickups++
                        }
                    }
                    if (foregroundSince == null) foregroundSince = timestamp
                } else if (isPause(type)) {
                    resumedActivities.remove(activityKey)
                    if (resumedActivities.isEmpty()) {
                        foregroundSince?.let { startedAt ->
                            pendingMillis += (timestamp - startedAt).coerceAtLeast(0L)
                            foregroundSince = null
                            lastBackgroundAt = timestamp
                        }
                    }
                }
            }
        }

        // Still open: count up to now and advance the marker so the next poll does not
        // count the same milliseconds twice.
        if (resumedActivities.isNotEmpty()) {
            val startedAt = foregroundSince
            if (startedAt != null) {
                pendingMillis += (now - startedAt).coerceAtLeast(0L)
            }
            foregroundSince = now
        }

        lastQueryEnd = now
        val seconds = pendingMillis / 1_000L
        pendingMillis %= 1_000L

        return Tick(
            foregroundSeconds = seconds,
            pickups = pickups,
            isForeground = resumedActivities.isNotEmpty(),
        )
    }

    /**
     * After a process restart we only need to know whether Instagram is currently
     * open. Replaying recent events for that answer avoids double-counting seconds or
     * pickups the previous process already recorded.
     */
    private fun warmStart(manager: UsageStatsManager, now: Long) {
        resumedActivities.clear()
        foregroundSince = null
        lastBackgroundAt = null

        val events = manager.queryEvents(
            (now - WARM_START_LOOKBACK_MILLIS).coerceAtLeast(0L),
            now,
        ) ?: return

        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.packageName != MonitoredApps.INSTAGRAM) continue
            val activityKey = event.className ?: FALLBACK_ACTIVITY_KEY
            val type = event.eventType
            if (isResume(type)) {
                resumedActivities.add(activityKey)
            } else if (isPause(type)) {
                resumedActivities.remove(activityKey)
            }
        }
        if (resumedActivities.isNotEmpty()) foregroundSince = now
    }

    @Suppress("DEPRECATION") // Pre-API-29 devices emit MOVE_TO_FOREGROUND/BACKGROUND.
    private fun isResume(type: Int): Boolean =
        type == UsageEvents.Event.ACTIVITY_RESUMED ||
            type == UsageEvents.Event.MOVE_TO_FOREGROUND

    @Suppress("DEPRECATION")
    private fun isPause(type: Int): Boolean =
        type == UsageEvents.Event.ACTIVITY_PAUSED ||
            type == UsageEvents.Event.MOVE_TO_BACKGROUND ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                type == UsageEvents.Event.ACTIVITY_STOPPED)

    private companion object {
        const val WARM_START_LOOKBACK_MILLIS = 12L * 60L * 60L * 1_000L
        const val PICKUP_MIN_BACKGROUND_MILLIS = 2_000L
        const val FALLBACK_ACTIVITY_KEY = "unknown"
    }
}
