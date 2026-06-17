package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AiProvider
import com.example.domain.ApiKey
import com.example.ui.theme.DarkBg
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate300

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: JarvisViewModel
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Cognitive Core, 1 = Memories
    val memories by viewModel.memories.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        "JARVIS SYSTEM CONSOLE", 
                        color = Color.White, 
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontSize = 18.sp,
                        fontFamily = FontFamily.Monospace
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Cyan400)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBg)
            )
        },
        containerColor = DarkBg
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Futuristic Tab Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .background(Slate900, RoundedCornerShape(24.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TabButton(
                    text = "COGNITIVE CORE", 
                    isActive = activeTab == 0, 
                    onClick = { activeTab = 0 }
                )
                TabButton(
                    text = "CORTICAL MEMORIES", 
                    isActive = activeTab == 1, 
                    onClick = { activeTab = 1 }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (activeTab == 0) {
                CognitiveCoreSettings(viewModel = viewModel)
            } else {
                MemoriesSettings(memories = memories, viewModel = viewModel)
            }
        }
    }
}

@Composable
fun TabButton(text: String, isActive: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(44.dp)
            .padding(vertical = 2.dp)
            .background(
                if (isActive) Cyan400.copy(alpha = 0.15f) else Color.Transparent,
                RoundedCornerShape(20.dp)
            )
            .border(
                BorderStroke(
                    1.dp, 
                    if (isActive) Cyan400.copy(alpha = 0.4f) else Color.Transparent
                ),
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isActive) Cyan400 else Slate400,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun CognitiveCoreSettings(viewModel: JarvisViewModel) {
    val currentProvider by viewModel.selectedProviderState.collectAsState()
    val modelGroq by viewModel.selectedModelGroqState.collectAsState()
    val modelGemini by viewModel.selectedModelGeminiState.collectAsState()
    val modelOpenRouter by viewModel.selectedModelOpenRouterState.collectAsState()

    val groqKeys by viewModel.groqKeysState.collectAsState()
    val geminiKeys by viewModel.geminiKeysState.collectAsState()
    val openRouterKeys by viewModel.openRouterKeysState.collectAsState()

    // Collect Jarvis System Preferences & Tavily states at Composable top-level
    val searchProvider by viewModel.selectedSearchProviderState.collectAsState()
    val preferredLanguage by viewModel.preferredLanguageState.collectAsState()
    val autoSpeak by viewModel.autoSpeakState.collectAsState()
    val voiceName by viewModel.voiceNameState.collectAsState()
    val tavilyKeysList by viewModel.tavilyKeysState.collectAsState()
    val tavilyTestStatuses by viewModel.tavilyKeyTestStatus.collectAsState()

    var showAddKeyForm by remember { mutableStateOf(false) }
    var newKeyLabel by remember { mutableStateOf("") }
    var newKeyValue by remember { mutableStateOf("") }
    var newKeyVisible by remember { mutableStateOf(false) }

    var editingKeyId by remember { mutableStateOf<String?>(null) }
    var editingKeyLabel by remember { mutableStateOf("") }
    var editingKeyValue by remember { mutableStateOf("") }
    var editingKeyVisible by remember { mutableStateOf(false) }

    // Tavily state managers
    var showAddTavilyKeyForm by remember { mutableStateOf(false) }
    var newTavilyKeyLabel by remember { mutableStateOf("") }
    var newTavilyKeyValue by remember { mutableStateOf("") }
    var newTavilyKeyVisible by remember { mutableStateOf(false) }

    var editingTavilyKeyId by remember { mutableStateOf<String?>(null) }
    var editingTavilyKeyLabel by remember { mutableStateOf("") }
    var editingTavilyKeyValue by remember { mutableStateOf("") }
    var editingTavilyKeyVisible by remember { mutableStateOf(false) }

    val activeModel = when (currentProvider) {
        AiProvider.GROQ -> modelGroq
        AiProvider.GEMINI -> modelGemini
        AiProvider.OPENROUTER -> modelOpenRouter
    }

    val activeKeysList = when (currentProvider) {
        AiProvider.GROQ -> groqKeys
        AiProvider.GEMINI -> geminiKeys
        AiProvider.OPENROUTER -> openRouterKeys
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Section: Provider Selected
        item {
            Text(
                "PROVIDER SELECTION", 
                fontSize = 12.sp, 
                color = Cyan400, 
                fontWeight = FontWeight.Bold, 
                letterSpacing = 1.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiProvider.values().forEach { provider ->
                    ProviderBadgeItem(
                        provider = provider,
                        isSelected = currentProvider == provider,
                        onClick = { viewModel.selectAiProvider(provider) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Section: Jarvis Preferences collapsible card
        item {
            var isExpanded by remember { mutableStateOf(false) }
            val isTavily = searchProvider == com.example.domain.SearchProvider.TAVILY
            
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Slate900, RoundedCornerShape(16.dp))
                    .border(
                        BorderStroke(
                            1.dp, 
                            if (isExpanded) Cyan400.copy(alpha = 0.5f) else Color.Transparent
                        ),
                        RoundedCornerShape(16.dp)
                    )
                    .clickable { isExpanded = !isExpanded }
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Settings, 
                            contentDescription = "Preferences", 
                            tint = Cyan400,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "JARVIS SYSTEM PREFERENCES", 
                            fontSize = 12.sp, 
                            color = Color.White, 
                            fontWeight = FontWeight.Bold, 
                            letterSpacing = 1.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Icon(
                        if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle Section",
                        tint = Slate400
                    )
                }
                
                if (isExpanded) {
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Preference Group 1: Search provider
                    Text(
                        "WEB SEARCH PROVIDER", 
                        fontSize = 11.sp, 
                        color = Cyan400, 
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Option A: Legacy
                        val isLegacy = searchProvider == com.example.domain.SearchProvider.LEGACY
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (isLegacy) Slate800 else Color.Transparent, RoundedCornerShape(10.dp))
                                .border(
                                    BorderStroke(1.dp, if (isLegacy) Cyan400.copy(alpha = 0.6f) else Slate800),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { viewModel.selectSearchProvider(com.example.domain.SearchProvider.LEGACY) }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "LEGACY DDG SEARCH\n(Standard Scraper)", 
                                color = if (isLegacy) Color.White else Slate400, 
                                fontSize = 11.sp, 
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                        
                        // Option B: Tavily
                        val isTavily = searchProvider == com.example.domain.SearchProvider.TAVILY
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (isTavily) Slate800 else Color.Transparent, RoundedCornerShape(10.dp))
                                .border(
                                    BorderStroke(1.dp, if (isTavily) Cyan400.copy(alpha = 0.6f) else Slate800),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { viewModel.selectSearchProvider(com.example.domain.SearchProvider.TAVILY) }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "TAVILY RETRIEVAL\n(Context Harvester)", 
                                color = if (isTavily) Color.White else Slate400, 
                                fontSize = 11.sp, 
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                    
                    if (isTavily) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "Tavily harnesses advanced research depth to feed highly relevant, rich context summaries directly to your Selected AI Brain, Sir.",
                            color = Slate300,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = Slate800, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Preference Group 2: Language, Auto Speak, and Voice
                    Text(
                        "SYSTEM COGNITION & SPEECH", 
                        fontSize = 11.sp, 
                        color = Cyan400, 
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Language - Moved under Coming Soon as it's not connected to LLM, TTS, Translation, or Search yet.
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Preferred Language", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                Text("Multilingual system override", color = Cyan400, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            Box(
                                modifier = Modifier
                                    .background(Slate800, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("COMING SOON", color = Cyan400, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Auto Speak
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Auto Speak Responses", color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            Text("Read vocal feedback instantly", color = Slate400, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        Switch(
                            checked = autoSpeak,
                            onCheckedChange = { viewModel.setAutoSpeak(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = Cyan400,
                                uncheckedThumbColor = Slate400,
                                uncheckedTrackColor = Slate800
                            )
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Voice Selection
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Vocal Synthesizer Voice", color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("Male Jarvis", "Female Friday").forEach { name ->
                                val isSelected = voiceName == name
                                Box(
                                    modifier = Modifier
                                        .background(if (isSelected) Cyan400.copy(alpha = 0.15f) else Color.Transparent, RoundedCornerShape(8.dp))
                                        .border(BorderStroke(1.dp, if (isSelected) Cyan400 else Slate800), RoundedCornerShape(8.dp))
                                        .clickable { viewModel.setVoiceName(name) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(name, color = if (isSelected) Cyan400 else Slate400, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section: Model Selected
        item {
            Text(
                "MODEL ID SELECTION", 
                fontSize = 12.sp, 
                color = Cyan400, 
                fontWeight = FontWeight.Bold, 
                letterSpacing = 1.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Slate900, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                viewModel.aiProviderManager.getModelsForProvider(currentProvider).forEach { modelId ->
                    val isModelSelected = activeModel == modelId || (modelId == "custom" && activeModel != "meta-llama/llama-3.3-70b-instruct:free" && activeModel != "google/gemini-2.5-flash" && activeModel != "deepseek/deepseek-r1" && activeModel != "openai/gpt-4o-mini")
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isModelSelected) Slate800 else Color.Transparent, 
                                RoundedCornerShape(10.dp)
                            )
                            .border(
                                BorderStroke(1.dp, if (isModelSelected) Cyan400.copy(alpha = 0.5f) else Color.Transparent),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { viewModel.selectAiModel(currentProvider, modelId) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isModelSelected,
                            onClick = { viewModel.selectAiModel(currentProvider, modelId) },
                            colors = RadioButtonDefaults.colors(selectedColor = Cyan400, unselectedColor = Slate400)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (modelId == "custom") "Custom OpenRouter Model..." else modelId,
                            color = if (isModelSelected) Color.White else Slate300,
                            fontSize = 13.sp,
                            fontWeight = if (isModelSelected) FontWeight.Bold else FontWeight.Normal,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // If OpenRouter and custom, or custom selected
                if (currentProvider == AiProvider.OPENROUTER && 
                    (activeModel != "meta-llama/llama-3.3-70b-instruct:free" && 
                     activeModel != "google/gemini-2.5-flash" && 
                     activeModel != "deepseek/deepseek-r1" && 
                     activeModel != "openai/gpt-4o-mini")) {
                    Spacer(modifier = Modifier.height(4.dp))
                    var customInput by remember { mutableStateOf(activeModel) }
                    Column {
                        Text("Enter Custom OpenRouter Model ID:", color = Slate400, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customInput,
                                onValueChange = { customInput = it },
                                modifier = Modifier.weight(1f),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White, fontFamily = FontFamily.Monospace),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Cyan400,
                                    unfocusedBorderColor = Slate800,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                placeholder = { Text("e.g. deepseek/deepseek-r1", color = Slate400) },
                                singleLine = true
                            )
                            Button(
                                onClick = { viewModel.selectAiModel(AiProvider.OPENROUTER, customInput) },
                                colors = ButtonDefaults.buttonColors(containerColor = Cyan400)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "Save custom model", tint = Color.Black)
                            }
                        }
                    }
                }
            }
        }

        // Section: Key management List
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "SECURE API KEYCHAIN", 
                    fontSize = 12.sp, 
                    color = Cyan400, 
                    fontWeight = FontWeight.Bold, 
                    letterSpacing = 1.sp,
                    fontFamily = FontFamily.Monospace
                )
                if (!showAddKeyForm) {
                    TextButton(
                        onClick = { showAddKeyForm = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = Cyan400)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Key", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ADD KEY", fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Form: Add API Key inline
        if (showAddKeyForm) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate900, RoundedCornerShape(16.dp))
                        .border(BorderStroke(1.dp, Cyan400.copy(alpha = 0.3f)), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("ADD SECURE KEY TO VAULT", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                    
                    OutlinedTextField(
                        value = newKeyLabel,
                        onValueChange = { newKeyLabel = it },
                        label = { Text("Label / Tag (e.g., Primary Key)", color = Slate400) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Cyan400,
                            unfocusedBorderColor = Slate800,
                            focusedLabelColor = Cyan400
                        ),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = newKeyValue,
                        onValueChange = { newKeyValue = it },
                        label = { Text("API Key Value", color = Slate400) },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (newKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Cyan400,
                            unfocusedBorderColor = Slate800,
                            focusedLabelColor = Cyan400
                        ),
                        trailingIcon = {
                            IconButton(onClick = { newKeyVisible = !newKeyVisible }) {
                                Icon(
                                    imageVector = if (newKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle key text visibility",
                                    tint = Slate400
                                )
                            }
                        },
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                showAddKeyForm = false
                                newKeyLabel = ""
                                newKeyValue = ""
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = Slate400)
                        ) {
                            Text("CANCEL", fontFamily = FontFamily.Monospace)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (newKeyValue.isNotBlank()) {
                                    viewModel.addAiKey(currentProvider, newKeyValue, newKeyLabel)
                                    showAddKeyForm = false
                                    newKeyLabel = ""
                                    newKeyValue = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Cyan400, contentColor = Color.Black)
                        ) {
                            Text("SAVE KEY", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }

        if (activeKeysList.isEmpty() && !showAddKeyForm) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate900, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "No user-configured keys in vault.", 
                            color = Slate400, 
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Falling back to system developer secrets.", 
                            color = Cyan400.copy(alpha = 0.7f), 
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // Keys List
        items(activeKeysList) { key ->
            if (editingKeyId == key.id) {
                // Edit form inline
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate900, RoundedCornerShape(16.dp))
                        .border(BorderStroke(1.dp, Cyan400), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("EDIT SECURE KEY", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    
                    OutlinedTextField(
                        value = editingKeyLabel,
                        onValueChange = { editingKeyLabel = it },
                        label = { Text("Label", color = Slate400) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Cyan400,
                            unfocusedBorderColor = Slate800,
                            focusedLabelColor = Cyan400
                        ),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = editingKeyValue,
                        onValueChange = { editingKeyValue = it },
                        label = { Text("API Key Value (Leave blank to keep unchanged)", color = Slate400) },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (editingKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Cyan400,
                            unfocusedBorderColor = Slate800,
                            focusedLabelColor = Cyan400
                        ),
                        trailingIcon = {
                            IconButton(onClick = { editingKeyVisible = !editingKeyVisible }) {
                                Icon(
                                    imageVector = if (editingKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle visibility",
                                    tint = Slate400
                                )
                            }
                        },
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { editingKeyId = null },
                            colors = ButtonDefaults.textButtonColors(contentColor = Slate400)
                        ) {
                            Text("CANCEL", fontFamily = FontFamily.Monospace)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                viewModel.updateAiKey(currentProvider, key.id, editingKeyValue, key.isEnabled, editingKeyLabel)
                                editingKeyId = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Cyan400, contentColor = Color.Black)
                        ) {
                            Text("UPDATE", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            } else {
                // Normal view
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate900, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = key.label.uppercase(), 
                            color = if (key.isEnabled) Cyan400 else Slate400, 
                            fontSize = 10.sp, 
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (key.isEnabled) "••••••••••••" else "(Disabled Secure Key Node)", 
                            color = if (key.isEnabled) Slate300 else Slate400, 
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = key.isEnabled,
                            onCheckedChange = { viewModel.toggleAiKey(currentProvider, key.id) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = Cyan400,
                                uncheckedThumbColor = Slate400,
                                uncheckedTrackColor = Slate800
                            )
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = {
                                editingKeyId = key.id
                                editingKeyLabel = key.label
                                editingKeyValue = "******" // Indicate unchanged masking hint
                                editingKeyVisible = false
                            }
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Key", tint = Slate300, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.removeAiKey(currentProvider, key.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete key", tint = Slate400, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Section: Secure Tavily Keychain (Only visible if TAVILY is chosen as Search Provider)
        if (searchProvider == com.example.domain.SearchProvider.TAVILY) {
            item {
                val activeKeysCount = tavilyKeysList.count { it.isEnabled }
                val isFallbackMode = activeKeysCount == 0

                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate900.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .border(
                            BorderStroke(
                                1.dp, 
                                if (isFallbackMode) Color(0xFFEA580C).copy(alpha = 0.4f) else Cyan400.copy(alpha = 0.2f)
                            ), 
                            RoundedCornerShape(12.dp)
                        )
                        .padding(14.dp)
                ) {
                    Text(
                        "TAVILY CONTEXT TELEMETRY DIAGNOSTICS",
                        color = if (isFallbackMode) Color(0xFFF97316) else Cyan400,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Active Search Engine Provider:", color = Slate400, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text("TAVILY RETRIEVAL", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Enabled Tavily API Keys in Keychain:", color = Slate400, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text("$activeKeysCount", color = if (isFallbackMode) Color(0xFFEF4444) else Color(0xFF22C55E), fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Current Search Routing Status:", color = Slate400, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text(
                            text = if (isFallbackMode) "Fallback to Legacy Search" else "Tavily Active",
                            color = if (isFallbackMode) Color(0xFFF97316) else Color(0xFF22C55E),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "SECURE TAVILY KEYCHAIN", 
                        fontSize = 12.sp, 
                        color = Cyan400, 
                        fontWeight = FontWeight.Bold, 
                        letterSpacing = 1.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    if (!showAddTavilyKeyForm) {
                        TextButton(
                            onClick = { showAddTavilyKeyForm = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = Cyan400)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Tavily Key", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ADD TAVILY KEY", fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            
            if (showAddTavilyKeyForm) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Slate900, RoundedCornerShape(16.dp))
                            .border(BorderStroke(1.dp, Cyan400.copy(alpha = 0.3f)), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("ADD SECURE TAVILY KEY", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                        
                        OutlinedTextField(
                            value = newTavilyKeyLabel,
                            onValueChange = { newTavilyKeyLabel = it },
                            label = { Text("Label (e.g., Key #1)", color = Slate400) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Cyan400,
                                unfocusedBorderColor = Slate800,
                                focusedLabelColor = Cyan400,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = newTavilyKeyValue,
                            onValueChange = { newTavilyKeyValue = it },
                            label = { Text("Tavily API Key (tvly-...)", color = Slate400) },
                            modifier = Modifier.fillMaxWidth(),
                            visualTransformation = if (newTavilyKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Cyan400,
                                unfocusedBorderColor = Slate800,
                                focusedLabelColor = Cyan400,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            trailingIcon = {
                                IconButton(onClick = { newTavilyKeyVisible = !newTavilyKeyVisible }) {
                                    Icon(
                                        imageVector = if (newTavilyKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle visibility",
                                        tint = Slate400
                                    )
                                }
                            },
                            singleLine = true
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    showAddTavilyKeyForm = false
                                    newTavilyKeyLabel = ""
                                    newTavilyKeyValue = ""
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = Slate400)
                            ) {
                                Text("CANCEL", fontFamily = FontFamily.Monospace)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (newTavilyKeyValue.isNotBlank()) {
                                        viewModel.addTavilyKey(newTavilyKeyValue, newTavilyKeyLabel)
                                        showAddTavilyKeyForm = false
                                        newTavilyKeyLabel = ""
                                        newTavilyKeyValue = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Cyan400, contentColor = Color.Black)
                            ) {
                                Text("SAVE TAVILY KEY", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
            
            if (tavilyKeysList.isEmpty() && !showAddTavilyKeyForm) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Slate900, RoundedCornerShape(16.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "No secure Tavily keys configured.", 
                                color = Slate400, 
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Will automatically fallback to Legacy Search, Sir.", 
                                color = Cyan400.copy(alpha = 0.7f), 
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
            
            items(tavilyKeysList) { key ->
                if (editingTavilyKeyId == key.id) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Slate900, RoundedCornerShape(16.dp))
                            .border(BorderStroke(1.dp, Cyan400), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("EDIT TAVILY KEY", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        
                        OutlinedTextField(
                            value = editingTavilyKeyLabel,
                            onValueChange = { editingTavilyKeyLabel = it },
                            label = { Text("Label", color = Slate400) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Cyan400,
                                unfocusedBorderColor = Slate800,
                                focusedLabelColor = Cyan400,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = editingTavilyKeyValue,
                            onValueChange = { editingTavilyKeyValue = it },
                            label = { Text("Tavily API Key (Leave blank to keep unchanged)", color = Slate400) },
                            modifier = Modifier.fillMaxWidth(),
                            visualTransformation = if (editingTavilyKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Cyan400,
                                unfocusedBorderColor = Slate800,
                                focusedLabelColor = Cyan400,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            trailingIcon = {
                                IconButton(onClick = { editingTavilyKeyVisible = !editingTavilyKeyVisible }) {
                                    Icon(
                                        imageVector = if (editingTavilyKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle visibility",
                                        tint = Slate400
                                    )
                                }
                            },
                            singleLine = true
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { editingTavilyKeyId = null },
                                colors = ButtonDefaults.textButtonColors(contentColor = Slate400)
                            ) {
                                Text("CANCEL", fontFamily = FontFamily.Monospace)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    viewModel.updateTavilyKey(key.id, editingTavilyKeyValue, key.isEnabled, editingTavilyKeyLabel)
                                    editingTavilyKeyId = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Cyan400, contentColor = Color.Black)
                            ) {
                                Text("UPDATE", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Slate900, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = key.label.uppercase(), 
                                color = if (key.isEnabled) Cyan400 else Slate400, 
                                fontSize = 10.sp, 
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (key.isEnabled) "••••••••••••" else "(Disabled Secure Key)", 
                                color = if (key.isEnabled) Slate300 else Slate400, 
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            
                            val testStatus = tavilyTestStatuses[key.id]
                            if (testStatus != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                val color = when (testStatus) {
                                    "Valid" -> Color.Green
                                    "Invalid" -> Color.Red
                                    "Rate Limited" -> Color.Yellow
                                    "Testing..." -> Cyan400
                                    else -> Color.Red
                                }
                                Text("Verify Status: $testStatus", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = { viewModel.testTavilyKey(key.id, key.getPlaintext()) },
                                colors = ButtonDefaults.buttonColors(containerColor = Slate800, contentColor = Cyan400),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("TEST", fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Switch(
                                checked = key.isEnabled,
                                onCheckedChange = { viewModel.toggleTavilyKey(key.id) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.Black,
                                    checkedTrackColor = Cyan400,
                                    uncheckedThumbColor = Slate400,
                                    uncheckedTrackColor = Slate800
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = {
                                    editingTavilyKeyId = key.id
                                    editingTavilyKeyLabel = key.label
                                    editingTavilyKeyValue = "******"
                                    editingTavilyKeyVisible = false
                                }
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Key", tint = Slate300, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.removeTavilyKey(key.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete key", tint = Slate400, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProviderBadgeItem(
    provider: AiProvider,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Slate900, RoundedCornerShape(12.dp))
            .border(
                BorderStroke(
                    1.dp, 
                    if (isSelected) Cyan400 else Slate800
                ),
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = when (provider) {
                    AiProvider.GROQ -> Icons.Default.Dns
                    AiProvider.GEMINI -> Icons.Default.AutoAwesome
                    AiProvider.OPENROUTER -> Icons.Default.Hub
                },
                contentDescription = provider.name,
                tint = if (isSelected) Cyan400 else Slate400,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = provider.name,
                color = if (isSelected) Color.White else Slate400,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun MemoriesSettings(
    memories: List<com.example.data.local.MemoryEntity>,
    viewModel: JarvisViewModel
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All Categories") }
    val categories = listOf("All Categories", "Preferences", "Personal Information", "Schedule", "Favorites", "Custom")
    
    var showAddForm by remember { mutableStateOf(false) }
    var addContent by remember { mutableStateOf("") }
    var addCategory by remember { mutableStateOf("Fact") }

    val filteredMemories = memories.filter {
        (selectedCategory == "All Categories" || it.category.equals(selectedCategory, ignoreCase = true)) &&
        (searchQuery.isBlank() || 
         it.content.contains(searchQuery, ignoreCase = true))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "CORTICAL MEMORY NODE", 
                    fontSize = 12.sp, 
                    color = Cyan400, 
                    fontWeight = FontWeight.Bold, 
                    letterSpacing = 1.sp,
                    fontFamily = FontFamily.Monospace
                )
                if (!showAddForm) {
                    TextButton(
                        onClick = { showAddForm = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = Cyan400)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Memory", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ADD MEMORY", fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        if (showAddForm) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate900, RoundedCornerShape(16.dp))
                        .border(BorderStroke(1.dp, Cyan400.copy(alpha = 0.3f)), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("ADD MANUAL MEMORY", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                    
                    OutlinedTextField(
                        value = addContent,
                        onValueChange = { addContent = it },
                        label = { Text("Memory Fact", color = Slate400) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Cyan400,
                            unfocusedBorderColor = Slate800,
                            focusedLabelColor = Cyan400,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )

                    OutlinedTextField(
                        value = addCategory,
                        onValueChange = { addCategory = it },
                        label = { Text("Category", color = Slate400) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Cyan400,
                            unfocusedBorderColor = Slate800,
                            focusedLabelColor = Cyan400,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                showAddForm = false
                                addContent = ""
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = Slate400)
                        ) {
                            Text("CANCEL", fontFamily = FontFamily.Monospace)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (addContent.isNotBlank()) {
                                    viewModel.addMemory(addContent, addCategory)
                                    showAddForm = false
                                    addContent = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Cyan400, contentColor = Color.Black)
                        ) {
                            Text("SAVE", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search memories...", color = Slate400) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = Slate400) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Cyan400,
                    unfocusedBorderColor = Slate800,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                singleLine = true
            )
        }

        items(filteredMemories) { memory ->
            MemoryItemRow(
                memory = memory,
                onDelete = { viewModel.deleteMemory(memory.id) },
                onUpdate = { content, category ->
                    viewModel.updateMemory(memory.copy(
                        content = content,
                        category = category,
                        updatedAt = System.currentTimeMillis()
                    ))
                }
            )
        }
        
        if (filteredMemories.isEmpty()) {
            item {
                Text(
                    "No memories found matching criteria.", 
                    color = Slate400, 
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        }
    }
}

@Composable
fun MemoryItemRow(
    memory: com.example.data.local.MemoryEntity,
    onDelete: () -> Unit,
    onUpdate: (String, String) -> Unit
) {
    var isEditing by remember { mutableStateOf(false) }
    var editContent by remember { mutableStateOf(memory.content) }
    var editCategory by remember { mutableStateOf(memory.category) }
    
    val dateFormatter = remember { java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()) }

    if (isEditing) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Slate900, RoundedCornerShape(16.dp))
                .border(BorderStroke(1.dp, Cyan400), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("EDIT MEMORY", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            
            OutlinedTextField(
                value = editContent,
                onValueChange = { editContent = it },
                label = { Text("Memory Fact", color = Slate400) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Cyan400,
                    unfocusedBorderColor = Slate800,
                    focusedLabelColor = Cyan400,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { isEditing = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = Slate400)
                ) {
                    Text("CANCEL", fontFamily = FontFamily.Monospace)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onUpdate(editContent, editCategory)
                        isEditing = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Cyan400, contentColor = Color.Black)
                ) {
                    Text("SAVE", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Slate900, RoundedCornerShape(16.dp))
                .clickable { isEditing = true }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("• ${memory.content}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Normal)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Added: ${dateFormatter.format(java.util.Date(memory.createdAt))}", color = Slate400, fontSize = 10.sp)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete Memory", tint = Slate400)
            }
        }
    }
}
