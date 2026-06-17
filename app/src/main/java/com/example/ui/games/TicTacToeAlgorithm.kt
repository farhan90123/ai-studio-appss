package com.example.ui.games

object TicTacToeAlgorithm {
    // Return index 0-8 for best move. -1 if no moves.
    fun getBestMove(board: List<String>): Int {
        var bestScore = Int.MIN_VALUE
        var move = -1
        for (i in 0 until 9) {
            if (board[i].isEmpty()) {
                val nextBoard = board.toMutableList()
                nextBoard[i] = "O"
                val score = minimax(nextBoard, 0, false)
                if (score > bestScore) {
                    bestScore = score
                    move = i
                }
            }
        }
        return move
    }

    private fun minimax(board: MutableList<String>, depth: Int, isMaximizing: Boolean): Int {
        val result = checkWinner(board)
        if (result == "O") return 10 - depth
        if (result == "X") return depth - 10
        if (!board.contains("")) return 0

        if (isMaximizing) {
            var bestScore = Int.MIN_VALUE
            for (i in 0 until 9) {
                if (board[i].isEmpty()) {
                    board[i] = "O"
                    val score = minimax(board, depth + 1, false)
                    board[i] = ""
                    bestScore = maxOf(score, bestScore)
                }
            }
            return bestScore
        } else {
            var bestScore = Int.MAX_VALUE
            for (i in 0 until 9) {
                if (board[i].isEmpty()) {
                    board[i] = "X"
                    val score = minimax(board, depth + 1, true)
                    board[i] = ""
                    bestScore = minOf(score, bestScore)
                }
            }
            return bestScore
        }
    }

    private val winPositions = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
        listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
        listOf(0, 4, 8), listOf(2, 4, 6)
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
