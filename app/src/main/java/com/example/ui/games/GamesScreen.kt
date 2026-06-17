package com.example.ui.games

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun GamesScreen(
    onBack: () -> Unit,
    viewModel: GamesViewModel
) {
    // Current active sub-screen inside Games subsystem: "MENU" or "TICTACTOE"
    var activeSubScreen by remember { mutableStateOf("MENU") }

    val stats by viewModel.statsFlow.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val boardState by viewModel.boardState.collectAsState()
    val gameState by viewModel.gameState.collectAsState()
    val feedbackMessage by viewModel.feedbackMessage.collectAsState()

    // Base background brush
    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF060913), Color(0xFF020306))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        AnimatedContent(
            targetState = activeSubScreen,
            transitionSpec = {
                slideInHorizontally { width -> if (activeSubScreen == "MENU") -width else width } + fadeIn() with
                slideOutHorizontally { width -> if (activeSubScreen == "MENU") width else -width } + fadeOut()
            },
            label = "games_sub_nav"
        ) { subScreen ->
            when (subScreen) {
                "MENU" -> GamesMenuContent(
                    onBack = onBack,
                    onSelectGame = { gameId ->
                        if (gameId == "tictactoe") {
                            activeSubScreen = "TICTACTOE"
                            viewModel.startGame()
                        }
                    },
                    stats = stats
                )
                "TICTACTOE" -> TicTacToeGameContent(
                    onBackToMenu = { activeSubScreen = "MENU" },
                    boardState = boardState,
                    gameState = gameState,
                    feedbackMessage = feedbackMessage,
                    userName = userName,
                    stats = stats,
                    onCellClicked = { index -> viewModel.makeUserMove(index) },
                    onStartGame = { viewModel.startGame() },
                    onClearBoard = { viewModel.clearBoard() },
                    onResetStats = { viewModel.resetStatistics() }
                )
            }
        }
    }
}

@Composable
fun GamesMenuContent(
    onBack: () -> Unit,
    onSelectGame: (String) -> Unit,
    stats: com.example.data.local.GameStatsEntity
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        
        // Header Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .background(Slate900.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .border(1.dp, Slate800, RoundedCornerShape(12.dp))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Cyan400
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = "SIMULATION PORTAL",
                    fontSize = 11.sp,
                    color = Slate500,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "Tactical Game Decks",
                    fontSize = 20.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Text(
                    text = "AVAILABLE CHANNELS",
                    fontSize = 10.sp,
                    color = Cyan400,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            // Playable Tic Tac Toe
            item {
                GameDeckCard(
                    title = "TIC TAC TOE",
                    subtitle = "Matrix Grid Match",
                    description = "Take turns placing signs in a 3x3 holographic matrix. Defeat the integrated Jarvis core engine.",
                    status = "ONLINE",
                    accentColor = Cyan400,
                    statsSummary = "Wins: ${stats.userWins} • Losses: ${stats.jarvisWins} • Streak: ${stats.currentWinStreak}",
                    onClick = { onSelectGame("tictactoe") }
                )
            }

            item {
                Text(
                    text = "UPCOMING GRID EXPANSIONS",
                    fontSize = 10.sp,
                    color = Slate500,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }

            // Inactive expandable deck placeholders
            item {
                GameDeckCard(
                    title = "ROCK PAPER SCISSORS",
                    subtitle = "Dynamic Action Match",
                    description = "A rapid showdown. Will you choose rock, paper, or scissors to bypass Jarvis's predictive engine?",
                    status = "DECK OFFLINE",
                    accentColor = Color(0xFFFBBF24),
                    statsSummary = "Coming Soon",
                    onClick = {}
                )
            }

            item {
                GameDeckCard(
                    title = "HANGMAN CORE",
                    subtitle = "Acoustic Word Matrix",
                    description = "Guess the secret vocal core word before you exhaust all dynamic neural links.",
                    status = "DECK OFFLINE",
                    accentColor = Color(0xFFEC4899),
                    statsSummary = "Coming Soon",
                    onClick = {}
                )
            }
        }
    }
}

