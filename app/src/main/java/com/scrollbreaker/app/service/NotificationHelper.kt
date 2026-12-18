package com.scrollbreaker.app.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.scrollbreaker.app.MainActivity
import com.scrollbreaker.app.R
import com.scrollbreaker.app.core.formatClock
import com.scrollbreaker.app.core.formatDuration

/** Notification channels, copy and pending intents in one place. */
class NotificationHelper(private val context: Context) {

    private val manager: NotificationManager =
        context.getSystemService(NotificationManager::class.java)

    fun createChannels() {
        createChannel(
            id = CHANNEL_MONITORING,
            name = "Usage monitor",
            importance = NotificationManager.IMPORTANCE_LOW,
            description = "Ongoing Instagram tracking while protection is on.",
        )
        createChannel(
            id = CHANNEL_LOCKS,
            name = "Locks",
            importance = NotificationManager.IMPORTANCE_HIGH,
            description = "Cooldown locks and setup problems that stop protection.",
        )
    }

    private fun createChannel(id: String, name: String, importance: Int, description: String) {
        val channel = NotificationChannel(id, name, importance).apply {
            this.description = description
            setShowBadge(importance >= NotificationManager.IMPORTANCE_HIGH)
        }
        manager.createNotificationChannel(channel)
    }

    fun monitoringNotification(instagramSeconds: Long, instagramOpen: Boolean): Notification {
        val suffix = if (instagramOpen) " · open now" else ""
        return base(CHANNEL_MONITORING)
            .setContentTitle("ScrollBreaker is watching Instagram")
            .setContentText("${formatDuration(instagramSeconds)} today$suffix")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppPendingIntent())
            .build()
    }

    fun updateMonitoring(instagramSeconds: Long, instagramOpen: Boolean) {
        post(MONITORING_ID, monitoringNotification(instagramSeconds, instagramOpen))
    }

    fun lockServiceNotification(remainingMillis: Long?): Notification {
        val text = remainingMillis?.let { "${formatClock(it)} left in this cooldown." }
            ?: "The countdown is running."
        return base(CHANNEL_LOCKS)
            .setContentTitle("Instagram is locked")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppPendingIntent())
            .build()
    }

    fun updateLockNotification(remainingMillis: Long) {
        post(LOCK_SERVICE_ID, lockServiceNotification(remainingMillis))
    }

    fun showOverlayRequired() {
        post(
            SETUP_OVERLAY_ID,
            base(CHANNEL_LOCKS)
                .setContentTitle("Overlay permission needed")
                .setContentText("Allow \"Display over other apps\" so the lock can cover Instagram.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(
                    settingsPendingIntent(
                        action = Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        data = Uri.parse("package:${context.packageName}"),
                    ),
                )
                .build(),
        )
    }

    fun showUsageAccessMissing() {
        post(
            SETUP_USAGE_ID,
            base(CHANNEL_LOCKS)
                .setContentTitle("Usage access needed")
                .setContentText("ScrollBreaker can't measure Instagram without it.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(settingsPendingIntent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                .build(),
        )
    }

    private fun base(channel: String): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setShowWhen(false)

    @SuppressLint("MissingPermission") // Checked explicitly; the OS no-ops without the grant.
    private fun post(id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        manager.notify(id, notification)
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

    private fun settingsPendingIntent(action: String, data: Uri? = null): PendingIntent {
        val intent = Intent(action).apply { data?.let { this.data = it } }
        return PendingIntent.getActivity(
            context,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_MONITORING = "monitoring"
        const val CHANNEL_LOCKS = "locks"

        const val MONITORING_ID = 1001
        const val LOCK_SERVICE_ID = 1002
        const val SETUP_USAGE_ID = 1003
        const val SETUP_OVERLAY_ID = 1004
    }
}
