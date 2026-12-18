package com.scrollbreaker.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One answered "Why did I open Instagram?" prompt. */
@Entity(
    tableName = "intent_events",
    indices = [Index("occurredAt")],
)
data class IntentEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reason: String,
    val occurredAt: Long,
)