@Composable
fun GameDeckCard(
    title: String,
    subtitle: String,
    description: String,
    status: String,
    accentColor: Color,
    statsSummary: String,
    onClick: () -> Unit
) {
    val isOnline = status == "ONLINE"
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Slate900.copy(alpha = if (isOnline) 0.5f else 0.2f))
            .border(
                1.dp,
                if (isOnline) Slate800 else Slate800.copy(alpha = 0.4f),
                RoundedCornerShape(16.dp)
            )
            .clickable(enabled = isOnline) { onClick() }
            .padding(18.dp)
    ) {
        Column {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        color = if (isOnline) Color.White else Color.White.copy(alpha = 0.5f),
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = accentColor.copy(alpha = if (isOnline) 0.8f else 0.4f),
                        fontWeight = FontWeight.Medium
                    )
                }
                
                // Status Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isOnline) accentColor.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = status,
                        fontSize = 8.sp,
                        color = if (isOnline) accentColor else Slate500,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = description,
                fontSize = 12.sp,
                color = if (isOnline) Slate300 else Slate500,
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statsSummary,
                    fontSize = 11.sp,
                    color = if (isOnline) Slate400 else Slate500,
                    fontFamily = FontFamily.Monospace
                )
                if (isOnline) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Launch",
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TicTacToeGameContent(
    onBackToMenu: () -> Unit,
    boardState: List<String>,
    gameState: String,
    feedbackMessage: String,
    userName: String,
    stats: com.example.data.local.GameStatsEntity,
    onCellClicked: (Int) -> Unit,
    onStartGame: () -> Unit,
    onClearBoard: () -> Unit,
    onResetStats: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Navigation Back & Settings Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBackToMenu,
                    modifier = Modifier
                        .size(44.dp)
                        .background(Slate900.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .border(1.dp, Slate805, RoundedCornerShape(12.dp))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Cyan400
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = "SIMULATION ROOM",
                        fontSize = 11.sp,
                        color = Slate500,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Tic Tac Toe Core",
                        fontSize = 18.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            // Reset statistics button
            IconButton(
                onClick = onResetStats,
                modifier = Modifier
                    .size(40.dp)
                    .background(Slate900.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .border(1.dp, Slate800, RoundedCornerShape(10.dp))
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Reset Stats",
                    tint = Slate500,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Compact Stats
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatDisplay("WINS", stats.userWins.toString())
            StatDisplay("LOSSES", stats.jarvisWins.toString())
            StatDisplay("DRAWS", stats.draws.toString())
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Jarvis vocal feedback commentary panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp, max = 80.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Slate900.copy(alpha = 0.5f))
                .border(1.dp, Slate800, RoundedCornerShape(14.dp))
                .padding(12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(if (gameState == "AI_THINKING") Color(0xFFFBBF24) else Cyan400, CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = feedbackMessage,
                    color = Slate300,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Graphical Tic Tac Toe Matrix Board Screen (Centered)
        Box(
            modifier = Modifier
                .aspectRatio(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Slate900.copy(alpha = 0.2f))
                .border(1.dp, Slate800, RoundedCornerShape(20.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            // Draw grid background structure lines first
            Canvas(modifier = Modifier.fillMaxSize()) {
                val gridStroke = 2.dp.toPx()
                val gridColor = Color(0xFF1E293B) // Slate 800 equivalent

                // Draw vertical grid lines
                drawLine(
                    color = gridColor,
                    start = androidx.compose.ui.geometry.Offset(size.width / 3, 0f),
                    end = androidx.compose.ui.geometry.Offset(size.width / 3, size.height),
                    strokeWidth = gridStroke
                )
                drawLine(
                    color = gridColor,
                    start = androidx.compose.ui.geometry.Offset(size.width * 2 / 3, 0f),
                    end = androidx.compose.ui.geometry.Offset(size.width * 2 / 3, size.height),
                    strokeWidth = gridStroke
                )

                // Draw horizontal grid lines
                drawLine(
                    color = gridColor,
                    start = androidx.compose.ui.geometry.Offset(0f, size.height / 3),
                    end = androidx.compose.ui.geometry.Offset(size.width, size.height / 3),
                    strokeWidth = gridStroke
                )
                drawLine(
                    color = gridColor,
                    start = androidx.compose.ui.geometry.Offset(0f, size.height * 2 / 3),
                    end = androidx.compose.ui.geometry.Offset(size.width, size.height * 2 / 3),
                    strokeWidth = gridStroke
                )
            }

            // Grid Layout containing cells (3x3)
            Column(modifier = Modifier.fillMaxSize()) {
                for (row in 0..2) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        for (col in 0..2) {
                            val index = row * 3 + col
                            val cellValue = boardState.getOrNull(index) ?: ""

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("cell_$index")
                                    .clickable(
                                        enabled = cellValue.isEmpty() && gameState == "PLAYING"
                                    ) {
                                        onCellClicked(index)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                when (cellValue) {
                                    "X" -> DrawUserSymbol() // X
                                    "O" -> DrawAiSymbol()   // O
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Reset/New Game controls bar
        Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GameActionButton(
                    text = "NEW MATCH",
                    onClick = onStartGame,
                    modifier = Modifier.weight(1f)
                )
                GameActionButton(
                    text = "CLEAR BOARD",
                    onClick = onClearBoard,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GameActionButton(
                    text = "RESET STATS",
                    onClick = onResetStats,
                    modifier = Modifier.weight(1f).border(1.dp, Color(0xFFEF4444), RoundedCornerShape(12.dp)),
                    contentColor = Color(0xFFEF4444)
                )
                GameActionButton(
                    text = "BACK",
                    onClick = onBackToMenu,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun DrawUserSymbol() {
    val transition = rememberInfiniteTransition(label = "user_sym_neon")
    val alpha by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "alpha"
    )

    Canvas(
        modifier = Modifier
            .size(54.dp)
            .padding(8.dp)
    ) {
        val strokeWidth = 5.dp.toPx()
        val c = Color(0xFF22D3EE).copy(alpha = alpha) // Glowing cyan

        // First diagonal lines
        drawLine(
            color = c,
            start = androidx.compose.ui.geometry.Offset(0f, 0f),
            end = androidx.compose.ui.geometry.Offset(size.width, size.height),
            strokeWidth = strokeWidth,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = c,
            start = androidx.compose.ui.geometry.Offset(size.width, 0f),
            end = androidx.compose.ui.geometry.Offset(0f, size.height),
            strokeWidth = strokeWidth,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}

@Composable
fun DrawAiSymbol() {
    val transition = rememberInfiniteTransition(label = "ai_sym_pulse")
    val scalePulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "scale"
    )

    Canvas(
        modifier = Modifier
            .size(54.dp)
            .padding(8.dp)
    ) {
        val s = drawContext.size
        val strokeWidth = 5.dp.toPx()
        val c = Color(0xFFFBBF24) // Gold amber

        drawCircle(
            color = c,
            radius = (size.minDimension / 2) * scalePulse,
            style = Stroke(width = strokeWidth)
        )
    }
}

@Composable
fun StatDisplayColumn(
    label: String,
    value: String,
    weight: Float
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(6.dp)
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            color = Slate500,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            fontSize = 18.sp,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(Slate800.copy(alpha = 0.6f))
            .offset(y = 12.dp)
    )
}

// ... (rest of the file)
val Slate805 = Color(0xFF1E293B).copy(alpha = 0.7f)

@Composable
fun StatDisplay(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = Slate500, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(text = value, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
fun GameActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = Color.White
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Slate900.copy(alpha = 0.5f),
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Slate805)
    ) {
        Text(text = text, fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
    }
}
