package com.scrollbreaker.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Ledger of cooldowns. At most one row has a null [completedAt].
 *
 * Enforcement uses the elapsed-realtime columns, not the wall-clock ones:
 * [endsAtElapsed] is the monotonic deadline on [bootCount], and
 * [lastObservedElapsed] lets a reboot re-base the remaining time without trusting
 * the system clock. The wall timestamps are kept only for the human-readable ledger.
 */
@Entity(tableName = "lock_sessions")
data class LockSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endsAt: Long,
    val startedAtElapsed: Long = 0,
    val endsAtElapsed: Long = 0,
    val lastObservedElapsed: Long = 0,
    val bootCount: Int = -1,
    val completedAt: Long? = null,
)
