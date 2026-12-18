package com.scrollbreaker.app.service

import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.os.IBinder
import com.scrollbreaker.app.ScrollBreakerApp
import com.scrollbreaker.app.data.platform.InstagramUsageTracker
import com.scrollbreaker.app.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The always-on foreground service.
 *
 * Every few seconds it asks [InstagramUsageTracker] for Instagram seconds since the
 * last poll, writes them to Room, and feeds them to the continuous-session tracker.
 * A 15-minute continuous sitting starts a 15-minute lock; elapsed locks are
 * reconciled even if the overlay process was not running.
 */
class UsageMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var container: AppContainer
    private lateinit var tracker: InstagramUsageTracker

    private var lastNotificationAt = 0L
    private var lastNotificationForeground = false
    private var usageAccessNoticeShown = false
    private var lastOverlayStartAt = 0L
    private var lastElapsedAt = 0L

    override fun onCreate() {
        super.onCreate()
        container = (application as ScrollBreakerApp).container
        container.notificationHelper.createChannels()

        tracker = InstagramUsageTracker(
            usageStatsManager = getSystemService(UsageStatsManager::class.java),
            timeProvider = container.timeProvider,
        )

        startForeground(
            NotificationHelper.MONITORING_ID,
            container.notificationHelper.monitoringNotification(0, false),
        )
        scope.launch { monitorLoop() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        if (::container.isInitialized) container.usageForegroundSignal.update(false)
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun monitorLoop() {
        while (currentCoroutineContext().isActive) {
            val now = container.timeProvider.nowMillis()
            val nowElapsed = container.timeProvider.elapsedRealtime()
            val intervalMillis = if (lastElapsedAt == 0L) {
                0L
            } else {
                (nowElapsed - lastElapsedAt).coerceIn(0L, MAX_SESSION_INTERVAL_MILLIS)
            }
            lastElapsedAt = nowElapsed

            if (!container.settingsRepository.current().monitoringEnabled) {
                stopSelf()
                return
            }

            container.reconcileLockUseCase()
            val activeLockAtPoll = container.lockRepository.activeLock()

            val hasUsageAccess = container.permissionChecker.hasUsageAccess()
            if (!hasUsageAccess && !usageAccessNoticeShown) {
                usageAccessNoticeShown = true
                container.notificationHelper.showUsageAccessMissing()
            } else if (hasUsageAccess) {
                usageAccessNoticeShown = false
            }

            val tick = if (hasUsageAccess) {
                tracker.poll()
            } else {
                InstagramUsageTracker.Tick(foregroundSeconds = 0, pickups = 0, isForeground = false)
            }
            container.usageForegroundSignal.update(tick.isForeground)

            // Time spent behind the lock overlay is not usable Instagram time, so it is
            // neither added to today's total nor carried into the next sitting.
            if (activeLockAtPoll == null && (tick.foregroundSeconds > 0 || tick.pickups > 0)) {
                container.statsRepository.recordUsage(
                    seconds = tick.foregroundSeconds,
                    pickups = tick.pickups,
                    at = now,
                )
            }

            // The continuous sitting is measured on the monotonic clock. UsageStats is
            // only used to decide whether Instagram is in front (and to split the final
            // poll when it left mid-interval).
            val foregroundPortionMillis = if (tick.isForeground) {
                intervalMillis
            } else {
                minOf(intervalMillis, tick.foregroundSeconds * 1_000L)
            }
            val session = container.trackInstagramSessionUseCase(
                foregroundMillis = if (activeLockAtPoll == null) foregroundPortionMillis else 0L,
                isForeground = tick.isForeground,
            )

            if (session.lockTriggered) {
                LockOverlayService.start(this@UsageMonitorService)
            }

            // Keep the overlay alive while Instagram is in front. Starting an
            // already-running service is a no-op.
            if (session.activeLock != null &&
                tick.isForeground &&
                now - lastOverlayStartAt > 15_000L &&
                container.permissionChecker.canDrawOverlays()
            ) {
                lastOverlayStartAt = now
                LockOverlayService.start(this)
            }

            updateNotification(tick.isForeground, now)
            container.widgetUpdater.updateAll()
            delay(
                when {
                    activeLockAtPoll != null -> LOCKED_POLL_MILLIS
                    tick.isForeground -> FOREGROUND_POLL_MILLIS
                    else -> IDLE_POLL_MILLIS
                },
            )
        }
    }

    private suspend fun updateNotification(instagramOpen: Boolean, now: Long) {
        if (now - lastNotificationAt < 30_000L && instagramOpen == lastNotificationForeground) return
        lastNotificationAt = now
        lastNotificationForeground = instagramOpen
        val today = container.statsRepository.snapshot(now)
        container.notificationHelper.updateMonitoring(today.instagramSeconds, instagramOpen)
    }

    private companion object {
        const val FOREGROUND_POLL_MILLIS = 3_000L
        const val LOCKED_POLL_MILLIS = 1_000L
        const val IDLE_POLL_MILLIS = 15_000L
        const val MAX_SESSION_INTERVAL_MILLIS = 10_000L
    }
}
