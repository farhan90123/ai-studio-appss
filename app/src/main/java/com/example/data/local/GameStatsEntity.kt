package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "game_stats")
data class GameStatsEntity(
    @PrimaryKey val gameId: String, // e.g., "tictactoe"
    val userWins: Int = 0,
    val jarvisWins: Int = 0,
    val draws: Int = 0,
    val currentWinStreak: Int = 0,
    val highestWinStreak: Int = 0,
    val currentLossStreak: Int = 0,
    val lastPlayed: Long = System.currentTimeMillis()
)
