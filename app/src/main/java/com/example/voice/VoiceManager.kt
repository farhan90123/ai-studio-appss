package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class VoiceManager(
    private val context: Context,
    private val onResult: (String) -> Unit,
    private val onListeningStateChanged: (Boolean) -> Unit
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    
    var tts: TextToSpeech? = null
    private var isTtsInitialized = false

    var onRmsChanged: ((Float) -> Unit)? = null
    var onSpeakingChanged: ((Boolean) -> Unit)? = null

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsInitialized = true
                tts?.setLanguage(Locale.US)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        onSpeakingChanged?.invoke(true)
                    }
                    override fun onDone(utteranceId: String?) {
                        onSpeakingChanged?.invoke(false)
                    }
                    @Deprecated("Deprecated in Java", ReplaceWith("onError(utteranceId, -1)"))
                    override fun onError(utteranceId: String?) {
                        onSpeakingChanged?.invoke(false)
                    }
                })
            }
        }
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            // Emulators often lack speech recognition without Google App installed
            return 
        }
        
        // Interrupt TTS immediately
        stopSpeaking()

        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    onListeningStateChanged(true)
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {
                    onRmsChanged?.invoke(rmsdB)
                }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isListening = false
                    onListeningStateChanged(false)
                }
                override fun onError(error: Int) {
                    isListening = false
                    onListeningStateChanged(false)
                }
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        onResult(matches[0])
                    }
                    isListening = false
                    onListeningStateChanged(false)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-US")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
        isListening = false
        onListeningStateChanged(false)
    }

    private fun applyConsistentFemaleVoice(locale: Locale) {
        try {
            tts?.setLanguage(locale)
            val voices = tts?.voices
            if (!voices.isNullOrEmpty()) {
                val femaleVoice = voices.firstOrNull { v ->
                    v.locale.language == locale.language && 
                    (v.name.lowercase().contains("female") || 
                     v.name.lowercase().contains("fem") || 
                     v.name.lowercase().contains("f-") ||
                     v.name.lowercase().contains("network-f"))
                } ?: voices.firstOrNull { v ->
                    v.locale.language == locale.language && !v.name.lowercase().contains("male")
                }
                if (femaleVoice != null) {
                    tts?.voice = femaleVoice
                }
            }
            // Fix Jarvis' friendly/vibrant assistant identity with custom pitch/speech rate
            tts?.setPitch(1.15f)
            tts?.setSpeechRate(1.05f)
        } catch (e: Exception) {
            android.util.Log.e("VoiceManager", "Error applying female voice styling: ${e.message}")
        }
    }

    fun speak(text: String) {
        if (isTtsInitialized) {
            val locale = Locale.US
            applyConsistentFemaleVoice(locale)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_tts")
        }
    }

    fun stopSpeaking() {
        if (isTtsInitialized && tts?.isSpeaking == true) {
            tts?.stop()
            onSpeakingChanged?.invoke(false)
        }
    }

    fun destroy() {
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
    }
}
