package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PaintingStyle.Companion.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MyApplicationTheme
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.ui.SettingsScreen
import com.google.accompanist.permissions.isGranted

import com.example.ui.theme.*

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    com.example.action.ActionExecutor.activeActivity = this
    
    val viewModel = androidx.lifecycle.ViewModelProvider(this)[com.example.ui.JarvisViewModel::class.java]
    val isAssistantLaunch = intent?.getBooleanExtra("assistant_launch", false) == true || 
                            intent?.action == "android.intent.action.ASSIST"
    if (isAssistantLaunch) {
        viewModel.triggerAutoListen()
    }

    setContent {
      MyApplicationTheme(darkTheme = true) {
        val viewModelCompose: com.example.ui.JarvisViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
        JarvisApp(viewModelCompose)
      }
    }
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val viewModel = androidx.lifecycle.ViewModelProvider(this)[com.example.ui.JarvisViewModel::class.java]
    val isAssistantLaunch = intent.getBooleanExtra("assistant_launch", false) || 
                            intent.action == "android.intent.action.ASSIST"
    if (isAssistantLaunch) {
        viewModel.triggerAutoListen()
    }
  }

  override fun onResume() {
    super.onResume()
    val viewModel = androidx.lifecycle.ViewModelProvider(this)[com.example.ui.JarvisViewModel::class.java]
    viewModel.checkDefaultAssistant()
  }

  override fun onDestroy() {
    super.onDestroy()
    if (com.example.action.ActionExecutor.activeActivity == this) {
      com.example.action.ActionExecutor.activeActivity = null
    }
  }
}

