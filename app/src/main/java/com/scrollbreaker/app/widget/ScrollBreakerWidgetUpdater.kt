package com.scrollbreaker.app.widget

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.appwidget.AppWidgetManager
import com.scrollbreaker.app.MainActivity
import com.scrollbreaker.app.R
import com.scrollbreaker.app.core.TimeProvider
import com.scrollbreaker.app.core.formatClock
import com.scrollbreaker.app.core.formatDuration
import com.scrollbreaker.app.domain.policy.BreakerPolicy
import com.scrollbreaker.app.domain.repository.LockRepository
import com.scrollbreaker.app.domain.repository.SessionStateRepository
import com.scrollbreaker.app.domain.repository.StatsRepository

/**
 * Renders every ScrollBreaker widget from the same local repositories the app uses.
 * Updates are throttled because widgets are refreshed from the 3-second monitor loop.
 */
class ScrollBreakerWidgetUpdater(
    private val context: Context,
    private val statsRepository: StatsRepository,
    private val lockRepository: LockRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val timeProvider: TimeProvider,
) {
    @Volatile
    private var lastUpdatedElapsed = 0L

    suspend fun updateAll(force: Boolean = false) {
        val nowElapsed = timeProvider.elapsedRealtime()
        if (!force && nowElapsed - lastUpdatedElapsed < UPDATE_INTERVAL_MILLIS) return
        lastUpdatedElapsed = nowElapsed

        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, ScrollBreakerWidgetProvider::class.java),
        )
        if (ids.isEmpty()) return

        val today = statsRepository.snapshot(timeProvider.nowMillis())
        val lock = lockRepository.activeLock()
        val session = sessionStateRepository.current()

        val status = if (lock != null) {
            "Locked · ${formatClock(lock.remainingMillis(nowElapsed))} left"
        } else {
            "Active · ${formatClock(session.sessionMillis)} / " +
                formatClock(BreakerPolicy.SESSION_LIMIT_MILLIS)
        }

        val views = RemoteViews(context.packageName, R.layout.widget_scrollbreaker).apply {
            setTextViewText(R.id.widget_usage, formatDuration(today.instagramSeconds))
            setTextViewText(R.id.widget_status, status)
            setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent())
        }
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val UPDATE_INTERVAL_MILLIS = 15_000L
    }
}
