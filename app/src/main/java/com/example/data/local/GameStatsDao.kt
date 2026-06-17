package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface GameStatsDao {
    @Query("SELECT * FROM game_stats WHERE gameId = :gameId")
    fun getStatsFlow(gameId: String): Flow<GameStatsEntity?>

    @Query("SELECT * FROM game_stats WHERE gameId = :gameId")
    suspend fun getStatsSync(gameId: String): GameStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStats(stats: GameStatsEntity)

    @Update
    suspend fun updateStats(stats: GameStatsEntity)

    @Query("DELETE FROM game_stats")
    suspend fun resetAllStats()
}