@OptIn(com.google.accompanist.permissions.ExperimentalPermissionsApi::class)
@Composable
fun JarvisApp(viewModel: com.example.ui.JarvisViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val permissionState = com.google.accompanist.permissions.rememberPermissionState(
        android.Manifest.permission.RECORD_AUDIO
    )
    
    val isListening by viewModel.isListening.collectAsState()
    val systemStatus by viewModel.systemStatus.collectAsState()
    val memories by viewModel.memories.collectAsState()
    val speechText by viewModel.speechText.collectAsState()
    val recentMemoryText = memories.firstOrNull()?.content ?: "No critical memory contexts identified."
    
    // Assistant state integration parameters
    val isDefaultAssistant by viewModel.isDefaultAssistantState.collectAsState()
    val isStandbyServiceRunning by viewModel.isStandbyServiceRunning.collectAsState()
    val autoListenTrigger by viewModel.autoListenTrigger.collectAsState()

    val activeProvider by viewModel.selectedProviderState.collectAsState()
    val groqKeys by viewModel.groqKeysState.collectAsState()
    val geminiKeys by viewModel.geminiKeysState.collectAsState()
    val openRouterKeys by viewModel.openRouterKeysState.collectAsState()

    val lastSearchEngineUsed by viewModel.lastSearchEngineUsed.collectAsState()
    val lastTavilyFallbackOccurred by viewModel.lastTavilyFallbackOccurred.collectAsState()
    val searchProvider by viewModel.selectedSearchProviderState.collectAsState()
    val tavilyKeys by viewModel.tavilyKeysState.collectAsState()

    val lastSearchProviderSelected by viewModel.lastSearchProviderSelected.collectAsState()
    val lastTavilyRequestStatus by viewModel.lastTavilyRequestStatus.collectAsState()
    val lastTavilyHttpCode by viewModel.lastTavilyHttpCode.collectAsState()
    val lastAnswerSource by viewModel.lastAnswerSource.collectAsState()
    val lastFallbackTriggered by viewModel.lastFallbackTriggered.collectAsState()

    val noKeysConfigured = remember(activeProvider, groqKeys, geminiKeys, openRouterKeys) {
        val keys = when (activeProvider) {
            com.example.domain.AiProvider.GROQ -> groqKeys
            com.example.domain.AiProvider.GEMINI -> geminiKeys
            com.example.domain.AiProvider.OPENROUTER -> openRouterKeys
        }
        keys.none { it.isEnabled }
    }
    
    var showSetupWizard by remember { mutableStateOf(false) }
    var showKeyboardDialog by remember { mutableStateOf(false) }
    
    val voiceManager = remember {
        com.example.voice.VoiceManager(
            context = context,
            onResult = { result ->
                viewModel.processUserInput(result)
            },
            onListeningStateChanged = { listening ->
                viewModel.setListening(listening)
            }
        )
    }
    
    DisposableEffect(Unit) {
        viewModel.onSpeakRequested = { text ->
            voiceManager.speak(text)
        }
        onDispose {
            voiceManager.destroy()
        }
    }

    LaunchedEffect(Unit) {
        if (!permissionState.status.isGranted) {
            permissionState.launchPermissionRequest()
        }
        viewModel.startNewSession()
    }

    LaunchedEffect(autoListenTrigger) {
        if (autoListenTrigger) {
            if (permissionState.status.isGranted) {
                if (!isListening) {
                    voiceManager.startListening()
                }
            } else {
                permissionState.launchPermissionRequest()
            }
            viewModel.consumeAutoListen()
        }
    }
    
    val navController = rememberNavController()
    val gamesViewModel: com.example.ui.games.GamesViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    
    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            JarvisImmersiveUi(
                isListening = isListening,
                systemStatus = systemStatus,
                recentMemory = recentMemoryText,
                memoryCount = memories.size,
                speechText = speechText,
                isDefaultAssistant = isDefaultAssistant,
                noKeysConfigured = noKeysConfigured,
                lastSearchEngineUsed = lastSearchEngineUsed,
                lastTavilyFallbackOccurred = lastTavilyFallbackOccurred,
                searchProvider = searchProvider,
                tavilyKeys = tavilyKeys,
                lastSearchProviderSelected = lastSearchProviderSelected,
                lastTavilyRequestStatus = lastTavilyRequestStatus,
                lastTavilyHttpCode = lastTavilyHttpCode,
                lastAnswerSource = lastAnswerSource,
                lastFallbackTriggered = lastFallbackTriggered,
                onConfigureAssistant = { showSetupWizard = true },
                onMicClicked = {
                    if (permissionState.status.isGranted) {
                        if (isListening) {
                            voiceManager.stopListening()
                        } else {
                            voiceManager.startListening()
                        }
                    } else {
                        permissionState.launchPermissionRequest()
                    }
                },
                onMenuClicked = {
                    navController.navigate("settings")
                },
                onKeyboardClicked = {
                    showKeyboardDialog = true
                },
                onGamesClicked = {
                    navController.navigate("games")
                }
            )
        }
        composable("settings") {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                viewModel = viewModel
            )
        }
        composable("games") {
            com.example.ui.games.GamesScreen(
                onBack = { navController.popBackStack() },
                viewModel = gamesViewModel
            )
        }
    }

    if (showKeyboardDialog) {
        KeyboardInputDialog(
            onDismiss = { showKeyboardDialog = false },
            onSubmit = { enteredText ->
                viewModel.processUserInput(enteredText)
            }
        )
    }

    if (showSetupWizard) {
        AssistantSetupWizardDialog(
            onDismiss = { showSetupWizard = false },
            isDefaultAssistant = isDefaultAssistant,
            isAudioPermissionGranted = permissionState.status.isGranted,
            onLaunchSettings = {
                try {
                    val intent = Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (e: Exception) {
                    try {
                        val intent = Intent("android.settings.VOICE_INPUT_SETTINGS").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    } catch (ex: Exception) {
                        // fallback Settings page
                    }
                }
            },
            isStandbyServiceRunning = isStandbyServiceRunning,
            onToggleStandbyService = { enabled ->
                viewModel.setStandbyServiceEnabled(enabled)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyboardInputDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { 
            Text(
                "DIRECT OVERRIDE TRANSMITTER", 
                color = Cyan400, 
                fontSize = 14.sp, 
                fontWeight = FontWeight.Bold, 
                letterSpacing = 1.sp,
                fontFamily = FontFamily.Monospace
            ) 
        },
        text = {
            Column {
                Text(
                    "Transmit commands or questions directly into the Jarvis core context.", 
                    color = Slate400, 
                    fontSize = 12.sp, 
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("What is your inquiry, Sir?", color = Slate500, fontSize = 14.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Cyan400,
                        unfocusedBorderColor = Slate800,
                        cursorColor = Cyan400
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (text.isNotBlank()) {
                        onSubmit(text)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Cyan400, contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("TRANSMIT", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = Slate400)
            }
        },
        containerColor = DarkBg,
        tonalElevation = 6.dp,
        modifier = Modifier.border(1.dp, Slate800, RoundedCornerShape(28.dp))
    )
}

data class AppThemePreset(
    val id: String,
    val name: String,
    val description: String,
    val backgroundBrush: Brush,
    val cardBg: Color,
    val cardBorder: Color,
    val accentColor: Color,
    val labelColor: Color,
    val statusText: String,
    val headingFont: FontFamily,
    val bodyFont: FontFamily,
    val cardShape: androidx.compose.ui.graphics.Shape,
    val glowColor: Color,
    val memoryCardBg: Color,
    val memoryCardBorder: Color,
    val statusIndicatorGlow: Color
)

val classicPreset = AppThemePreset(
    id = "CLASSIC",
    name = "Classic HUD",
    description = "Sleek tactical Iron Man hologram HUD",
    backgroundBrush = Brush.verticalGradient(listOf(Color(0xFF04060A), Color(0xFF010102))),
    cardBg = Color(0xFF0F172A).copy(alpha = 0.45f),
    cardBorder = Color(0xFF1E293B),
    accentColor = Color(0xFF22D3EE),
    labelColor = Color(0xFF64748B),
    statusText = "SYSTEM ONLINE • COGNITIVE TELEMETRY ACTIVE",
    headingFont = FontFamily.Monospace,
    bodyFont = FontFamily.SansSerif,
    cardShape = RoundedCornerShape(24.dp),
    glowColor = Color(0x2222D3EE),
    memoryCardBg = Color(0xFF082F49).copy(alpha = 0.2f),
    memoryCardBorder = Color(0xFF22D3EE).copy(alpha = 0.2f),
    statusIndicatorGlow = Color(0xFF22D3EE)
)

val minimalPreset = AppThemePreset(
    id = "MINIMAL",
    name = "Minimal Space",
    description = "Obsidian black minimal design with soft shadows",
    backgroundBrush = Brush.verticalGradient(listOf(Color(0xFF020202), Color(0xFF000000))),
    cardBg = Color(0xFF0C0C0C),
    cardBorder = Color(0xFF161616),
    accentColor = Color(0xFF6366F1),
    labelColor = Color(0xFF7F7F7F),
    statusText = "STANDBY MODE • SILENT OBSERVATION ENGINE",
    headingFont = FontFamily.Default,
    bodyFont = FontFamily.Default,
    cardShape = RoundedCornerShape(16.dp),
    glowColor = Color(0x196366F1),
    memoryCardBg = Color(0xFF0A0A0A),
    memoryCardBorder = Color(0xFF141414),
    statusIndicatorGlow = Color(0xFF6366F1)
)

val neonPreset = AppThemePreset(
    id = "NEON",
    name = "Cyber Neon",
    description = "High-contrast neon pink and hot cyan cyber deck",
    backgroundBrush = Brush.verticalGradient(listOf(Color(0xFF060309), Color(0xFF010103))),
    cardBg = Color(0xFF0E0B16),
    cardBorder = Color(0xFFEC4899).copy(alpha = 0.45f),
    accentColor = Color(0xFFF43F5E),
    labelColor = Color(0xFF94A3B8),
    statusText = "ARMORY BINDER [ONLINE] • SECURE DECK ACTIVE",
    headingFont = FontFamily.Monospace,
    bodyFont = FontFamily.Monospace,
    cardShape = RoundedCornerShape(8.dp),
    glowColor = Color(0x2CFA2D8E),
    memoryCardBg = Color(0xFF0D0A14),
    memoryCardBorder = Color(0xFF22D3EE).copy(alpha = 0.4f),
    statusIndicatorGlow = Color(0xFFEC4899)
)

val auroraPreset = AppThemePreset(
    id = "AURORA",
    name = "Celestial Aurora",
    description = "Luminous, glassmorphic nebula colors",
    backgroundBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF0C0825), Color(0xFF040A1A), Color(0xFF080C20))
    ),
    cardBg = Color(0xFFFFFFFF).copy(alpha = 0.05f),
    cardBorder = Color(0xFFFFFFFF).copy(alpha = 0.15f),
    accentColor = Color(0xFF10B981),
    labelColor = Color(0xFFCBD5E1),
    statusText = "CELESTIAL NEXUS STABLE • COGNITIVE DYNAMICS ON",
    headingFont = FontFamily.SansSerif,
    bodyFont = FontFamily.SansSerif,
    cardShape = RoundedCornerShape(28.dp),
    glowColor = Color(0x2510B981),
    memoryCardBg = Color(0xFFFFFFFF).copy(alpha = 0.03f),
    memoryCardBorder = Color(0xFFFFFFFF).copy(alpha = 0.08f),
    statusIndicatorGlow = Color(0xFF10B981)
)

val jarvisPreset = AppThemePreset(
    id = "JARVIS",
    name = "Mark VI Amber",
    description = "Authentic Stark Industries tactical gold-amber HUD",
    backgroundBrush = Brush.verticalGradient(listOf(Color(0xFF0B0702), Color(0xFF030100))),
    cardBg = Color(0xFF1F140A).copy(alpha = 0.45f),
    cardBorder = Color(0xFF452E10),
    accentColor = Color(0xFFFBBF24),
    labelColor = Color(0xFFD97706),
    statusText = "JARVIS ONLINE • ARMORED SUBSYSTEMS FULLY ARMED",
    headingFont = FontFamily.Monospace,
    bodyFont = FontFamily.SansSerif,
    cardShape = RoundedCornerShape(20.dp),
    glowColor = Color(0x33FBBF24),
    memoryCardBg = Color(0xFF160F05).copy(alpha = 0.25f),
    memoryCardBorder = Color(0xFFFBBF24).copy(alpha = 0.25f),
    statusIndicatorGlow = Color(0xFFFBBF24)
)

@Composable
fun ThemeProtocolSelector(
    currentStyle: String,
    accentColor: Color,
    labelColor: Color,
    onStyleSelected: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
        ) {
            Text(
                text = "COGNITIVE THEME PROTOCOL",
                fontSize = 9.sp,
                color = Slate500,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "ACTIVE: $currentStyle",
                fontSize = 9.sp,
                color = accentColor,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Slate900.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                .border(1.dp, Slate800, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val themes = listOf("CLASSIC", "MINIMAL", "NEON", "AURORA", "JARVIS")
            themes.forEach { theme ->
                val isSelected = theme == currentStyle
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) accentColor.copy(alpha = 0.15f) else Color.Transparent)
                        .border(
                            1.dp,
                            if (isSelected) accentColor.copy(alpha = 0.4f) else Color.Transparent,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { onStyleSelected(theme) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = theme,
                        color = if (isSelected) Color.White else Slate500,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
fun CoreVisualizerSelector(
    currentStyle: String,
    accentColor: Color,
    labelColor: Color,
    onStyleSelected: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
        ) {
            Text(
                text = "SPIN CORE SYNAPSE STYLE",
                fontSize = 9.sp,
                color = Slate500,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "ACTIVE CORE: $currentStyle",
                fontSize = 9.sp,
                color = accentColor,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Slate900.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                .border(1.dp, Slate800, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val cores = listOf("REACTOR", "RADAR", "GEARS", "HEXAGON", "ORB")
            cores.forEach { core ->
                val isSelected = core == currentStyle
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) accentColor.copy(alpha = 0.15f) else Color.Transparent)
                        .border(
                            1.dp,
                            if (isSelected) accentColor.copy(alpha = 0.4f) else Color.Transparent,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { onStyleSelected(core) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = core,
                        color = if (isSelected) Color.White else Slate500,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
fun JarvisImmersiveUi(
    isListening: Boolean = false,
    systemStatus: String = "SYSTEM ONLINE • ALL UNITS NOMINAL",
    recentMemory: String = "No critical memory contexts identified.",
    memoryCount: Int = 0,
    speechText: String? = null,
    isDefaultAssistant: Boolean = false,
    noKeysConfigured: Boolean = false,
    lastSearchEngineUsed: String = "",
    lastTavilyFallbackOccurred: Boolean? = null,
    searchProvider: com.example.domain.SearchProvider = com.example.domain.SearchProvider.LEGACY,
    tavilyKeys: List<com.example.domain.ApiKey> = emptyList(),
    lastSearchProviderSelected: String = "LEGACY",
    lastTavilyRequestStatus: String = "NONE",
    lastTavilyHttpCode: Int? = null,
    lastAnswerSource: String = "LEGACY ORIGINAL",
    lastFallbackTriggered: String = "NO",
    onConfigureAssistant: () -> Unit = {},
    onMicClicked: () -> Unit = {},
    onMenuClicked: () -> Unit = {},
    onKeyboardClicked: () -> Unit = {},
    onGamesClicked: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("jarvis_ui_prefs", android.content.Context.MODE_PRIVATE) }
    var uiStyle by remember { mutableStateOf(prefs.getString("ui_style", "CLASSIC") ?: "CLASSIC") }
    var coreStyle by remember { mutableStateOf(prefs.getString("core_style", "REACTOR") ?: "REACTOR") }

    val activePreset = remember(uiStyle) {
        when (uiStyle) {
            "MINIMAL" -> minimalPreset
            "NEON" -> neonPreset
            "AURORA" -> auroraPreset
            "JARVIS" -> jarvisPreset
            else -> classicPreset
        }
    }

    val finalSystemStatus = remember(systemStatus, activePreset) {
        if (systemStatus == "SYSTEM ONLINE • ALL UNITS NOMINAL") activePreset.statusText else systemStatus
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(activePreset.backgroundBrush)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            bottomBar = {
                BottomInteractionArea(
                    isListening = isListening,
                    accentColor = activePreset.accentColor,
                    cardBg = activePreset.cardBg,
                    borderColor = activePreset.cardBorder,
                    cardShape = activePreset.cardShape,
                    onMicClicked = onMicClicked,
                    onMenuClicked = onMenuClicked,
                    onKeyboardClicked = onKeyboardClicked
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 24.dp)
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                AppHeader(
                    systemStatus = finalSystemStatus,
                    accentColor = activePreset.accentColor,
                    labelColor = activePreset.labelColor,
                    headingFont = activePreset.headingFont,
                    statusIndicatorGlow = activePreset.statusIndicatorGlow
                )
                Spacer(modifier = Modifier.height(16.dp))
                
                ThemeProtocolSelector(
                    currentStyle = uiStyle,
                    accentColor = activePreset.accentColor,
                    labelColor = activePreset.labelColor,
                    onStyleSelected = { newStyle ->
                        uiStyle = newStyle
                        prefs.edit().putString("ui_style", newStyle).apply()
                    }
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                CoreVisualizerSelector(
                    currentStyle = coreStyle,
                    accentColor = activePreset.accentColor,
                    labelColor = activePreset.labelColor,
                    onStyleSelected = { newCore ->
                        coreStyle = newCore
                        prefs.edit().putString("core_style", newCore).apply()
                    }
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                DashboardCards(
                    memoryCount = memoryCount,
                    cardBg = activePreset.cardBg,
                    borderColor = activePreset.cardBorder,
                    accentColor = activePreset.accentColor,
                    labelColor = activePreset.labelColor,
                    cardShape = activePreset.cardShape,
                    fontFamily = activePreset.bodyFont
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(2.dp, activePreset.cardShape)
                        .background(activePreset.cardBg, activePreset.cardShape)
                        .border(1.dp, activePreset.cardBorder, activePreset.cardShape)
                        .clickable { onGamesClicked() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(activePreset.accentColor.copy(alpha = 0.1f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🎮", fontSize = 15.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "SIMULATION PORTAL",
                                fontSize = 10.sp,
                                color = activePreset.accentColor,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                fontFamily = activePreset.headingFont
                            )
                            Text(
                                text = "Run holographic gaming subroutines",
                                fontSize = 11.sp,
                                color = Slate400,
                                fontFamily = activePreset.bodyFont
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Open Games",
                        tint = activePreset.accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                
                if (!isDefaultAssistant) {
                    Spacer(modifier = Modifier.height(14.dp))
                    AssistantSetupWidget(onConfigureClicked = onConfigureAssistant)
                }

                if (noKeysConfigured) {
                    Spacer(modifier = Modifier.height(14.dp))
                    ApiKeySetupWidget(onSetupClicked = onMenuClicked)
                }

                val isTavilyWithNoKeys = remember(searchProvider, tavilyKeys) {
                    searchProvider == com.example.domain.SearchProvider.TAVILY &&
                    tavilyKeys.none { it.isEnabled }
                }

                if (isTavilyWithNoKeys) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF7C2D12).copy(alpha = 0.3f), activePreset.cardShape)
                            .border(1.dp, Color(0xFFEA580C).copy(alpha = 0.6f), activePreset.cardShape)
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Warning",
                                tint = Color(0xFFF97316),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "SYSTEM TELEMETRY WARNING",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF97316),
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "No active Tavily API keys found. Falling back to Legacy Search.",
                                    fontSize = 11.sp,
                                    color = Color(0xFFFFEDD5),
                                    fontFamily = activePreset.bodyFont
                                )
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.weight(1f))
                CentralCoreVisualizer(
                    accentColor = activePreset.accentColor,
                    glowColor = activePreset.glowColor,
                    coreStyle = coreStyle
                )
                Spacer(modifier = Modifier.weight(1f))

                if (!speechText.isNullOrEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .background(activePreset.cardBg, activePreset.cardShape)
                            .border(1.dp, if (speechText.startsWith("[API_ERROR")) Color.Red.copy(alpha = 0.3f) else activePreset.cardBorder.copy(alpha = 0.6f), activePreset.cardShape)
                            .padding(14.dp)
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                            ) {
                                Text(
                                    text = if (speechText.startsWith("[API_ERROR")) "DIAGNOSTIC SYSTEM OVERRIDE TELEMETRY" else "VOCAL CORE RESPONDERS",
                                    fontSize = 10.sp,
                                    color = if (speechText.startsWith("[API_ERROR")) Color(0xFFEF4444) else activePreset.accentColor,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    fontFamily = activePreset.headingFont
                                )
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(if (speechText.startsWith("[API_ERROR")) Color(0xFFEF4444) else activePreset.accentColor, CircleShape)
                                )
                            }
                            
                            // Search Engine telemetry diagnostics
                            if (lastSearchEngineUsed.isNotEmpty() && !speechText.startsWith("[API_ERROR")) {
                                Column(
                                    modifier = Modifier
                                        .padding(bottom = 10.dp)
                                        .fillMaxWidth()
                                        .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(8.dp))
                                        .border(BorderStroke(1.dp, activePreset.accentColor.copy(alpha = 0.2f)), RoundedCornerShape(8.dp))
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "SEARCH TELEMETRY DIAGNOSTICS",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = activePreset.accentColor,
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 1.sp,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                    
                                    // Row 1: Search Provider Selected
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Search Provider Selected:", color = Slate400, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        Text(lastSearchProviderSelected, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    }

                                    // Row 2: Tavily Request Status
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Tavily Request Status:", color = Slate400, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        val statusColor = when (lastTavilyRequestStatus) {
                                            "SUCCESS" -> Color(0xFF22C55E)
                                            "FAILED", "FAILED (0 Enabled Keys)" -> Color(0xFFEF4444)
                                            else -> Slate300
                                        }
                                        Text(lastTavilyRequestStatus, color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    }

                                    // Row 3: HTTP Code
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("HTTP Code:", color = Slate400, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        val httpStr = when (lastTavilyHttpCode) {
                                            null -> "N/A"
                                            -1 -> "NETWORK_ERROR"
                                            else -> lastTavilyHttpCode.toString()
                                        }
                                        val httpColor = if (lastTavilyHttpCode == 200) Color(0xFF22C55E) else if (lastTavilyHttpCode != null) Color(0xFFEF4444) else Color.White
                                        Text(httpStr, color = httpColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    }

                                    // Row 4: Answer Source
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Answer Source:", color = Slate400, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        val sourceColor = if (lastAnswerSource.contains("FALLBACK")) Color(0xFFF97316) else Color.White
                                        Text(lastAnswerSource, color = sourceColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    }

                                    // Row 5: Fallback Triggered
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Fallback Triggered:", color = Slate400, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        val fbColor = if (lastFallbackTriggered == "YES") Color(0xFFF97316) else Color(0xFF22C55E)
                                        Text(lastFallbackTriggered, color = fbColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    }

                                    if (lastFallbackTriggered == "YES") {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF7C2D12).copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                                .border(BorderStroke(0.5.dp, Color(0xFFEA580C).copy(alpha = 0.5f)), RoundedCornerShape(4.dp))
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = "Fallback notice",
                                                tint = Color(0xFFF97316),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "ALERT: Tavily query failed or bypassed. Executing silent legacy backup (DuckDuckGo + Page Scraping) to ensure context delivery.",
                                                color = Color(0xFFFFEDD5),
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Monospace,
                                                lineHeight = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                            
                            androidx.compose.foundation.lazy.LazyColumn(
                                modifier = Modifier.heightIn(max = 130.dp)
                            ) {
                                item {
                                    Text(
                                        text = speechText,
                                        color = if (speechText.startsWith("[API_ERROR")) Color(0xFFFCA5A5) else Slate300,
                                        fontSize = 13.sp,
                                        fontFamily = if (speechText.startsWith("[API_ERROR")) FontFamily.Monospace else activePreset.bodyFont,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }
                }

                ContextMemoryCard(
                    recentMemory = recentMemory,
                    cardBg = activePreset.memoryCardBg,
                    borderColor = activePreset.memoryCardBorder,
                    accentColor = activePreset.accentColor,
                    labelColor = activePreset.accentColor,
                    fontFamily = activePreset.bodyFont,
                    cardShape = activePreset.cardShape
                )
            }
        }
    }
}

@Composable
fun AppHeader(
    systemStatus: String = "SYSTEM ONLINE • ALL UNITS NOMINAL",
    accentColor: Color = Cyan400,
    labelColor: Color = Slate400,
    headingFont: FontFamily = FontFamily.SansSerif,
    statusIndicatorGlow: Color = Cyan400
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column {
            Text(
                text = buildAnnotatedString {
                    append("Good morning, ")
                    withStyle(style = SpanStyle(color = accentColor, fontWeight = FontWeight.SemiBold)) {
                        append("Sir")
                    }
                },
                fontSize = 28.sp,
                fontWeight = FontWeight.Light,
                color = Color.White
            )
            Text(
                text = systemStatus,
                fontSize = 10.sp,
                color = labelColor,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 4.dp),
                fontFamily = headingFont
            )
        }
        
        // Active indicator
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Slate800)
                .border(1.dp, Slate700, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .border(2.dp, accentColor.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(accentColor, CircleShape)
                        .shadow(8.dp, CircleShape, ambientColor = statusIndicatorGlow, spotColor = statusIndicatorGlow)
                )
            }
        }
    }
}

@Composable
fun DashboardCards(
    memoryCount: Int = 0,
    cardBg: Color = Slate900.copy(alpha = 0.5f),
    borderColor: Color = Slate800,
    accentColor: Color = Cyan400,
    labelColor: Color = Slate500,
    cardShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp),
    fontFamily: FontFamily = FontFamily.SansSerif
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Weather Card
        Column(
            modifier = Modifier
                .weight(1f)
                .background(cardBg, cardShape)
                .border(1.dp, borderColor, cardShape)
                .padding(16.dp)
        ) {
            Text("WEATHER", fontSize = 10.sp, color = labelColor, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, fontFamily = fontFamily)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Text("22°C", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Color.White, fontFamily = fontFamily)
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.size(8.dp).background(Color(0xFFFBBF24), CircleShape))
            }
            Text("Sunny, Malibu", fontSize = 10.sp, color = labelColor)
        }
        
        // Memory Card
        Column(
            modifier = Modifier
                .weight(1f)
                .background(cardBg, cardShape)
                .border(1.dp, borderColor, cardShape)
                .padding(16.dp)
        ) {
            Text("MEMORY", fontSize = 10.sp, color = labelColor, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, fontFamily = fontFamily)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Text(memoryCount.toString(), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Color.White, fontFamily = fontFamily)
                Spacer(modifier = Modifier.width(8.dp))
                Text("+12 New", fontSize = 10.sp, color = accentColor, fontFamily = FontFamily.Monospace)
            }
            Text("Active recall nodes", fontSize = 10.sp, color = labelColor)
        }
    }
}

@Composable
fun CentralCoreVisualizer(
    accentColor: Color = Cyan400,
    glowColor: Color = CyanGlow,
    coreStyle: String = "REACTOR"
) {
    val infiniteTransition = rememberInfiniteTransition(label = "core")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "rotation"
    )
    
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp),
        contentAlignment = Alignment.Center
    ) {
        // Ambient Glow
        Box(
            modifier = Modifier
                .size(200.dp)
                .blur(50.dp)
                .background(glowColor, CircleShape)
        )

        // Visualizer Canvas
        Canvas(modifier = Modifier.size(240.dp)) {
            val center = this.center
            val radius = size.minDimension / 2
            
            when (coreStyle) {
                "RADAR" -> {
                    // Kinetic Sonar Telemetry Sweep style
                    // Sweep gradient starting from our current rotation
                    val sweepGradient = Brush.sweepGradient(
                        colors = listOf(accentColor.copy(alpha = 0.5f), accentColor.copy(alpha = 0f)),
                        center = center
                    )

                    rotate(degrees = rotation) {
                        drawArc(
                            brush = sweepGradient,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = true
                        )
                        
                        // Main sweeping needle
                        drawLine(
                            color = accentColor,
                            start = center,
                            end = Offset(
                                x = center.x + radius * kotlin.math.cos(0f),
                                y = center.y + radius * kotlin.math.sin(0f)
                            ),
                            strokeWidth = 2.5.dp.toPx()
                        )
                    }

                    // Dynamic flashing target blips/pings passing under sweep
                    val blips = listOf(
                        Offset(-0.45f, 0.45f) to 215f,
                        Offset(0.65f, -0.2f) to 335f,
                        Offset(-0.35f, -0.6f) to 65f
                    )

                    blips.forEach { (scale, targetAngle) ->
                        val diff = (rotation - targetAngle) % 360f
                        val normalizedDiff = if (diff < 0) diff + 360f else diff
                        
                        // Highly realistic fade-out behind the sweeping beam
                        val alpha = when {
                            normalizedDiff < 60f -> 1f - (normalizedDiff / 60f)
                            normalizedDiff > 340f -> 1f
                            else -> 0.08f
                        }
                        
                        val blipX = center.x + radius * scale.x
                        val blipY = center.y + radius * scale.y
                        
                        // Pulse blip core
                        drawCircle(
                            color = accentColor.copy(alpha = alpha),
                            radius = 5.dp.toPx(),
                            center = Offset(blipX, blipY)
                        )
                        // Ripple rings
                        drawCircle(
                            color = accentColor.copy(alpha = alpha * 0.4f),
                            radius = (10 + (pulse * 6)).dp.toPx(),
                            center = Offset(blipX, blipY),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }

                    // Concentric scanning grids
                    drawCircle(color = Slate800, radius = radius, style = Stroke(width = 1.dp.toPx()))
                    drawCircle(color = accentColor.copy(alpha = 0.2f), radius = radius - 30.dp.toPx(), style = Stroke(width = 1.2.dp.toPx()))
                    drawCircle(color = accentColor.copy(alpha = 0.08f), radius = radius - 60.dp.toPx(), style = Stroke(width = 1.dp.toPx()))
                    
                    // Compass coordinate marks
                    for (i in 0 until 360 step 30) {
                        val angleRad = (i * Math.PI / 180).toFloat()
                        val cosVal = kotlin.math.cos(angleRad)
                        val sinVal = kotlin.math.sin(angleRad)
                        val startX = center.x + (radius - 12.dp.toPx()) * cosVal
                        val startY = center.y + (radius - 12.dp.toPx()) * sinVal
                        val endX = center.x + radius * cosVal
                        val endY = center.y + radius * sinVal
                        drawLine(
                            color = accentColor.copy(alpha = if (i % 90 == 0) 0.6f else 0.25f),
                            start = Offset(startX, startY),
                            end = Offset(endX, endY),
                            strokeWidth = if (i % 90 == 0) 2.dp.toPx() else 1.dp.toPx()
                        )
                    }
                }
                "GEARS" -> {
                    // Chrono-Planetary Lock systems
                    // Outer ring master gear (rotating clockwise)
                    val toothCount = 20
                    val toothWidthRad = (2 * Math.PI / toothCount).toFloat()
                    rotate(degrees = rotation) {
                        val path = Path()
                        for (i in 0 until toothCount) {
                            val angle = i * toothWidthRad
                            val outerR = radius
                            val innerR = radius - 10.dp.toPx()
                            
                            val p1X = center.x + innerR * kotlin.math.cos(angle)
                            val p1Y = center.y + innerR * kotlin.math.sin(angle)
                            val p2X = center.x + outerR * kotlin.math.cos(angle + toothWidthRad * 0.3f)
                            val p2Y = center.y + outerR * kotlin.math.sin(angle + toothWidthRad * 0.3f)
                            val p3X = center.x + outerR * kotlin.math.cos(angle + toothWidthRad * 0.7f)
                            val p3Y = center.y + outerR * kotlin.math.sin(angle + toothWidthRad * 0.7f)
                            val p4X = center.x + innerR * kotlin.math.cos(angle + toothWidthRad)
                            val p4Y = center.y + innerR * kotlin.math.sin(angle + toothWidthRad)
                            
                            if (i == 0) path.moveTo(p1X, p1Y) else path.lineTo(p1X, p1Y)
                            path.lineTo(p2X, p2Y)
                            path.lineTo(p3X, p3Y)
                            path.lineTo(p4X, p4Y)
                        }
                        path.close()
                        drawPath(
                            path = path,
                            color = accentColor.copy(alpha = 0.4f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    // 3 Satellite orbit gears rotating counter-clockwise around the core
                    val orbitRadius = radius - 44.dp.toPx()
                    val planetRadius = 22.dp.toPx()
                    
                    // Orbit tracks
                    drawCircle(
                        color = Slate800,
                        radius = orbitRadius,
                        style = Stroke(width = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f))
                    )

                    for (i in 0 until 3) {
                        val orbitDeg = (i * 120f) + (rotation * 0.5f)
                        val orbitRad = (orbitDeg * Math.PI / 180).toFloat()
                        
                        val planetCenterX = center.x + orbitRadius * kotlin.math.cos(orbitRad)
                        val planetCenterY = center.y + orbitRadius * kotlin.math.sin(orbitRad)
                        val planetCenter = Offset(planetCenterX, planetCenterY)
                        
                        // Draw planet body
                        drawCircle(
                            color = accentColor.copy(alpha = 0.25f),
                            radius = planetRadius,
                            center = planetCenter,
                            style = Stroke(width = 1.5.dp.toPx())
                        )

                        // Internal cross spoke of satellite gear
                        val planetRotation = -rotation * 2.2f
                        rotate(degrees = planetRotation, pivot = planetCenter) {
                            drawLine(
                                color = accentColor.copy(alpha = 0.35f),
                                start = Offset(planetCenterX - planetRadius, planetCenterY),
                                end = Offset(planetCenterX + planetRadius, planetCenterY),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawLine(
                                color = accentColor.copy(alpha = 0.35f),
                                start = Offset(planetCenterX, planetCenterY - planetRadius),
                                end = Offset(planetCenterX, planetCenterY + planetRadius),
                                strokeWidth = 1.dp.toPx()
                            )

                            // 8 small satellite gear teeth
                            val pTeeth = 8
                            val pToothWidthRad = (2 * Math.PI / pTeeth).toFloat()
                            val pPath = Path()
                            for (j in 0 until pTeeth) {
                                val pAngle = j * pToothWidthRad
                                val pOuterR = planetRadius + 3.5.dp.toPx()
                                val pInnerR = planetRadius
                                
                                val pt1X = planetCenterX + pInnerR * kotlin.math.cos(pAngle)
                                val pt1Y = planetCenterY + pInnerR * kotlin.math.sin(pAngle)
                                val pt2X = planetCenterX + pOuterR * kotlin.math.cos(pAngle + pToothWidthRad * 0.3f)
                                val pt2Y = planetCenterY + pOuterR * kotlin.math.sin(pAngle + pToothWidthRad * 0.3f)
                                val pt3X = planetCenterX + pOuterR * kotlin.math.cos(pAngle + pToothWidthRad * 0.7f)
                                val pt3Y = planetCenterY + pOuterR * kotlin.math.sin(pAngle + pToothWidthRad * 0.7f)
                                val pt4X = planetCenterX + pInnerR * kotlin.math.cos(pAngle + pToothWidthRad)
                                val pt4Y = planetCenterY + pInnerR * kotlin.math.sin(pAngle + pToothWidthRad)
                                
                                if (j == 0) pPath.moveTo(pt1X, pt1Y) else pPath.lineTo(pt1X, pt1Y)
                                pPath.lineTo(pt2X, pt2Y)
                                pPath.lineTo(pt3X, pt3Y)
                                pPath.lineTo(pt4X, pt4Y)
                            }
                            pPath.close()
                            drawPath(
                                path = pPath,
                                color = accentColor.copy(alpha = 0.4f),
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }
                }
                "HEXAGON" -> {
                    // Futuristic Honeycomb Shield Grid
                    val drawHexagon = { r: Float, deg: Float, color: Color, width: Float ->
                        rotate(degrees = deg) {
                            val path = Path()
                            for (i in 0 until 6) {
                                val angle = (i * Math.PI / 3).toFloat()
                                val x = center.x + r * kotlin.math.cos(angle)
                                val y = center.y + r * kotlin.math.sin(angle)
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            path.close()
                            drawPath(path = path, color = color, style = Stroke(width = width))
                        }
                    }

                    // Nested slow-spinning tech hexagons
                    drawHexagon(radius, rotation, accentColor.copy(alpha = 0.4f), 2.5.dp.toPx())
                    drawHexagon(radius - 22.dp.toPx(), -rotation * 0.6f, accentColor.copy(alpha = 0.25f), 1.5.dp.toPx())
                    drawHexagon(radius - 45.dp.toPx(), rotation * 1.3f, accentColor.copy(alpha = 0.15f), 1.dp.toPx())

                    // Micro sub-honeycomb coordinates drawn at the outer hexagon vertices
                    rotate(degrees = rotation) {
                        for (i in 0 until 6) {
                            val angle = (i * Math.PI / 3).toFloat()
                            val cornerX = center.x + radius * kotlin.math.cos(angle)
                            val cornerY = center.y + radius * kotlin.math.sin(angle)
                            
                            val subR = 10.dp.toPx()
                            val subPath = Path()
                            for (j in 0 until 6) {
                                val subAngle = (j * Math.PI / 3).toFloat()
                                val sx = cornerX + subR * kotlin.math.cos(subAngle)
                                val sy = cornerY + subR * kotlin.math.sin(subAngle)
                                if (j == 0) subPath.moveTo(sx, sy) else subPath.lineTo(sx, sy)
                            }
                            subPath.close()
                            drawPath(
                                path = subPath,
                                color = accentColor.copy(alpha = 0.45f),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }

                    // Tech radar lock dots & coordinate vector pointers
                    for (i in 0 until 6) {
                        val angle = (i * Math.PI / 3).toFloat() + (rotation * 0.2f * (Math.PI / 180f)).toFloat()
                        val startX = center.x + (radius - 12.dp.toPx()) * kotlin.math.cos(angle)
                        val startY = center.y + (radius - 12.dp.toPx()) * kotlin.math.sin(angle)
                        val endX = center.x + (radius + 8.dp.toPx()) * kotlin.math.cos(angle)
                        val endY = center.y + (radius + 8.dp.toPx()) * kotlin.math.sin(angle)
                        
                        drawLine(
                            color = accentColor.copy(alpha = 0.35f),
                            start = Offset(startX, startY),
                            end = Offset(endX, endY),
                            strokeWidth = 1.5.dp.toPx()
                        )
                        drawCircle(
                            color = accentColor,
                            radius = 2.5.dp.toPx(),
                            center = Offset(endX, endY)
                        )
                    }
                }
                "ORB" -> {
                    // Recreate the center orb/wheel design of the reference image precisely
                    // 1. OUTERMOST BOUNDARY TICK SCALES & RINGS
                    val safeRadius = maxOf(1f, radius)
                    drawCircle(
                        color = accentColor.copy(alpha = 0.35f),
                        radius = safeRadius,
                        style = Stroke(width = 1.2.dp.toPx())
                    )

                    // Draw extremely fine, dense coordinate tick lines around the boundary
                    val outerTickCount = 180
                    for (i in 0 until outerTickCount) {
                        val angleDeg = i * (360f / outerTickCount)
                        val angleRad = (angleDeg * Math.PI / 180).toFloat()
                        val isMajorTick = i % 15 == 0
                        val tickLength = if (isMajorTick) 6.dp.toPx() else 3.5.dp.toPx()
                        
                        val startRadius = maxOf(0f, safeRadius - tickLength)
                        val startX = center.x + startRadius * kotlin.math.cos(angleRad)
                        val startY = center.y + startRadius * kotlin.math.sin(angleRad)
                        val endX = center.x + safeRadius * kotlin.math.cos(angleRad)
                        val endY = center.y + safeRadius * kotlin.math.sin(angleRad)
                        
                        drawLine(
                            color = accentColor.copy(alpha = if (isMajorTick) 0.5f else 0.25f),
                            start = Offset(startX, startY),
                            end = Offset(endX, endY),
                            strokeWidth = if (isMajorTick) 1.5.dp.toPx() else 1.dp.toPx()
                        )
                    }

                    // A second fine continuous helper line just inside the tick marks
                    val internalFineRadius = maxOf(1f, safeRadius - 8.dp.toPx())
                    drawCircle(
                        color = accentColor.copy(alpha = 0.2f),
                        radius = internalFineRadius,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // 2. LAYER AND ARC SYSTEMS - ROTATING IN OPPOSING SPEEDS (Futuristic telemetry depth)
                    val ringARadius = maxOf(1f, safeRadius - 15.dp.toPx())
                    val ringASize = Size(ringARadius * 2f, ringARadius * 2f)
                    val ringATopLeft = Offset(center.x - ringARadius, center.y - ringARadius)
                    rotate(degrees = rotation * 0.4f) {
                        drawArc(
                            color = accentColor.copy(alpha = 0.3f),
                            startAngle = 0f,
                            sweepAngle = 75f,
                            useCenter = false,
                            topLeft = ringATopLeft,
                            size = ringASize,
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawArc(
                            color = accentColor.copy(alpha = 0.35f),
                            startAngle = 110f,
                            sweepAngle = 130f,
                            useCenter = false,
                            topLeft = ringATopLeft,
                            size = ringASize,
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                        drawArc(
                            color = accentColor.copy(alpha = 0.25f),
                            startAngle = 265f,
                            sweepAngle = 55f,
                            useCenter = false,
                            topLeft = ringATopLeft,
                            size = ringASize,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    val ringBRadius = maxOf(1f, safeRadius - 26.dp.toPx())
                    val ringBSize = Size(ringBRadius * 2f, ringBRadius * 2f)
                    val ringBTopLeft = Offset(center.x - ringBRadius, center.y - ringBRadius)
                    rotate(degrees = -rotation * 0.25f) {
                        drawArc(
                            color = accentColor.copy(alpha = 0.15f),
                            startAngle = 30f,
                            sweepAngle = 160f,
                            useCenter = false,
                            topLeft = ringBTopLeft,
                            size = ringBSize,
                            style = Stroke(width = 4.dp.toPx())
                        )
                        drawArc(
                            color = accentColor.copy(alpha = 0.15f),
                            startAngle = 210f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = ringBTopLeft,
                            size = ringBSize,
                            style = Stroke(width = 4.dp.toPx())
                        )
                    }

                    // 3. SLATE & GOLD MAIN CARDINAL PIN-DOT RING
                    val dotsRingRadius = maxOf(1f, safeRadius - 38.dp.toPx())
                    drawCircle(
                        color = accentColor.copy(alpha = 0.25f),
                        radius = dotsRingRadius,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    
                    drawLine(
                        color = accentColor.copy(alpha = 0.15f),
                        start = Offset(center.x, center.y - dotsRingRadius),
                        end = Offset(center.x, center.y + dotsRingRadius),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = accentColor.copy(alpha = 0.15f),
                        start = Offset(center.x - dotsRingRadius, center.y),
                        end = Offset(center.x + dotsRingRadius, center.y),
                        strokeWidth = 1.dp.toPx()
                    )

                    val pins = listOf(0f, 90f, 180f, 270f)
                    pins.forEach { angleDeg ->
                        val angleRad = (angleDeg * Math.PI / 180f).toFloat()
                        val pinX = center.x + dotsRingRadius * kotlin.math.cos(angleRad)
                        val pinY = center.y + dotsRingRadius * kotlin.math.sin(angleRad)
                        val pinOffset = Offset(pinX, pinY)

                        drawCircle(
                            color = accentColor.copy(alpha = 0.35f),
                            radius = 7.dp.toPx(),
                            center = pinOffset
                        )
                        drawCircle(
                            color = Color(0xFFFBBF24),
                            radius = 3.5.dp.toPx(),
                            center = pinOffset
                        )
                    }

                    // 4. POWER-CONDUIT BOLD INNER ARCS
                    val boldArcRadius = maxOf(1f, safeRadius - 50.dp.toPx())
                    val boldArcSize = Size(boldArcRadius * 2f, boldArcRadius * 2f)
                    val boldArcTopLeft = Offset(center.x - boldArcRadius, center.y - boldArcRadius)
                    rotate(degrees = rotation * 0.7f) {
                        val boldSweep1 = 45f
                        val boldSweep2 = 70f
                        val boldSweep3 = 90f
                        
                        drawArc(
                            color = Color(0xFFFBBF24).copy(alpha = 0.9f),
                            startAngle = 10f,
                            sweepAngle = boldSweep1,
                            useCenter = false,
                            topLeft = boldArcTopLeft,
                            size = boldArcSize,
                            style = Stroke(width = 5.dp.toPx())
                        )
                        drawArc(
                            color = Color(0xFFFBBF24).copy(alpha = 0.85f),
                            startAngle = 100f,
                            sweepAngle = boldSweep2,
                            useCenter = false,
                            topLeft = boldArcTopLeft,
                            size = boldArcSize,
                            style = Stroke(width = 5.dp.toPx())
                        )
                        drawArc(
                            color = Color(0xFFFBBF24).copy(alpha = 0.9f),
                            startAngle = 220f,
                            sweepAngle = boldSweep3,
                            useCenter = false,
                            topLeft = boldArcTopLeft,
                            size = boldArcSize,
                            style = Stroke(width = 5.dp.toPx())
                        )

                        drawArc(
                            color = Color(0xFFD97706).copy(alpha = 0.4f),
                            startAngle = 10f,
                            sweepAngle = boldSweep1,
                            useCenter = false,
                            topLeft = boldArcTopLeft,
                            size = boldArcSize,
                            style = Stroke(width = 8.dp.toPx())
                        )
                        drawArc(
                            color = Color(0xFFD97706).copy(alpha = 0.4f),
                            startAngle = 100f,
                            sweepAngle = boldSweep2,
                            useCenter = false,
                            topLeft = boldArcTopLeft,
                            size = boldArcSize,
                            style = Stroke(width = 8.dp.toPx())
                        )
                        drawArc(
                            color = Color(0xFFD97706).copy(alpha = 0.4f),
                            startAngle = 220f,
                            sweepAngle = boldSweep3,
                            useCenter = false,
                            topLeft = boldArcTopLeft,
                            size = boldArcSize,
                            style = Stroke(width = 8.dp.toPx())
                        )
                    }

                    val innerTrackRadius = maxOf(1f, safeRadius - 62.dp.toPx())
                    rotate(degrees = -rotation * 0.9f) {
                        drawCircle(
                            color = accentColor.copy(alpha = 0.25f),
                            radius = innerTrackRadius,
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 25f), 0f)
                            )
                        )
                        for (i in 0 until 6) {
                            val dotAngleRad = (i * 60f * Math.PI / 180f).toFloat()
                            val dotX = center.x + innerTrackRadius * kotlin.math.cos(dotAngleRad)
                            val dotY = center.y + innerTrackRadius * kotlin.math.sin(dotAngleRad)
                            drawCircle(
                                color = accentColor.copy(alpha = 0.6f),
                                radius = 2.dp.toPx(),
                                center = Offset(dotX, dotY)
                            )
                        }
                    }

                    // 5. STUNNING LAYERED GLOWING ENERGY INNER CORE (Centered glowing orb)
                    val orbRadius = maxOf(1f, safeRadius - 72.dp.toPx())
                    val dynamicOrbRadius = maxOf(1f, orbRadius * (0.95f + (pulse * 0.08f)))
                    val dynamicOrbSize = Size(dynamicOrbRadius * 2f, dynamicOrbRadius * 2f)
                    val dynamicOrbTopLeft = Offset(center.x - dynamicOrbRadius, center.y - dynamicOrbRadius)
                    
                    val orbBrush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White,
                            0.15f to Color(0xFFFFFBEB),
                            0.35f to Color(0xFFFDE68A),
                            0.60f to Color(0xFFF59E0B),
                            0.82f to Color(0xFFD97706),
                            0.95f to Color(0xFF7C2D12).copy(alpha = 0.8f),
                            1.0f to Color.Transparent
                        ),
                        center = center,
                        radius = dynamicOrbRadius
                    )

                    drawCircle(
                        brush = orbBrush,
                        radius = dynamicOrbRadius,
                        center = center
                    )

                    rotate(degrees = rotation * 1.5f) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.5f),
                            startAngle = 45f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = dynamicOrbTopLeft,
                            size = dynamicOrbSize,
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                        drawArc(
                            color = Color(0xFFFEF3C7).copy(alpha = 0.4f),
                            startAngle = 180f,
                            sweepAngle = 120f,
                            useCenter = false,
                            topLeft = dynamicOrbTopLeft,
                            size = dynamicOrbSize,
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }
                    rotate(degrees = -rotation * 2.1f) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.4f),
                            startAngle = 0f,
                            sweepAngle = 60f,
                            useCenter = false,
                            topLeft = dynamicOrbTopLeft,
                            size = dynamicOrbSize,
                            style = Stroke(width = 1.0.dp.toPx())
                        )
                        drawArc(
                            color = Color(0xFFFEF3C7).copy(alpha = 0.35f),
                            startAngle = 120f,
                            sweepAngle = 100f,
                            useCenter = false,
                            topLeft = dynamicOrbTopLeft,
                            size = dynamicOrbSize,
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }
                }
                else -> {
                    // "REACTOR" - Heavily Segmented Power Arc Reactor containment ring
                    val segments = 10
                    val sweepAngle = 360f / segments
                    
                    rotate(degrees = rotation * 0.6f) {
                        for (i in 0 until segments) {
                            val startAngle = i * sweepAngle + 3f
                            val arcSweep = sweepAngle - 6f
                            drawArc(
                                color = accentColor.copy(alpha = 0.45f),
                                startAngle = startAngle,
                                sweepAngle = arcSweep,
                                useCenter = false,
                                style = Stroke(
                                    width = 7.dp.toPx(),
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            )
                        }
                    }

                    // Inner reverse-spinning charging field (dashed pattern)
                    rotate(degrees = -rotation * 1.4f) {
                        drawCircle(
                            color = accentColor.copy(alpha = 0.3f),
                            radius = radius - 28.dp.toPx(),
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 14f), 0f)
                            )
                        )

                        // Node charge poles
                        for (i in 0 until 4) {
                            val angleRad = (i * Math.PI / 2).toFloat()
                            val cos = kotlin.math.cos(angleRad)
                            val sin = kotlin.math.sin(angleRad)
                            drawCircle(
                                color = accentColor,
                                radius = 2.5.dp.toPx(),
                                center = Offset(
                                    x = center.x + (radius - 28.dp.toPx()) * cos,
                                    y = center.y + (radius - 28.dp.toPx()) * sin
                                )
                            )
                        }
                    }

                    // Heavy outer mechanical lock bezel
                    drawCircle(
                        color = Slate800,
                        radius = radius + 4.dp.toPx(),
                        style = Stroke(width = 2.5.dp.toPx())
                    )

                    // Slow pulsing auxiliary containment circle
                    drawCircle(
                        color = accentColor.copy(alpha = 0.15f * pulse),
                        radius = radius - 52.dp.toPx(),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }
        
        // Pulse Core
        if (coreStyle != "ORB") {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(1.dp, accentColor.copy(alpha = 0.4f), CircleShape)
                    .shadow(30.dp, CircleShape, ambientColor = glowColor),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size((48 * pulse).dp)
                        .border(4.dp, accentColor.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.size(16.dp).rotate(45f).background(Color.White, RoundedCornerShape(2.dp)))
                }
            }
        }
        
        // Data Callouts (Static overlays)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 16.dp, y = (-40).dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .border(1.dp, Slate800, RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text("VOICE_DETECTED: 0.0s", color = accentColor, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        }
        
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-16).dp, y = 40.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .border(1.dp, Slate800, RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text("SYNC: STABLE", color = Slate400, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun ContextMemoryCard(
    recentMemory: String = "\"You mentioned working on the PrayerMute project earlier. Should I prioritize notifications related to this?\"",
    cardBg: Color = Color(0xFF082F49).copy(alpha = 0.2f),
    borderColor: Color = Cyan400.copy(alpha = 0.2f),
    accentColor: Color = Cyan400,
    labelColor: Color = Cyan400,
    fontFamily: FontFamily = FontFamily.Serif,
    cardShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp)
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardBg, cardShape)
            .border(1.dp, borderColor, cardShape)
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("RECENT MEMORY CONTEXT", color = labelColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Box(modifier = Modifier.size(6.dp).background(accentColor, CircleShape))
        }
        Text(
            text = recentMemory,
            color = Slate300,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            fontFamily = fontFamily,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
        )
    }
}

@Composable
fun BottomInteractionArea(
    isListening: Boolean = false,
    accentColor: Color = Cyan400,
    cardBg: Color = Slate900,
    borderColor: Color = Slate800,
    cardShape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    onMicClicked: () -> Unit = {},
    onMenuClicked: () -> Unit = {},
    onKeyboardClicked: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = 100f
                )
            )
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .padding(bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Keyboard Button
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(cardBg, cardShape)
                    .border(1.dp, borderColor, cardShape)
                    .clickable { onKeyboardClicked() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Create, contentDescription = "Keyboard", tint = Slate400)
            }
            
            // Main Voice Trigger
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .background(if (isListening) accentColor else cardBg, cardShape)
                    .border(1.dp, if (isListening) Color.Transparent else borderColor, cardShape)
                    .shadow(if (isListening) 20.dp else 0.dp, cardShape, ambientColor = accentColor, spotColor = accentColor)
                    .clickable { onMicClicked() },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (isListening) {
                        Box(modifier = Modifier.size(8.dp).background(Color.White.copy(alpha = 0.4f), CircleShape))
                        Text("LISTENING...", color = Color.Black, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, fontSize = 14.sp)
                    } else {
                        Icon(androidx.compose.material.icons.Icons.Default.Mic, contentDescription = "Mic", tint = accentColor)
                        Text("TAP TO SPEAK", color = accentColor, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, fontSize = 14.sp)
                    }
                }
            }
            
            // Settings Button
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(cardBg, cardShape)
                    .border(1.dp, borderColor, cardShape)
                    .clickable { onMenuClicked() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Slate400)
            }
        }
    }
}

