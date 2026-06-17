package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.JarvisDatabase
import com.example.data.remote.Message
import com.example.domain.ChatRepository
import com.example.domain.GroqRepository
import com.example.domain.MemoryRepository
import com.example.domain.AiProvider
import com.example.domain.AiProviderManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val database = JarvisDatabase.getDatabase(application)
    private val memoryRepo = MemoryRepository(database.memoryDao())
    private val chatRepo = ChatRepository(database.chatDao())
    private val groqRepo = GroqRepository(application)

    data class CentralBrainResult(
        val category: String,
        val confidence: Double,
        val extractedPayload: String? = null,
        val deviceAction: String? = null,
        val hour: Int? = null,
        val minute: Int? = null,
        val label: String? = null,
        val clarificationQuestion: String? = null
    )

    private var pendingAction: CentralBrainResult? = null

    private fun isConfirmation(userInput: String): Boolean {
        val normalized = userInput.lowercase().trim()
        val confirmationPhrases = listOf(
            "yes", "do it", "correct", "that's right", "proceed", "okay", "sure", "ok", 
            "go ahead", "yeah", "yep", "yup", "indeed", "absolutely", "confirm", "right"
        )
        for (phrase in confirmationPhrases) {
            if (normalized == phrase || normalized.startsWith("$phrase ") || normalized.endsWith(" $phrase") || normalized.contains(" $phrase ")) {
                return true
            }
        }
        if (normalized.contains("yes") || normalized.contains("correct") || normalized.contains("proceed") || normalized.contains("do it")) {
             return true
        }
        return false
    }

    private fun isCancellation(userInput: String): Boolean {
        val normalized = userInput.lowercase().trim()
        val cancellationPhrases = listOf(
            "no", "cancel", "nevermind", "stop", "dont", "do not", "never mind", "reject"
        )
        for (phrase in cancellationPhrases) {
            if (normalized == phrase || normalized.contains("no ") || normalized.contains(" cancel") || normalized.contains("stop")) {
                return true
            }
        }
        return false
    }

    private suspend fun parseAlarmWithLLM(input: String): Triple<Int, Int, String>? {
        try {
            val prompt = """
                Analyze the user's vocal query asking to set an alarm and extract the 24-hour hour and minute, and the alarm label/message.
                User Query: "$input"
                
                Return ONLY a valid JSON object in this format (no markdown, no other text):
                {
                  "hour": 20,
                  "minute": 0,
                  "label": "Jarvis Alarm"
                }
                Do not include any conversational text.
                If the time contains "twenty" in the context of setting an alarm in the evening, hour should be 20 and minute 0. "8 PM" or "8 tonight" is hour 20, minute 0. "8 in the morning" is hour 8, minute 0.
            """.trimIndent()
            val response = groqRepo.sendChatV1(
                model = "llama-3.1-8b-instant",
                messages = listOf(Message(role = "user", content = prompt)),
                systemPrompt = "You are a precise JSON extractor."
            ).trim()
            
            val hourRegex = Regex("""["']hour["']\s*:\s*([^,}\s]+)""", RegexOption.IGNORE_CASE)
            val minuteRegex = Regex("""["']minute["']\s*:\s*([^,}\s]+)""", RegexOption.IGNORE_CASE)
            val labelRegex = Regex("""["']label["']\s*:\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            
            val hMatch = hourRegex.find(response)
            val mMatch = minuteRegex.find(response)
            val lMatch = labelRegex.find(response)
            
            if (hMatch != null && mMatch != null) {
                val h = hMatch.groupValues[1].trim().toIntOrNull() ?: -1
                val m = mMatch.groupValues[1].trim().toIntOrNull() ?: 0
                val label = lMatch?.groupValues?.get(1)?.trim() ?: "Jarvis Alarm"
                if (h in 0..23 && m in 0..59) {
                    return Triple(h, m, label)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("JarvisRouter", "Failed to parse alarm with LLM: ${e.message}", e)
        }
        return null
    }

    val aiProviderManager = AiProviderManager(application)

    // AI Provider Management States
    val selectedProviderState = MutableStateFlow(aiProviderManager.getSelectedProvider())
    val selectedModelGroqState = MutableStateFlow(aiProviderManager.getSelectedModel(AiProvider.GROQ))
    val selectedModelGeminiState = MutableStateFlow(aiProviderManager.getSelectedModel(AiProvider.GEMINI))
    val selectedModelOpenRouterState = MutableStateFlow(aiProviderManager.getSelectedModel(AiProvider.OPENROUTER))

    val groqKeysState = MutableStateFlow(aiProviderManager.getApiKeys(AiProvider.GROQ))
    val geminiKeysState = MutableStateFlow(aiProviderManager.getApiKeys(AiProvider.GEMINI))
    val openRouterKeysState = MutableStateFlow(aiProviderManager.getApiKeys(AiProvider.OPENROUTER))

    fun refreshAiProviderStates() {
        selectedProviderState.value = aiProviderManager.getSelectedProvider()
        selectedModelGroqState.value = aiProviderManager.getSelectedModel(AiProvider.GROQ)
        selectedModelGeminiState.value = aiProviderManager.getSelectedModel(AiProvider.GEMINI)
        selectedModelOpenRouterState.value = aiProviderManager.getSelectedModel(AiProvider.OPENROUTER)

        groqKeysState.value = aiProviderManager.getApiKeys(AiProvider.GROQ)
        geminiKeysState.value = aiProviderManager.getApiKeys(AiProvider.GEMINI)
        openRouterKeysState.value = aiProviderManager.getApiKeys(AiProvider.OPENROUTER)
    }

    fun selectAiProvider(provider: AiProvider) {
        aiProviderManager.setSelectedProvider(provider)
        refreshAiProviderStates()
    }

    fun selectAiModel(provider: AiProvider, model: String) {
        aiProviderManager.setSelectedModel(provider, model)
        refreshAiProviderStates()
    }

    fun addAiKey(provider: AiProvider, keyText: String, label: String = "") {
        aiProviderManager.addApiKey(provider, keyText, label)
        refreshAiProviderStates()
    }

    fun updateAiKey(provider: AiProvider, keyId: String, keyText: String, isEnabled: Boolean, label: String) {
        aiProviderManager.updateApiKey(provider, keyId, keyText, isEnabled, label)
        refreshAiProviderStates()
    }

    fun removeAiKey(provider: AiProvider, keyId: String) {
        aiProviderManager.removeApiKey(provider, keyId)
        refreshAiProviderStates()
    }

    fun toggleAiKey(provider: AiProvider, keyId: String) {
        aiProviderManager.toggleApiKey(provider, keyId)
        refreshAiProviderStates()
    }

    // --- Search Provider & System Preference States ---
    val selectedSearchProviderState = MutableStateFlow(aiProviderManager.getSelectedSearchProvider())
    val tavilyKeysState = MutableStateFlow(aiProviderManager.getTavilyKeys())
    val preferredLanguageState = MutableStateFlow(aiProviderManager.getPreferredLanguage())
    val autoSpeakState = MutableStateFlow(aiProviderManager.getAutoSpeak())
    val voiceNameState = MutableStateFlow(aiProviderManager.getVoiceName())

    private val _tavilyKeyTestStatus = MutableStateFlow<Map<String, String>>(emptyMap())
    val tavilyKeyTestStatus = _tavilyKeyTestStatus.asStateFlow()

    fun refreshSearchAndPreferencesStates() {
        selectedSearchProviderState.value = aiProviderManager.getSelectedSearchProvider()
        tavilyKeysState.value = aiProviderManager.getTavilyKeys()
        preferredLanguageState.value = aiProviderManager.getPreferredLanguage()
        autoSpeakState.value = aiProviderManager.getAutoSpeak()
        voiceNameState.value = aiProviderManager.getVoiceName()
    }

    fun selectSearchProvider(provider: com.example.domain.SearchProvider) {
        aiProviderManager.setSelectedSearchProvider(provider)
        refreshSearchAndPreferencesStates()
    }

    fun addTavilyKey(keyText: String, label: String = "") {
        aiProviderManager.addTavilyKey(keyText, label)
        refreshSearchAndPreferencesStates()
    }

    fun updateTavilyKey(keyId: String, keyText: String, isEnabled: Boolean, label: String) {
        aiProviderManager.updateTavilyKey(keyId, keyText, isEnabled, label)
        refreshSearchAndPreferencesStates()
    }

    fun removeTavilyKey(keyId: String) {
        aiProviderManager.removeTavilyKey(keyId)
        refreshSearchAndPreferencesStates()
    }

    fun toggleTavilyKey(keyId: String) {
        aiProviderManager.toggleTavilyKey(keyId)
        refreshSearchAndPreferencesStates()
    }

    fun setPreferredLanguage(lang: String) {
        aiProviderManager.setPreferredLanguage(lang)
        refreshSearchAndPreferencesStates()
    }

    fun setAutoSpeak(enabled: Boolean) {
        aiProviderManager.setAutoSpeak(enabled)
        refreshSearchAndPreferencesStates()
    }

    fun setVoiceName(name: String) {
        aiProviderManager.setVoiceName(name)
        refreshSearchAndPreferencesStates()
    }

    fun testTavilyKey(keyId: String, keyVal: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _tavilyKeyTestStatus.value = _tavilyKeyTestStatus.value + (keyId to "Testing...")
            val result = com.example.domain.SearchExecutor.testTavilyKeyDirect(keyVal)
            _tavilyKeyTestStatus.value = _tavilyKeyTestStatus.value + (keyId to result)
        }
    }

    private val _currentSessionId = MutableStateFlow<String?>(null)
    val currentSessionId: StateFlow<String?> = _currentSessionId.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening = _isListening.asStateFlow()

    private val _systemStatus = MutableStateFlow("SYSTEM ONLINE • ALL UNITS NOMINAL")
    val systemStatus = _systemStatus.asStateFlow()

    val lastSearchEngineUsed = com.example.domain.SearchExecutor.lastSearchEngineUsed.asStateFlow()
    val lastTavilyFallbackOccurred = com.example.domain.SearchExecutor.lastTavilyFallbackOccurred.asStateFlow()
    val lastSearchProviderSelected = com.example.domain.SearchExecutor.lastSearchProviderSelected.asStateFlow()
    val lastTavilyRequestStatus = com.example.domain.SearchExecutor.lastTavilyRequestStatus.asStateFlow()
    val lastTavilyHttpCode = com.example.domain.SearchExecutor.lastTavilyHttpCode.asStateFlow()
    val lastAnswerSource = com.example.domain.SearchExecutor.lastAnswerSource.asStateFlow()
    val lastFallbackTriggered = com.example.domain.SearchExecutor.lastFallbackTriggered.asStateFlow()

    private val _speechText = MutableStateFlow<String?>("Awaiting vocal core activation, Sir.")
    val speechText = _speechText.asStateFlow()

    private val _isDefaultAssistantState = MutableStateFlow(false)
    val isDefaultAssistantState = _isDefaultAssistantState.asStateFlow()

    private val _autoListenTrigger = MutableStateFlow(false)
    val autoListenTrigger = _autoListenTrigger.asStateFlow()

    private val _isStandbyServiceRunning = MutableStateFlow(false)
    val isStandbyServiceRunning = _isStandbyServiceRunning.asStateFlow()

    val memories: StateFlow<List<com.example.data.local.MemoryEntity>> = 
        memoryRepo.allMemories.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun deleteMemory(id: Int) {
        viewModelScope.launch {
            database.memoryDao().deleteMemoryById(id)
        }
    }

    fun addMemory(content: String, category: String) {
        viewModelScope.launch {
            memoryRepo.insertMemory(content, category)
        }
    }

    fun updateMemory(memory: com.example.data.local.MemoryEntity) {
        viewModelScope.launch {
            memoryRepo.updateMemory(memory)
        }
    }

    init {
        viewModelScope.launch {
            // Check for existing sessions or create new
            chatRepo.allSessions.collect { sessions ->
                if (_currentSessionId.value == null && sessions.isNotEmpty()) {
                    _currentSessionId.value = sessions.first().id
                }
            }
        }
        checkDefaultAssistant()
    }

    fun checkDefaultAssistant() {
        try {
            val setting = android.provider.Settings.Secure.getString(
                getApplication<Application>().contentResolver,
                "assistant"
            )
            if (setting != null) {
                val cn = android.content.ComponentName.unflattenFromString(setting)
                _isDefaultAssistantState.value = cn != null && cn.packageName == getApplication<Application>().packageName
            } else {
                _isDefaultAssistantState.value = false
            }
        } catch (e: Exception) {
            _isDefaultAssistantState.value = false
        }
    }

    fun triggerAutoListen() {
        _autoListenTrigger.value = true
    }

    fun consumeAutoListen() {
        _autoListenTrigger.value = false
    }

    fun setStandbyServiceEnabled(enabled: Boolean) {
        _isStandbyServiceRunning.value = enabled
        if (enabled) {
            com.example.voice.JarvisForegroundService.startService(getApplication())
        } else {
            com.example.voice.JarvisForegroundService.stopService(getApplication())
        }
    }

    fun startNewSession() {
        viewModelScope.launch {
            val id = chatRepo.createNewSession("New Chat")
            _currentSessionId.value = id
        }
    }

    fun processUserInput(input: String) {
        viewModelScope.launch {
            var sessionId = _currentSessionId.value
            if (sessionId == null) {
                sessionId = chatRepo.createNewSession("Session ${System.currentTimeMillis()}")
                _currentSessionId.value = sessionId
            }

            if (pendingAction != null) {
                if (isCancellation(input)) {
                    pendingAction = null
                    val responseMsg = "No problem, Sir. I have cancelled the pending action."
                    chatRepo.addMessage(sessionId, "assistant", responseMsg)
                    _speechText.value = responseMsg
                    _systemStatus.value = "AWAITING INPUT"
                    onSpeakRequested(responseMsg)
                    return@launch
                } else if (isConfirmation(input)) {
                    val action = pendingAction!!
                    pendingAction = null // clear
                    
                    _systemStatus.value = "EXECUTING PENDING ACTION..."
                    
                    if (action.category == "ALARM_CREATION") {
                        val hour = action.hour ?: -1
                        val minute = action.minute ?: 0
                        val label = action.label ?: "Jarvis Alarm"
                        
                        val classification = com.example.action.ClassificationResult(
                            category = com.example.action.CommandCategory.LOCAL_ANDROID_ACTION,
                            detectedCommand = "create alarm for $hour:$minute with label $label",
                            actionType = com.example.action.LocalActionType.CREATE_ALARM,
                            extractedPayload = "$hour:$minute",
                            secondaryPayload = label
                        )
                        
                        val result = com.example.action.ActionExecutor.executeLocalAction(getApplication(), classification)
                        chatRepo.addMessage(sessionId, "assistant", result.message)
                        _speechText.value = result.message
                        _systemStatus.value = "AWAITING INPUT"
                        onSpeakRequested(result.message)
                        return@launch
                    }
                    // For now, if we confirm other pending actions, we can expand our handling here.
                    // But we'll route it back through the execution block below safely or execute immediately.
                } else {
                    // It's not a confirmation or cancellation. Clear it to allow standard handling.
                    pendingAction = null
                }
            }

            // Get previous conversation history to resolve conversational follow-up questions
            val previousHistory = chatRepo.getMessagesSync(sessionId)
            var resolvedQuery = input

            val recentHistory = previousHistory.takeLast(6)
            if (recentHistory.isNotEmpty()) {
                try {
                    _systemStatus.value = "RESOLVING CONTEXT..."
                    val historyListString = recentHistory.joinToString("\n") { 
                        val sender = if (it.role == "user") "User" else "Assistant"
                        "$sender: ${it.content}"
                    }
                    val rephrasePrompt = """
                        You are an expert AI context resolver. Analyze the previous conversation history and the latest user query.
                        If the latest query is a follow-up or contains references/pronouns indicating it's about the previous topic (like "it", "they", "he", "she", "the match", "the weather", "who won", "what was the score", "when is it", "what time is it"), rewrite it into a complete, self-contained, descriptive query incorporating necessary details from the history (like team names, dates, events, or main subject).
                        If the latest query is already complete, or represents a shift to a new topic, return the latest query as-is.
                        
                        Response format: Return ONLY the final rewritten query. Do not add any explanations, polite greetings, bullet points, markdown formatting, quotes, or introduction.
                        
                        Conversation History:
                        $historyListString
                        
                        Latest User Query: "$input"
                    """.trimIndent()

                    val rephraseResponse = groqRepo.sendChatV1(
                        model = "llama-3.1-8b-instant",
                        messages = listOf(Message(role = "user", content = rephrasePrompt)),
                        systemPrompt = "You are a precise query rewriter. Return only the final rewritten query."
                    ).trim().removeSurrounding("\"").removeSurrounding("'")
                    
                    if (rephraseResponse.isNotBlank()) {
                        resolvedQuery = rephraseResponse
                        android.util.Log.d("JarvisRouter", "Original query: '$input' -> Resolved query: '$resolvedQuery'")
                    }
                } catch (e: Exception) {
                    android.util.Log.e("JarvisRouter", "Failed to rephrase query: ${e.message}", e)
                }
            }

            // Legacy alarm parsing removed to delegate to Central AI Brain.

            // Save user msg (save original input to maintain natural-looking user chat history UI)
            chatRepo.addMessage(sessionId, "user", input)
            _speechText.value = "You: $input"
            
            val localClassification = com.example.action.ActionExecutor.classifyCommand(input)
            
            _systemStatus.value = "CLASSIFYING INTENT..."
            
            // 1. Central AI Brain Intent router & classification step
            val classificationPrompt = """
                Classify the user intent and extract parameters for Jarvis.
                
                INTENT CATEGORIES:
                - USER_FACT: The user stating a direct fact about themselves (e.g., "I live in Kumira", "My name is Farhan").
                - USER_PREFERENCE: The user stating something they like or prefer (e.g., "My favorite movie is 96").
                - USER_HABIT: The user stating a routine (e.g., "I usually wake up at 7 AM").
                - USER_GOAL: The user stating what they want to achieve (e.g., "I want to become a software engineer").
                - QUESTION: General questions, curiosity.
                - SEARCH_REQUEST: Requests for live data like current weather, live scores, current stock prices, news.
                - TUTORIAL_REQUEST: Explicit requests for instructions like "how to draw", "how to solve".
                - INFORMATION_REQUEST: Explicit requests for facts about the world (e.g. "Tell me about Cristiano Ronaldo").
                - COMMAND: Telling you to do something.
                - DATABASE_MEMORY_DUMP: User explicitly asking you to "list all memories", "show everything you remember", or "dump memory logs".
                - DEVICE_CONTROL: Commands to turn on/off flashlight, change volume, change brightness, silent mode.
                - ALARM_CREATION: Requests to set an alarm or "wake me up at".
                - MUSIC_PLAYBACK: Requests to play a specific song or music.
                - APP_LAUNCH: Requests to open a specific application (e.g. YouTube, WhatsApp).
                - TASK_EXECUTION: Other specific phone tasks (create note, timer, reminder).
                - GENERAL_CONVERSATION: Greetings, jokes, casual chatting.
                
                CONFIDENCE & CLARIFICATION:
                Determine your confidence in the user's intent. If confidence is >0.8, action is clear.
                If confidence is <=0.8 (e.g., "set alarm for twenty" where AM/PM is ambiguous), provide a "clarificationQuestion" (e.g., "Do you mean 8 PM?").

                PAYLOAD RULES:
                - For DEVICE_CONTROL, provide `deviceAction` (e.g., FLASHLIGHT_ON, FLASHLIGHT_OFF, VOLUME_UP, VOLUME_DOWN, SET_VOLUME, SILENT_MODE, RINGER_NORMAL).
                - For ALARM_CREATION, provide exactly `hour` (24-hr format) and `minute`. Provide `label`.
                - For MUSIC_PLAYBACK or APP_LAUNCH, provide `extractedPayload` with the name of the song or app.
                
                Respond ONLY with a valid JSON object in this format (no conversational filler, no markdown wrappers):
                {
                  "category": "CATEGORY",
                  "confidence": 0.9,
                  "extractedPayload": "PAYLOAD_OR_NULL",
                  "clarificationQuestion": "QUESTION_OR_NULL",
                  "deviceAction": "ACTION_OR_NULL",
                  "hour": 20,
                  "minute": 0,
                  "label": "LABEL_OR_NULL"
                }

                User Query: "$resolvedQuery"
            """.trimIndent()

            var detectedCategory = "GENERAL_CONVERSATION"
            var confidence = 1.0
            var extractedPayload: String? = null
            var clarificationQuestion: String? = null
            var deviceAction: String? = null
            var parsedHour: Int? = null
            var parsedMinute: Int? = null
            var parsedLabel: String? = null
            var needSearchConfidence = 0.0

            try {
                val classifyResponse = groqRepo.sendChatV1(
                    model = "llama-3.1-8b-instant",
                    messages = listOf(Message(role = "user", content = classificationPrompt)),
                    systemPrompt = "You are the Jarvis Central AI Brain. Respond with pure JSON only."
                )
                android.util.Log.d("JarvisRouter", "Central Brain response: ${classifyResponse.trim()}")
                
                var jsonStr = classifyResponse.trim()
                if (jsonStr.startsWith("```json", ignoreCase = true)) jsonStr = jsonStr.substring(7)
                if (jsonStr.startsWith("```")) jsonStr = jsonStr.substring(3)
                if (jsonStr.endsWith("```")) jsonStr = jsonStr.substring(0, jsonStr.length - 3)
                
                val json = org.json.JSONObject(jsonStr.trim())
                detectedCategory = json.optString("category", "GENERAL_CONVERSATION").uppercase()
                confidence = json.optDouble("confidence", 1.0)
                extractedPayload = json.optString("extractedPayload", "null").takeIf { it != "null" && it.isNotBlank() }
                clarificationQuestion = json.optString("clarificationQuestion", "null").takeIf { it != "null" && it.isNotBlank() }
                deviceAction = json.optString("deviceAction", "null").takeIf { it != "null" && it.isNotBlank() }
                if (json.has("hour") && !json.isNull("hour")) parsedHour = json.optInt("hour")
                if (json.has("minute") && !json.isNull("minute")) parsedMinute = json.optInt("minute")
                parsedLabel = json.optString("label", "null").takeIf { it != "null" && it.isNotBlank() }

                if (detectedCategory == "SEARCH_REQUEST" || detectedCategory == "REAL_TIME_SEARCH") {
                    needSearchConfidence = 1.0
                }
                
            } catch (e: Exception) {
                android.util.Log.e("JarvisRouter", "Central Brain parsing failed: ${e.message}", e)
            }

            android.util.Log.d("JarvisRouter", "Brain Output -> Category: $detectedCategory, Confidence: $confidence")

            // Confidence check / Pending Action handling
            if (confidence < 0.8 && clarificationQuestion != null) {
                pendingAction = CentralBrainResult(
                    category = detectedCategory,
                    confidence = confidence,
                    extractedPayload = extractedPayload,
                    deviceAction = deviceAction,
                    hour = parsedHour,
                    minute = parsedMinute,
                    label = parsedLabel,
                    clarificationQuestion = clarificationQuestion
                )
                
                chatRepo.addMessage(sessionId, "assistant", clarificationQuestion!!)
                _speechText.value = clarificationQuestion
                _systemStatus.value = "AWAITING INPUT"
                onSpeakRequested(clarificationQuestion!!)
                return@launch
            }

            // 2. Map local commands as a safeguard
            // localClassification is already classified at the top
            
            // Direct Diagnostics command check
            if (localClassification.category == com.example.action.CommandCategory.DIAGNOSTICS) {
                val response = com.example.action.ActionExecutor.generateDiagnosticReport(getApplication())
                chatRepo.addMessage(sessionId, "assistant", response)
                _speechText.value = response
                _systemStatus.value = "AWAITING INPUT"
                onSpeakRequested("Diagnostic systems check completed, Sir. I have formatted the results on the telemetry panel.")
                return@launch
            }
            
            // Direct Capabilities report check
            if (localClassification.category == com.example.action.CommandCategory.CAPABILITY_REPORT) {
                val response = com.example.action.ActionExecutor.generateCapabilityReport(getApplication())
                chatRepo.addMessage(sessionId, "assistant", response)
                _speechText.value = response
                _systemStatus.value = "AWAITING INPUT"
                onSpeakRequested("Capability report generated successfully, Sir. Displaying interfaces on the console.")
                return@launch
            }

            // 3. Central mapped Android Actions
            var finalClassification: com.example.action.ClassificationResult? = null

            when (detectedCategory) {
                "DEVICE_CONTROL", "TASK_EXECUTION" -> {
                    if (deviceAction != null) {
                        try {
                            val actionValue = com.example.action.LocalActionType.valueOf(deviceAction)
                            finalClassification = com.example.action.ClassificationResult(
                                category = com.example.action.CommandCategory.LOCAL_ANDROID_ACTION,
                                detectedCommand = input,
                                actionType = actionValue,
                                extractedPayload = extractedPayload
                            )
                        } catch (ex: Exception) {
                            android.util.Log.e("JarvisRouter", "Invalid LLM deviceAction enum: $deviceAction", ex)
                        }
                    }
                }
                "ALARM_CREATION" -> {
                    val hour = parsedHour ?: -1
                    val minute = parsedMinute ?: 0
                    val label = parsedLabel ?: "Jarvis Alarm"
                    finalClassification = com.example.action.ClassificationResult(
                        category = com.example.action.CommandCategory.LOCAL_ANDROID_ACTION,
                        detectedCommand = "create alarm for $hour:$minute with label $label",
                        actionType = com.example.action.LocalActionType.CREATE_ALARM,
                        extractedPayload = "$hour:$minute",
                        secondaryPayload = label
                    )
                }
                "MUSIC_PLAYBACK" -> {
                    finalClassification = com.example.action.ClassificationResult(
                        category = com.example.action.CommandCategory.MEDIA_CONTROL,
                        detectedCommand = input,
                        actionType = com.example.action.LocalActionType.PLAY_MUSIC,
                        extractedPayload = extractedPayload ?: ""
                    )
                }
                "APP_LAUNCH" -> {
                    finalClassification = com.example.action.ClassificationResult(
                        category = com.example.action.CommandCategory.LOCAL_ANDROID_ACTION,
                        detectedCommand = input,
                        actionType = com.example.action.LocalActionType.OPEN_APP,
                        extractedPayload = extractedPayload ?: ""
                    )
                }
            }

            // Fallback to local classification if central Brain didn't catch an action but local did
            if (finalClassification == null && localClassification.category != com.example.action.CommandCategory.AI_CONVERSATION) {
                finalClassification = localClassification
            }

            if (finalClassification != null) {
                if (finalClassification!!.category == com.example.action.CommandCategory.MEDIA_CONTROL) {
                    _systemStatus.value = "PLAYING MEDIA..."
                    val songQuery = finalClassification!!.extractedPayload ?: ""
                    val displaySong = if (songQuery.isNotBlank()) songQuery else "music"
                    val responseMsg = "Playing $displaySong, Sir."
                    
                    chatRepo.addMessage(sessionId, "assistant", responseMsg)
                    _speechText.value = responseMsg
                    _systemStatus.value = "AWAITING INPUT"
                    onSpeakRequested(responseMsg)
                    
                    com.example.action.ActionExecutor.executeLocalAction(getApplication(), finalClassification!!)
                    return@launch
                } else if (finalClassification!!.category == com.example.action.CommandCategory.LOCAL_ANDROID_ACTION) {
                    val actionType = finalClassification!!.actionType
                    val payload = finalClassification!!.extractedPayload ?: ""
                    
                    if (actionType == com.example.action.LocalActionType.CREATE_NOTE) {
                        memoryRepo.insertMemory(content = "Note: $payload", category = "note", confidence = 1.0f, importance = 3)
                    }
                    if (actionType == com.example.action.LocalActionType.CREATE_REMINDER) {
                        memoryRepo.insertMemory(content = "Reminder: $payload", category = "reminder", confidence = 1.0f, importance = 3)
                    }

                    val result = com.example.action.ActionExecutor.executeLocalAction(getApplication(), finalClassification!!)
                    
                    chatRepo.addMessage(sessionId, "assistant", result.message)
                    _speechText.value = result.message
                    _systemStatus.value = "AWAITING INPUT"
                    onSpeakRequested(result.message)
                    return@launch
                }
            }

            // 4. Handle MEMORY operations
            val normalizedSearch = input.lowercase().trim()
            if (normalizedSearch.contains("clear") || normalizedSearch.contains("purge") || normalizedSearch.contains("forget everything")) {
                database.memoryDao().deleteAll()
                val response = "I have purged my local memory databases, Sir. A clean slate has been established."
                chatRepo.addMessage(sessionId, "assistant", response)
                _speechText.value = response
                _systemStatus.value = "AWAITING INPUT"
                onSpeakRequested(response)
                return@launch
            } else if (detectedCategory == "MEMORY_RECALL" && (normalizedSearch.contains("what do you know") || normalizedSearch.contains("list") || normalizedSearch.contains("documents"))) {
                val memoriesList = database.memoryDao().getAllMemoriesSync()
                val response = if (memoriesList.isEmpty()) {
                    "I have no active core memory records in my local databases, Sir."
                } else {
                    val bulleted = memoriesList.take(15).joinToString("\n") { "• ${it.content}" }
                    "Sir, here are the historical memory nodes currently logged in my local core databases:\n\n$bulleted"
                }
                chatRepo.addMessage(sessionId, "assistant", response)
                _speechText.value = response
                _systemStatus.value = "AWAITING INPUT"
                onSpeakRequested("Displaying logged memory context files, Sir.")
                return@launch
            }

            // Compile Context
            val memoryContext = memoryRepo.compileMemoryContext()

            // INTELLIGENT WEB SEARCH ROUTER using SearchDecisionEngine
            val isSearchNeeded = com.example.domain.SearchDecisionEngine.shouldPerformSearch(detectedCategory, needSearchConfidence, resolvedQuery)

            if (isSearchNeeded) {
                val shouldOpenGoogle = input.lowercase().contains("open google") ||
                                       input.lowercase().contains("show me the results") ||
                                       input.lowercase().contains("search this on google")
                
                if (shouldOpenGoogle) {
                    val uri = Uri.parse("https://www.google.com/search?q=" + Uri.encode(input))
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    getApplication<Application>().startActivity(intent)
                    
                    val response = "Opening Google Search for you, Sir."
                    chatRepo.addMessage(sessionId, "assistant", response)
                    _speechText.value = response
                    _systemStatus.value = "AWAITING INPUT"
                    onSpeakRequested(response)
                    return@launch
                }

                val searchProvider = aiProviderManager.getSelectedSearchProvider()
                if (searchProvider == com.example.domain.SearchProvider.TAVILY) {
                    val enabledTavilyKeys = aiProviderManager.getTavilyKeys().filter { it.isEnabled }
                    if (enabledTavilyKeys.isEmpty()) {
                        _systemStatus.value = "SEARCHING (0 TAVILY KEYS • FALLBACK TO LEGACY)..."
                    } else {
                        _systemStatus.value = "SEARCHING (TAVILY RETRIEVAL)..."
                    }
                } else {
                    _systemStatus.value = "SEARCHING (LEGACY DDG SEARCH)..."
                }

                val optimizedQuery = com.example.domain.QueryOptimizer.optimizeQuery(resolvedQuery, groqRepo)
                val searchResult = com.example.domain.SearchExecutor.performWebSearch(
                    query = optimizedQuery,
                    searchProvider = searchProvider,
                    tavilyKeys = aiProviderManager.getTavilyKeys()
                )
                
                val finalAnswer = com.example.domain.SearchExecutor.extractAnswerWithLLM(
                    query = resolvedQuery,
                    searchResults = searchResult,
                    memoryContext = memoryContext,
                    groqRepo = groqRepo,
                    sessionId = sessionId,
                    chatRepo = chatRepo
                )
                
                chatRepo.addMessage(sessionId, "assistant", finalAnswer)
                _speechText.value = finalAnswer
                _systemStatus.value = "AWAITING INPUT"
                onSpeakRequested(finalAnswer)
                return@launch
            }

            // Normal AI Conversation Flow
            val systemPrompt = """
                You are Jarvis, an advanced and intelligent AI assistant inspired by Iron Man.
                You are professional, fast, concise, and helpful. You speak naturally like a real human assistant.
                You operate and respond entirely in clean English.
                Prioritize short 1-3 sentence answers unless explicitly asked for detail.
                Address the user as "Sir" (or user's name if specified).
                
                AUTOMATIC PERSONAL MEMORY STORAGE (CRITICAL RULES):
                You must proactively recognize and save important personal facts, preferences, routines, goals, and context the user EXPLICITLY states.
                - NEVER CREATE MEMORIES FROM QUESTIONS OR CURIOSITY. Search requests, tutorials, and information requests are NOT memories. 
                - Do NOT infer interests from a single question (e.g., asking "Tell me about Ronaldo" does NOT mean "User is interested in Ronaldo"). Only save actual facts they state directly (e.g., "I am a Ronaldo fan").
                - REPEATED EVIDENCE: To infer a hobby or interest automatically (without the user explicitly stating it), you MUST require repeated, consistent evidence across multiple distinct interactions. A single question or even two questions is NOT enough.
                - YES (Explicit Facts): "My name is Farhan", "I live in Kumira", "I usually wake up at 7 AM".
                - YES (Explicit Preferences): "My favorite movie is 96", "I prefer English".
                - NO (Questions/Curiosity - NEVER SAVE): "How do I draw Doraemon?", "Tell me about Messi", "What is Quantum Physics?", "What is the weather today?".
                - NO (Temporary Facts - NEVER SAVE): "It's hot", "I ate rice today".
                
                It is better to miss a memory than create a false one.
                
                To store a NEW memory, append exactly `[MEMORY: <Full human-readable sentence>]` at the VERY END of your response.
                To REPLACE/UPDATE an existing memory (to avoid duplicates), append exactly `[REPLACE_MEMORY: <exact old sentence> | <new sentence>]`.
                Example 1 (New): "That's a beautiful movie, Sir. [MEMORY: User's favorite movie is 96.]"
                Example 2 (Replace): "I've updated your preference, Sir. [REPLACE_MEMORY: User's favorite movie is 96. | User's favorite movie is Dia.]"
                
                USER MEMORY DATA:
                $memoryContext
            """.trimIndent()

            val history = chatRepo.getMessagesSync(sessionId)
            val apiMessages = history
                .filter { it.content.isNotBlank() }
                .map { Message(role = it.role, content = it.content) }

            val rawResponse = groqRepo.sendChatV1(
                model = "llama-3.1-8b-instant", // Ultra-fast stable model
                messages = apiMessages,
                systemPrompt = systemPrompt
            )

            // Parse for memory
            var cleanResponse = rawResponse
            val memoryRegex = Regex("\\[MEMORY:\\s*(.*?)\\]")
            val replaceRegex = Regex("\\[REPLACE_MEMORY:\\s*(.*?)\\s*\\|\\s*(.*?)\\]")
            
            val canCreateMemory = true
            
            val replaceMatch = replaceRegex.find(rawResponse)
            if (replaceMatch != null) {
                if (canCreateMemory) {
                    val oldFact = replaceMatch.groupValues[1].trim()
                    val newFact = replaceMatch.groupValues[2].trim()
                    memoryRepo.replaceMemory(oldFact, newFact, "Fact")
                }
                cleanResponse = cleanResponse.replace(replaceRegex, "").trim()
            }
            
            val match = memoryRegex.find(cleanResponse)
            if (match != null) {
                if (canCreateMemory) {
                    val extractedFact = match.groupValues[1].trim()
                    memoryRepo.insertMemory(
                        content = extractedFact,
                        category = "Fact",
                        confidence = 1.0f,
                        importance = 3
                    )
                }
                cleanResponse = cleanResponse.replace(memoryRegex, "").trim()
            }

            // Save AI response
            chatRepo.addMessage(sessionId, "assistant", cleanResponse)
            _speechText.value = cleanResponse
            _systemStatus.value = "AWAITING INPUT"
            
            // Speak response via TTS
            onSpeakRequested(cleanResponse)
        }
    }
    
    // Will be wired later to voice manager
    var onSpeakRequested: (String) -> Unit = {}
    
    fun setListening(listening: Boolean) {
        _isListening.value = listening
        if (listening) {
            _systemStatus.value = "LISTENING..."
        } else {
            _systemStatus.value = "AWAITING INPUT"
        }
    }
}
