package com.example.ui

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.example.MainActivity
import com.example.ui.theme.*
import com.example.voice.VoiceManager
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState

class AssistantOverlayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.example.action.ActionExecutor.activeActivity = this
        setContent {
            MyApplicationTheme(darkTheme = true) {
                val viewModel = ViewModelProvider(this)[JarvisViewModel::class.java]
                AssistantOverlayView(
                    viewModel = viewModel,
                    onOpenFullApp = {
                        val intent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivity(intent)
                    },
                    onDismiss = {
                        finish()
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (com.example.action.ActionExecutor.activeActivity == this) {
            com.example.action.ActionExecutor.activeActivity = null
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun AssistantOverlayView(
    viewModel: JarvisViewModel,
    onOpenFullApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val permissionState = rememberPermissionState(Manifest.permission.RECORD_AUDIO)

    val isListening by viewModel.isListening.collectAsState()
    val systemStatus by viewModel.systemStatus.collectAsState()
    val speechText by viewModel.speechText.collectAsState()

    var currentRmsdB by remember { mutableStateOf(0f) }
    var isTtsSpeaking by remember { mutableStateOf(false) }

    val voiceManager = remember {
        VoiceManager(
            context = context,
            onResult = { result ->
                viewModel.processUserInput(result)
            },
            onListeningStateChanged = { listening ->
                viewModel.setListening(listening)
            }
        ).apply {
            onRmsChanged = { rms ->
                currentRmsdB = rms
            }
            onSpeakingChanged = { speaking ->
                isTtsSpeaking = speaking
            }
        }
    }

    DisposableEffect(Unit) {
        viewModel.onSpeakRequested = { text ->
            voiceManager.speak(text)
        }
        onDispose {
            voiceManager.destroy()
        }
    }

    // Immediately start listening once permission is granted
    LaunchedEffect(permissionState.status.isGranted) {
        if (permissionState.status.isGranted) {
            voiceManager.startListening()
        } else {
            permissionState.launchPermissionRequest()
        }
    }

    // Determine current state colors
    val isThinking = systemStatus.contains("PROCESSING")
    val stateColor = when {
        isListening -> Color(0xFF3B82F6) // Vibrant Blue
        isThinking -> Color(0xFFF97316)  // Radiant Gold/Orange
        isTtsSpeaking -> Color(0xFF14B8A6) // Teal/Cyan
        else -> Color(0xFF3B82F6)
    }

    // Background Container (Translucent dim / Tap outside to dismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onDismiss()
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        // Floating minimal content container (centered horizontally near bottom)
        Column(
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {} // Override clicking on the assistant UI elements themselves so they don't dismiss
                .padding(bottom = 80.dp) // Offset above system navigation bar
                .fillMaxWidth()
                .pointerInput(Unit) {
                    // Swipe down to dismiss
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            if (dragAmount.y > 15f) {
                                onDismiss()
                            }
                        }
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Speech Text / Response Bubble (Displayed nicely ABOVE the Orb)
            val displaySpeechText = speechText ?: ""
            if (displaySpeechText.isNotEmpty()) {
                Text(
                    text = displaySpeechText,
                    fontSize = 15.sp,
                    color = if (isTtsSpeaking) Color(0xFF2DD4BF) else Color.White,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .padding(horizontal = 16.dp),
                    fontFamily = FontFamily.SansSerif,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            // Central Interactive Row containing Waveforms and Glowing Matte Orb
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Left voice waveform
                VoiceWaveform(
                    isLeft = true,
                    isListening = isListening,
                    isThinking = isThinking,
                    isSpeaking = isTtsSpeaking,
                    rmsDb = currentRmsdB,
                    stateColor = stateColor
                )

                Spacer(modifier = Modifier.width(20.dp))

                // The redesigned glowing matte orb
                JarvisGlowingOverlayOrb(
                    isListening = isListening,
                    isThinking = isThinking,
                    isSpeaking = isTtsSpeaking,
                    currentRmsdB = currentRmsdB,
                    stateColor = stateColor,
                    onTap = {
                        if (!isListening) {
                            voiceManager.startListening()
                        }
                    },
                    onSwipeUp = onOpenFullApp
                )

                Spacer(modifier = Modifier.width(20.dp))

                // Right voice waveform
                VoiceWaveform(
                    isLeft = false,
                    isListening = isListening,
                    isThinking = isThinking,
                    isSpeaking = isTtsSpeaking,
                    rmsDb = currentRmsdB,
                    stateColor = stateColor
                )
            }

            // Status message shown below the orb
            Text(
                text = when {
                    isListening -> "Listening..."
                    isThinking -> "Thinking..."
                    isTtsSpeaking -> "Jarvis"
                    else -> "Online"
                },
                fontSize = 13.sp,
                color = stateColor.copy(alpha = 0.85f),
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
fun VoiceWaveform(
    isLeft: Boolean,
    isListening: Boolean,
    isThinking: Boolean,
    isSpeaking: Boolean,
    rmsDb: Float,
    stateColor: Color
) {
    val barCount = 8
    val infiniteTransition = rememberInfiniteTransition(label = "waveform")

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val indices = if (isLeft) (0 until barCount).toList() else (0 until barCount).reversed().toList()

        for (i in indices) {
            // Distance calculations to taper heights towards the edge
            val closeness = if (isLeft) {
                (i + 1).toFloat() / barCount
            } else {
                (barCount - i).toFloat() / barCount
            }

            val scaleFactor by infiniteTransition.animateFloat(
                initialValue = 0.2f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 500 + (i * 35),
                        delayMillis = i * 40,
                        easing = LinearOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ), label = "bar_$i"
            )

            val baseHeight = when {
                isListening -> {
                    val volumeRatio = (rmsDb.coerceIn(0f, 14f) / 14f)
                    val minHeight = 4.dp
                    val maxHeight = 28.dp
                    minHeight + (maxHeight * closeness * (0.3f + volumeRatio * 0.7f * scaleFactor))
                }
                isThinking -> {
                    val minHeight = 4.dp
                    val maxHeight = 16.dp
                    minHeight + (maxHeight * closeness * (0.4f + scaleFactor * 0.6f))
                }
                isSpeaking -> {
                    val minHeight = 4.dp
                    val maxHeight = 26.dp
                    minHeight + (maxHeight * closeness * (0.3f + scaleFactor * 0.7f))
                }
                else -> 4.dp
            }

            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(baseHeight)
                    .background(stateColor.copy(alpha = 0.8f), RoundedCornerShape(1.5.dp))
            )
        }
    }
}

@Composable
fun JarvisGlowingOverlayOrb(
    isListening: Boolean,
    isThinking: Boolean,
    isSpeaking: Boolean,
    currentRmsdB: Float,
    stateColor: Color,
    onTap: () -> Unit,
    onSwipeUp: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_effects")

    // Beautiful bio-inspired breathing animation for when the assistant is Idle/Online
    val idleBreathingScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)), // Slow, deep breathing
            repeatMode = RepeatMode.Reverse
        ), label = "idle_breathing"
    )

    // Vibrant active pulse animation for interaction states (Listening, Thinking, Speaking)
    val activeStatePulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "active_pulse"
    )

    val isIdle = !isListening && !isThinking && !isSpeaking
    val idleWeight by animateFloatAsState(
        targetValue = if (isIdle) 1f else 0f,
        animationSpec = tween(durationMillis = 600, easing = LinearOutSlowInEasing),
        label = "idle_weight"
    )

    val pulseScale = (idleBreathingScale * idleWeight) + (activeStatePulseScale * (1f - idleWeight))

    val volumeScale = remember { Animatable(1f) }
    LaunchedEffect(currentRmsdB, isListening) {
        if (isListening) {
            val target = 1f + (currentRmsdB.coerceIn(0f, 14f) / 14f) * 0.12f
            volumeScale.animateTo(
                targetValue = target,
                animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)
            )
        } else {
            volumeScale.animateTo(1f)
        }
    }

    val finalOrbScale = pulseScale * volumeScale.value

    val coroutineScope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    var hasTriggeredSwipeUp by remember { mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val thresholdPx = with(density) { -80.dp.toPx() }

    Box(
        modifier = Modifier
            .size(105.dp)
            .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { _ -> onTap() }
                )
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        hasTriggeredSwipeUp = false
                    },
                    onDragEnd = {
                        if (!hasTriggeredSwipeUp) {
                            coroutineScope.launch {
                                dragOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        if (!hasTriggeredSwipeUp) {
                            coroutineScope.launch {
                                dragOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        if (!hasTriggeredSwipeUp) {
                            coroutineScope.launch {
                                val newY = (dragOffsetY.value + dragAmount).coerceAtMost(50f)
                                dragOffsetY.snapTo(newY)
                                if (newY <= thresholdPx) {
                                    hasTriggeredSwipeUp = true
                                    onSwipeUp()
                                    dragOffsetY.snapTo(0f)
                                }
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Outer soft ambient matte glow blur
        Box(
            modifier = Modifier
                .size((92 * finalOrbScale).dp)
                .blur(18.dp)
                .background(stateColor.copy(alpha = 0.18f), CircleShape)
        )

        // The glowing outer ring (Matte high-fidelity design)
        Box(
            modifier = Modifier
                .size((82 * finalOrbScale).dp)
                .border(
                    width = 2.8.dp,
                    brush = Brush.radialGradient(
                        colors = listOf(stateColor.copy(alpha = 0.95f), stateColor.copy(alpha = 0.45f))
                    ),
                    shape = CircleShape
                )
                .shadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = stateColor,
                    spotColor = stateColor
                )
        )

        // Matte central sphere core (premium 3D shadow style)
        val coreGradientColors = when {
            isListening -> listOf(Color(0xFF1E3A8A), Color(0xFF0F172A))
            isThinking -> listOf(Color(0xFF7C2D12), Color(0xFF0F172A))
            isSpeaking -> listOf(Color(0xFF115E59), Color(0xFF0F172A))
            else -> listOf(Color(0xFF1E293B), Color(0xFF0F172A))
        }

        Box(
            modifier = Modifier
                .size((52 * finalOrbScale).dp)
                .background(
                    brush = Brush.linearGradient(
                        colors = coreGradientColors
                    ),
                    shape = CircleShape
                )
                .border(
                    width = 1.2.dp,
                    color = stateColor.copy(alpha = 0.35f),
                    shape = CircleShape
                )
                .shadow(
                    elevation = 6.dp,
                    shape = CircleShape,
                    clip = true,
                    ambientColor = stateColor.copy(alpha = 0.25f),
                    spotColor = stateColor.copy(alpha = 0.25f)
                ),
            contentAlignment = Alignment.Center
        ) {
            // Soft gradient accent on top left of the sphere to give organic matte depth
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                stateColor.copy(alpha = 0.32f),
                                Color.Transparent
                            ),
                            radius = 65f
                        )
                    )
            )
        }
    }
}
