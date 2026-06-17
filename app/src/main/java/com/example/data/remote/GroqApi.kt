package com.example.data.remote

import com.squareup.moshi.Json
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

data class ChatRequest(
    @Json(name = "model") val model: String,
    @Json(name = "messages") val messages: List<Message>,
    @Json(name = "temperature") val temperature: Double = 0.5,
    @Json(name = "stream") val stream: Boolean = false
)

data class Message(
    @Json(name = "role") val role: String,
    @Json(name = "content") val content: String
)

data class ChatResponse(
    @Json(name = "id") val id: String?,
    @Json(name = "choices") val choices: List<Choice>?,
    @Json(name = "created") val created: Long?,
    @Json(name = "model") val model: String?,
    @Json(name = "system_fingerprint") val system_fingerprint: String?,
    @Json(name = "usage") val usage: Usage?
)

data class Choice(
    @Json(name = "index") val index: Int?,
    @Json(name = "message") val message: Message?,
    @Json(name = "finish_reason") val finish_reason: String?
)

data class Usage(
    @Json(name = "prompt_tokens") val prompt_tokens: Int?,
    @Json(name = "completion_tokens") val completion_tokens: Int?,
    @Json(name = "total_tokens") val total_tokens: Int?
)

data class GroqErrorResponse(
    @Json(name = "error") val error: GroqError?
)

data class GroqError(
    @Json(name = "message") val message: String?,
    @Json(name = "type") val type: String?,
    @Json(name = "code") val code: String?
)

interface GroqApi {
    @retrofit2.http.Headers("Content-Type: application/json")
    @POST("v1/chat/completions")
    suspend fun createChatCompletion(
        @Header("Authorization") authHeader: String,
        @Body request: ChatRequest
    ): ChatResponse
}
