package com.scrollbreaker.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Daily aggregate. Writes are atomic SQL increments. */
@Entity(tableName = "usage_days")
data class UsageDayEntity(
    @PrimaryKey val date: String, // ISO local date: yyyy-MM-dd
    val instagramSeconds: Long = 0,
    val pickups: Int = 0,
)