@Composable
fun AssistantSetupWidget(onConfigureClicked: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF7F1D1D).copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .clickable { onConfigureClicked() }
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(Color(0xFFEF4444), CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "INTEGRATION UNLINKED",
                    fontSize = 10.sp,
                    color = Color(0xFFF87171),
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    "Jarvis is not registered as your default assistant. Hold power button shortcut is unlinked.",
                    fontSize = 11.sp,
                    color = Slate300
                )
            }
            Text(
                "LINK",
                fontSize = 11.sp,
                color = Color(0xFFEF4444),
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantSetupWizardDialog(
    onDismiss: () -> Unit,
    isDefaultAssistant: Boolean,
    isAudioPermissionGranted: Boolean,
    onLaunchSettings: () -> Unit,
    isStandbyServiceRunning: Boolean,
    onToggleStandbyService: (Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "JARVIS ASSISTANT INTEGRATION WIZARD",
                color = Cyan400,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                fontFamily = FontFamily.Monospace
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    "Sir, please complete the system parameters below to enable seamless voice integrations via system gestures.",
                    color = Slate400,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )

                // Divider custom
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Slate800))

                // Step 1: Voice authorization
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(if (isAudioPermissionGranted) Color(0xFF22C55E) else Slate800, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "1",
                            color = if (isAudioPermissionGranted) Color.Black else Slate400,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Vocal Core Authorization", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (isAudioPermissionGranted) "Authorized (Microphone connected)." else "Awaiting mic permissions.",
                            color = if (isAudioPermissionGranted) Cyan400 else Slate400,
                            fontSize = 11.sp
                        )
                    }
                }

                // Step 2: Bind Assist App
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(if (isDefaultAssistant) Color(0xFF22C55E) else Slate800, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "2",
                            color = if (isDefaultAssistant) Color.Black else Slate400,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Default Assistant APP Binder", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (isDefaultAssistant) "Linked (Default Assistant Active)." else "Secure Settings → Default Apps → Digital Assistant",
                            color = if (isDefaultAssistant) Cyan400 else Slate400,
                            fontSize = 11.sp
                        )
                    }
                }

                if (!isDefaultAssistant) {
                    Button(
                        onClick = onLaunchSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = Cyan400, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(38.dp)
                    ) {
                        Text("CONFIGURE IN SETTINGS", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                    }
                }

                // Divider custom
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Slate800))

                // Option: Persistent Background Service
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Background Standby Service", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Maintains rapid vocal capture standby speeds",
                            color = Slate400,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = isStandbyServiceRunning,
                        onCheckedChange = onToggleStandbyService,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Cyan400,
                            checkedTrackColor = Cyan400.copy(alpha = 0.3f),
                            uncheckedThumbColor = Slate500,
                            uncheckedTrackColor = Slate800
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("CLOSE", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        },
        containerColor = DarkBg,
        tonalElevation = 6.dp,
        modifier = Modifier.border(1.dp, Slate800, RoundedCornerShape(28.dp))
    )
}

@Composable
fun ApiKeySetupWidget(onSetupClicked: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF7F1D1D).copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .clickable { onSetupClicked() }
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(Color(0xFFEF4444), CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "COGNITIVE OFFLINE",
                    fontSize = 10.sp,
                    color = Color(0xFFF87171),
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    "No API key configured. Please add a Groq, Gemini, or OpenRouter API key to continue.",
                    fontSize = 11.sp,
                    color = Slate300
                )
            }
            Text(
                "SETUP",
                fontSize = 11.sp,
                color = Color(0xFFEF4444),
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

