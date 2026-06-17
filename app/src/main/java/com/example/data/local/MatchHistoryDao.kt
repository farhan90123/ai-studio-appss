package com.example.data.local

import androidx.room.*

@Dao
interface MatchHistoryDao {
    @Insert
    suspend fun insertMatch(match: MatchHistoryEntity)

    @Query("SELECT * FROM match_history ORDER BY timestamp DESC LIMIT 5")
    suspend fun getLastFiveMatches(): List<MatchHistoryEntity>
}
