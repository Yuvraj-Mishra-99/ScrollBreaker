package com.scrollbreaker.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LockSessionDao {
    @Insert
    suspend fun insert(session: LockSessionEntity): Long

    @Query("SELECT * FROM lock_sessions WHERE completedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<LockSessionEntity?>

    @Query("SELECT * FROM lock_sessions WHERE completedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun active(): LockSessionEntity?

    @Query("SELECT * FROM lock_sessions WHERE id = :id")
    suspend fun getById(id: Long): LockSessionEntity?

    @Query("UPDATE lock_sessions SET completedAt = :at WHERE id = :id AND completedAt IS NULL")
    suspend fun complete(id: Long, at: Long): Int

    @Query("UPDATE lock_sessions SET startedAtElapsed = :startedAtElapsed, endsAtElapsed = :endsAtElapsed, lastObservedElapsed = :lastObservedElapsed, bootCount = :bootCount WHERE id = :id AND completedAt IS NULL")
    suspend fun rebase(
        id: Long,
        startedAtElapsed: Long,
        endsAtElapsed: Long,
        lastObservedElapsed: Long,
        bootCount: Int,
    ): Int

    @Query("UPDATE lock_sessions SET lastObservedElapsed = :lastObservedElapsed WHERE id = :id AND completedAt IS NULL")
    suspend fun touch(id: Long, lastObservedElapsed: Long): Int
}
