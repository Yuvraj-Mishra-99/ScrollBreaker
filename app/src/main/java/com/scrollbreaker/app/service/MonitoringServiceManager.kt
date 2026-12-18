package com.scrollbreaker.app.service

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat

/** Small wrapper so UI and boot code start/stop the monitor the same way. */
class MonitoringServiceManager(private val context: Context) {

    fun start() {
        try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, UsageMonitorService::class.java),
            )
        } catch (error: Exception) {
            Log.w(TAG, "Unable to start the usage monitor", error)
        }
    }

    fun stop() {
        context.stopService(Intent(context, UsageMonitorService::class.java))
    }

    private companion object {
        const val TAG = "MonitoringService"
    }
}
