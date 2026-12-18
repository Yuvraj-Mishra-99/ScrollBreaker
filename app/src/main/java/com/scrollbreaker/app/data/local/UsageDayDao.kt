package com.scrollbreaker.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageDayDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(day: UsageDayEntity): Long

    @Query("UPDATE usage_days SET instagramSeconds = instagramSeconds + :seconds, pickups = pickups + :pickups WHERE date = :date")
    suspend fun addUsage(date: String, seconds: Long, pickups: Int)

    @Query("SELECT * FROM usage_days WHERE date = :date LIMIT 1")
    fun observe(date: String): Flow<UsageDayEntity?>

    @Query("SELECT * FROM usage_days WHERE date = :date LIMIT 1")
    suspend fun get(date: String): UsageDayEntity?
}
