package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "match_history")
data class MatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val winner: String, // "user", "jarvis", "draw"
    val timestamp: Long = System.currentTimeMillis()
)
