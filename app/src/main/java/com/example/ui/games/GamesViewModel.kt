package com.example.ui.games

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.GameStatsEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.MemoryEntity
import com.example.domain.AiProviderManager
import com.example.domain.GamesRepository
import com.example.domain.GroqRepository
import com.example.data.remote.Message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GamesViewModel(application: Application) : AndroidViewModel(application) {

    private val database = JarvisDatabase.getDatabase(application)
    private val gamesRepository = GamesRepository(database.gameStatsDao())
    private val matchHistoryDao = database.matchHistoryDao()
    private val memoryDao = database.memoryDao()
    private val groqRepo = GroqRepository(application)
    private val aiProviderManager = AiProviderManager(application)

    // Game stats subscription
    val statsFlow: StateFlow<GameStatsEntity> = gamesRepository.getStatsFlow("tictactoe")
        .filterNotNull()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = GameStatsEntity("tictactoe")
        )

    // Game user name subscription
    val userName: StateFlow<String> = memoryDao.getAllMemories()
        .map { list ->
            extractUserName(list)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "Sir"
        )

    // Live Game State
    private val _boardState = MutableStateFlow(List(9) { "" })
    val boardState: StateFlow<List<String>> = _boardState.asStateFlow()

    private val _gameState = MutableStateFlow("IDLE") // IDLE, PLAYING, AI_THINKING, VICTORY_USER, VICTORY_JARVIS, DRAW
    val gameState: StateFlow<String> = _gameState.asStateFlow()

    private val _feedbackMessage = MutableStateFlow("Tap 'Start Simulation' to challenge the Jarvis Core.")
    val feedbackMessage: StateFlow<String> = _feedbackMessage.asStateFlow()

    init {
        // Enforce initialization of stats if not existing
        viewModelScope.launch {
            val stats = database.gameStatsDao().getStatsSync("tictactoe")
            if (stats == null) {
                database.gameStatsDao().insertStats(GameStatsEntity("tictactoe"))
            }
        }
    }

    fun startGame() {
        _boardState.value = List(9) { "" }
        _gameState.value = "PLAYING"
        _feedbackMessage.value = "Holographic Tic Tac Toe matrix online. Make your first move, ${userName.value}."
    }

    fun clearBoard() {
        _boardState.value = List(9) { "" }
        _gameState.value = "PLAYING"
        _feedbackMessage.value = "Board cleared. Your move, ${userName.value}."
    }

    fun makeUserMove(index: Int) {
        if (_gameState.value != "PLAYING") return
        if (_boardState.value[index].isNotBlank()) return

        // Update board with User's play ("X")
        val currentBoard = _boardState.value.toMutableList()
        currentBoard[index] = "X"
        _boardState.value = currentBoard

        // Check local game endings
        if (checkGameStatus()) return

        // It is Jarvis's turn!
        _gameState.value = "AI_THINKING"
        _feedbackMessage.value = "Jarvis is analyzing strategic paths..."
        triggerAiMove()
    }

    private fun checkGameStatus(): Boolean {
        val winner = checkWinner(_boardState.value)
        if (winner != null) {
            if (winner == "X") {
                _gameState.value = "VICTORY_USER"
                _feedbackMessage.value = "Sensational, ${userName.value}. You have breach my tactical matrix. Game won!"
                viewModelScope.launch {
                    gamesRepository.recordGameResult("tictactoe", "user")
                    matchHistoryDao.insertMatch(com.example.data.local.MatchHistoryEntity(winner = "user"))
                }
            } else {
                _gameState.value = "VICTORY_JARVIS"
                _feedbackMessage.value = "Tactical match completed. I have secured victory on this round."
                viewModelScope.launch {
                    gamesRepository.recordGameResult("tictactoe", "jarvis")
                    matchHistoryDao.insertMatch(com.example.data.local.MatchHistoryEntity(winner = "jarvis"))
                }
            }
            return true
        }

        // Check Draw
        if (!_boardState.value.contains("")) {
            _gameState.value = "DRAW"
            _feedbackMessage.value = "Tactical standoff. Neither system has achieved victory."
            viewModelScope.launch {
                gamesRepository.recordGameResult("tictactoe", "draw")
                matchHistoryDao.insertMatch(com.example.data.local.MatchHistoryEntity(winner = "draw"))
            }
            return true
        }

        return false
    }

    private fun triggerAiMove() {
        viewModelScope.launch {
            try {
                // Get empty cell indexes
                val emptyCells = _boardState.value.mapIndexed { idx, cell -> if (cell.isEmpty()) idx else null }.filterNotNull()
                if (emptyCells.isEmpty()) {
                    checkGameStatus()
                    return@launch
                }

                // 1. Calculate best move using algorithmic solver
                val bestMoveIdx = TicTacToeAlgorithm.getBestMove(_boardState.value)
                
                // 2. Fetch match history
                val historyList = matchHistoryDao.getLastFiveMatches()
                val historyText = historyList.mapIndexed { idx, match -> 
                    "Match ${idx + 1}: ${match.winner.replaceFirstChar { it.uppercase() }} won at ${java.util.Date(match.timestamp)}" 
                }.joinToString("\n")

                // Compile board state
                val boardText = _boardState.value.mapIndexed { idx, cell ->
                    val cellDesc = when (cell) {
                        "X" -> "${userName.value} (X)"
                        "O" -> "Jarvis (O)"
                        else -> "Empty"
                    }
                    "Index $idx: $cellDesc"
                }.joinToString("\n")

                val systemPrompt = """
                    You are Jarvis, an advanced and intelligent AI assistant.
                    Your goal is to provide witty, competitive, and natural commentary for a Tic Tac Toe game.
                    The move has already been calculated for you.

                    Your Game Profile:
                    - Role: Player O (You)
                    - User: ${userName.value} (X)
                    - Personality: Smart, witty, confident, competitive. Comment naturally on their moves.
                    
                    GAME HISTORY (Last 5 matches):
                    $historyText

                    Current Board State:
                    $boardText

                    You have played 'O' at index $bestMoveIdx. Provide a short, witty commentary (1 sentence) about this move/state.
                    Respond ONLY in valid JSON format.

                    JSON Response Format:
                    {
                      "commentary": "[Your witty reply to ${userName.value}]"
                    }
                """.trimIndent()

                val provider = aiProviderManager.getSelectedProvider()
                val selectedModel = aiProviderManager.getSelectedModel(provider)

                val aiResponseRaw = groqRepo.sendChatV1(
                    model = selectedModel,
                    messages = listOf(Message("user", "Provide commentary for your move at index $bestMoveIdx.")),
                    systemPrompt = systemPrompt
                )

                val commentary = parseCommentaryFromAiResponse(aiResponseRaw)

                withContext(Dispatchers.Main) {
                    if (bestMoveIdx != -1 && _boardState.value[bestMoveIdx].isEmpty()) {
                        val updatedBoard = _boardState.value.toMutableList()
                        updatedBoard[bestMoveIdx] = "O"
                        _boardState.value = updatedBoard
                        _feedbackMessage.value = commentary
                    }
                    
                    // Re-eval game status
                    if (!checkGameStatus()) {
                        _gameState.value = "PLAYING"
                    }
                }
            } catch (e: Exception) {
                // Fallback
                val emptyCells = _boardState.value.mapIndexed { idx, cell -> if (cell.isEmpty()) idx else null }.filterNotNull()
                withContext(Dispatchers.Main) {
                    if (emptyCells.isNotEmpty()) {
                        val fallbackIdx = emptyCells.shuffled().first()
                        val updatedBoard = _boardState.value.toMutableList()
                        updatedBoard[fallbackIdx] = "O"
                        _boardState.value = updatedBoard
                        _feedbackMessage.value = "Strategic adjustment complete. My move: $fallbackIdx."
                    }
                    if (!checkGameStatus()) {
                        _gameState.value = "PLAYING"
                    }
                }
            }
        }
    }

    private fun parseAiResponse(response: String, emptyCells: List<Int>): Pair<Int, String> {
        try {
            val trimmedResponse = response.trim()
            
            // Regex to find "move"\s*:\s*([0-8])
            val moveRegex = Regex("\"move\"\\s*:\\s*(\\d)")
            val moveMatch = moveRegex.find(trimmedResponse)
            val parsedMove = moveMatch?.groupValues?.get(1)?.toIntOrNull()

            // Regex to find "commentary"\s*:\s*"(.*?)"
            val commentaryRegex = Regex("\"commentary\"\\s*:\\s*\"(.*?)\"")
            val commentaryMatch = commentaryRegex.find(trimmedResponse)
            val parsedCommentary = commentaryMatch?.groupValues?.get(1)?.replace("\\\"", "\"") ?: "Your move has been analyzed, ${userName.value}."

            if (parsedMove != null && parsedMove in emptyCells) {
                return Pair(parsedMove, parsedCommentary)
            }
        } catch (e: Exception) {
            android.util.Log.e("GamesViewModel", "Failed parsing Jarvis JSON response", e)
        }
        
        // Final fallback if parsing or coordinate selection fails
        if (emptyCells.isNotEmpty()) {
            val fallbackIndex = emptyCells.shuffled().first()
            return Pair(fallbackIndex, "Re-mapping coordinates dynamically. Jarvis playing cell $fallbackIndex.")
        }
        return Pair(-1, "No coordinates available.")
    }

    fun resetStatistics() {
        viewModelScope.launch {
            gamesRepository.resetStats("tictactoe")
        }
    }

    private fun parseCommentaryFromAiResponse(response: String): String {
        try {
            val trimmedResponse = response.trim()
            
            // Regex to find "commentary"\s*:\s*"(.*?)"
            val commentaryRegex = Regex("\"commentary\"\\s*:\\s*\"(.*?)\"")
            val commentaryMatch = commentaryRegex.find(trimmedResponse)
            return commentaryMatch?.groupValues?.get(1)?.replace("\\\"", "\"") ?: "An interesting move, ${userName.value}."
        } catch (e: Exception) {
            android.util.Log.e("GamesViewModel", "Failed parsing Jarvis commentary", e)
        }
        
        return "Let's see where this goes, ${userName.value}."
    }

    private fun extractUserName(memories: List<MemoryEntity>): String {
        for (m in memories) {
            val lower = m.content.lowercase()
            if (lower.contains("name is")) {
                val parts = m.content.split(Regex("(?i)name is\\s+"))
                if (parts.size > 1) {
                    return parts[1].replace(".", "").trim()
                }
            }
            if (lower.contains("user's name is")) {
                val parts = m.content.split(Regex("(?i)user's name is\\s+"))
                if (parts.size > 1) {
                    return parts[1].replace(".", "").trim()
                }
            }
        }
        return "Sir" // default
    }

    private val winPositions = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), // rows
        listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8), // cols
        listOf(0, 4, 8), listOf(2, 4, 6)                  // diagonals
    )

    private fun checkWinner(board: List<String>): String? {
        for (pos in winPositions) {
            if (board[pos[0]].isNotBlank() && board[pos[0]] == board[pos[1]] && board[pos[0]] == board[pos[2]]) {
                return board[pos[0]]
            }
        }
        return null
    }
}
