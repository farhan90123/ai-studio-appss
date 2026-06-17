package com.example.domain

import android.content.Context
import com.example.BuildConfig
import com.example.data.CryptoHelper
import com.example.data.remote.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody

class ApiException(val code: Int, val errorBody: String) : Exception("API request failed with HTTP $code: $errorBody")

// Gemini REST Model structures
data class GeminiPart(val text: String)
data class GeminiContent(val role: String?, val parts: List<GeminiPart>)
data class GeminiSystemInstruction(val parts: List<GeminiPart>)
data class GeminiGenerationConfig(val temperature: Double = 0.5)

data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiSystemInstruction? = null,
    val generationConfig: GeminiGenerationConfig? = null
)

data class GeminiResponse(
    val candidates: List<GeminiCandidate>?
)
data class GeminiCandidate(
    val content: GeminiContent?
)

class GroqRepository(private val context: Context) {
    private val providerManager = AiProviderManager(context)

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    // Adapters
    private val chatRequestAdapter = moshi.adapter(ChatRequest::class.java)
    private val chatResponseAdapter = moshi.adapter(ChatResponse::class.java)
    private val geminiRequestAdapter = moshi.adapter(GeminiRequest::class.java)
    private val geminiResponseAdapter = moshi.adapter(GeminiResponse::class.java)

    suspend fun sendChatV1(
        model: String,
        messages: List<Message>,
        systemPrompt: String? = null
    ): String = withContext(Dispatchers.IO) {
        val provider = providerManager.getSelectedProvider()
        val selectedModel = providerManager.getSelectedModel(provider)

        // 1. Fetch enabled keys from provider manager
        val keys = providerManager.getApiKeys(provider).filter { it.isEnabled }

        if (keys.isEmpty()) {
            return@withContext "[API_ERROR: Key Missing] No API key configured. Please add a Groq, Gemini, or OpenRouter API key to continue."
        }

        var lastErrorDetail = ""
        for ((index, apiKey) in keys.withIndex()) {
            val plainKeyText = apiKey.getPlaintext()
            if (plainKeyText.isEmpty() || plainKeyText == "PLACEHOLDER") {
                continue
            }
            try {
                android.util.Log.d("GroqRepository", "Attempting request to $provider [Model: $selectedModel] using key index $index (${apiKey.label}).")
                val responseText = executeProviderRequest(provider, selectedModel, plainKeyText, messages, systemPrompt)
                return@withContext responseText // Return successful response immediately!
            } catch (e: ApiException) {
                lastErrorDetail = "HTTP Code ${e.code}: ${e.errorBody}"
                android.util.Log.e("GroqRepository", "Provider $provider Key index $index (${apiKey.label}) failed. Initiating automatic rotation... Details: $lastErrorDetail")
            } catch (e: Exception) {
                lastErrorDetail = e.message ?: "Unexpected dynamic extraction exception"
                android.util.Log.e("GroqRepository", "Provider $provider Key index $index (${apiKey.label}) caught unexpected error. Initiating automatic rotation... Error: $lastErrorDetail")
            }
        }

        // If we loop through and exhaust all keys
        return@withContext """
            [API_ERROR: Keys Exhausted] Sir, all ${keys.size} configured API keys for $provider have been exhausted, rate limited, or failed to validate.
            
            Diagnostic Flight Log:
            • Active Provider: $provider
            • Target model: $selectedModel
            • Configuration Status: ${keys.size} keys evaluated.
            • Final Error Payload:
              $lastErrorDetail
              
            Please check your API key quotas or register an alternative key in Settings.
        """.trimIndent()
    }

    private fun executeProviderRequest(
        provider: AiProvider,
        model: String,
        apiKey: String,
        messages: List<Message>,
        systemPrompt: String?
    ): String {
        val mediaType = "application/json".toMediaType()

        when (provider) {
            AiProvider.GROQ -> {
                val url = "https://api.groq.com/openai/v1/chat/completions"
                val requestMessages = mutableListOf<Message>()
                if (systemPrompt != null) {
                    requestMessages.add(Message(role = "system", content = systemPrompt))
                }
                requestMessages.addAll(messages)

                val chatRequest = ChatRequest(
                    model = model,
                    messages = requestMessages,
                    temperature = 0.5
                )
                val jsonBody = chatRequestAdapter.toJson(chatRequest)

                val request = okhttp3.Request.Builder()
                    .url(url)
                    .addHeader("Authorization", "Bearer $apiKey")
                    .addHeader("Content-Type", "application/json")
                    .post(jsonBody.toRequestBody(mediaType))
                    .build()

                return executeHttpRequest(request) { responseBody ->
                    val chatResponse = chatResponseAdapter.fromJson(responseBody)
                    chatResponse?.choices?.firstOrNull()?.message?.content ?: ""
                }
            }

             AiProvider.GEMINI -> {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

                // Map standard role strings into Gemini equivalent ("user" vs "model")
                var contents = messages.filter { it.content.isNotBlank() && it.role != "system" }.map { msg ->
                    val role = if (msg.role == "assistant") "model" else "user"
                    GeminiContent(
                        role = role,
                        parts = listOf(GeminiPart(text = msg.content))
                    )
                }

                if (contents.isEmpty()) {
                    contents = listOf(
                        GeminiContent(
                            role = "user",
                            parts = listOf(GeminiPart(text = "Please respond to the system prompt context."))
                        )
                    )
                }

                val systemInstruction = if (systemPrompt != null) {
                    GeminiSystemInstruction(parts = listOf(GeminiPart(text = systemPrompt)))
                } else null

                val geminiRequest = GeminiRequest(
                    contents = contents,
                    systemInstruction = systemInstruction,
                    generationConfig = GeminiGenerationConfig(temperature = 0.5)
                )

                val jsonBody = geminiRequestAdapter.toJson(geminiRequest)

                val request = okhttp3.Request.Builder()
                    .url(url)
                    .addHeader("Content-Type", "application/json")
                    .post(jsonBody.toRequestBody(mediaType))
                    .build()

                return executeHttpRequest(request) { responseBody ->
                    val geminiResponse = geminiResponseAdapter.fromJson(responseBody)
                    geminiResponse?.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
                }
            }

            AiProvider.OPENROUTER -> {
                val url = "https://openrouter.ai/api/v1/chat/completions"
                val requestMessages = mutableListOf<Message>()
                if (systemPrompt != null) {
                    requestMessages.add(Message(role = "system", content = systemPrompt))
                }
                requestMessages.addAll(messages)

                val chatRequest = ChatRequest(
                    model = model,
                    messages = requestMessages,
                    temperature = 0.5
                )
                val jsonBody = chatRequestAdapter.toJson(chatRequest)

                val request = okhttp3.Request.Builder()
                    .url(url)
                    .addHeader("Authorization", "Bearer $apiKey")
                    .addHeader("HTTP-Referer", "http://localhost")
                    .addHeader("X-Title", "Jarvis Pro")
                    .addHeader("Content-Type", "application/json")
                    .post(jsonBody.toRequestBody(mediaType))
                    .build()

                return executeHttpRequest(request) { responseBody ->
                    val chatResponse = chatResponseAdapter.fromJson(responseBody)
                    chatResponse?.choices?.firstOrNull()?.message?.content ?: ""
                }
            }
        }
    }

    private fun executeHttpRequest(request: okhttp3.Request, parser: (String) -> String): String {
        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                throw ApiException(response.code, responseBody)
            }
            val result = parser(responseBody)
            if (result.isEmpty()) {
                throw ApiException(response.code, "Response completed code 200, but failed to parse conversational nodes.")
            }
            return result
        }
    }
}
