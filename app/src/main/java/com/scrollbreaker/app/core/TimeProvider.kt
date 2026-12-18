package com.scrollbreaker.app.core

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Wall clock plus the monotonic clock used for enforcement.
 *
 * [nowMillis] answers "what date is it?" for analytics. [elapsedRealtime] answers
 * "how long has this been running?" and cannot be moved by the user or the network.
 * [bootCount] changes on every reboot, so persisted monotonic deadlines can be
 * detected as stale.
 */
interface TimeProvider {
    fun nowMillis(): Long
    fun elapsedRealtime(): Long
    fun bootCount(): Int
    fun zone(): ZoneId

    fun today(): LocalDate =
        Instant.ofEpochMilli(nowMillis()).atZone(zone()).toLocalDate()
}

class SystemTimeProvider(context: Context) : TimeProvider {
    private val appContext = context.applicationContext

    override fun nowMillis(): Long = System.currentTimeMillis()

    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Int = try {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (_: SecurityException) {
        -1 // OEM locked down the global setting; elapsed-time fallbacks still apply.
    }

    override fun zone(): ZoneId = ZoneId.systemDefault()
}
