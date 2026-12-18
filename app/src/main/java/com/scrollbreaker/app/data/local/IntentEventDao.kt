package com.scrollbreaker.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Projection for the grouped intent query. */
data class IntentCountRow(
    val reason: String,
    val count: Int,
)

@Dao
interface IntentEventDao {
    @Insert
    suspend fun insert(event: IntentEventEntity): Long

    @Query("SELECT reason, COUNT(*) AS count FROM intent_events WHERE occurredAt >= :startMillis AND occurredAt < :endMillis GROUP BY reason")
    fun observeCounts(startMillis: Long, endMillis: Long): Flow<List<IntentCountRow>>
}
