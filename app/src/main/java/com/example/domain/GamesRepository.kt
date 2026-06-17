package com.example.domain

import com.example.data.local.GameStatsDao
import com.example.data.local.GameStatsEntity
import kotlinx.coroutines.flow.Flow

class GamesRepository(private val gameStatsDao: GameStatsDao) {

    fun getStatsFlow(gameId: String): Flow<GameStatsEntity?> {
        return gameStatsDao.getStatsFlow(gameId)
    }

    suspend fun getStatsSync(gameId: String): GameStatsEntity {
        return gameStatsDao.getStatsSync(gameId) ?: GameStatsEntity(gameId)
    }

    suspend fun recordGameResult(gameId: String, winner: String) {
        val currentStats = getStatsSync(gameId)
        val updatedStats = when (winner.lowercase()) {
            "user" -> {
                val newWinStreak = currentStats.currentWinStreak + 1
                val newHighest = maxOf(currentStats.highestWinStreak, newWinStreak)
                currentStats.copy(
                    userWins = currentStats.userWins + 1,
                    currentWinStreak = newWinStreak,
                    highestWinStreak = newHighest,
                    currentLossStreak = 0,
                    lastPlayed = System.currentTimeMillis()
                )
            }
            "jarvis" -> {
                currentStats.copy(
                    jarvisWins = currentStats.jarvisWins + 1,
                    currentWinStreak = 0,
                    currentLossStreak = currentStats.currentLossStreak + 1,
                    lastPlayed = System.currentTimeMillis()
                )
            }
            else -> { // draw
                currentStats.copy(
                    draws = currentStats.draws + 1,
                    currentWinStreak = 0,
                    currentLossStreak = 0,
                    lastPlayed = System.currentTimeMillis()
                )
            }
        }
        gameStatsDao.insertStats(updatedStats)
    }

    suspend fun resetStats(gameId: String) {
        gameStatsDao.insertStats(GameStatsEntity(gameId))
    }
}
