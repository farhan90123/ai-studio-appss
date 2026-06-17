package com.example.domain

import com.example.data.local.ChatDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ChatRepository(private val chatDao: ChatDao) {
    val allSessions: Flow<List<ChatSessionEntity>> = chatDao.getAllSessions()

    fun getMessagesForSession(sessionId: String): Flow<List<ChatMessageEntity>> {
        return chatDao.getMessagesForSession(sessionId)
    }

    suspend fun getMessagesSync(sessionId: String): List<ChatMessageEntity> {
        return chatDao.getMessagesForSessionSync(sessionId)
    }

    suspend fun createNewSession(title: String): String {
        val id = UUID.randomUUID().toString()
        chatDao.insertSession(ChatSessionEntity(id = id, title = title))
        return id
    }

    suspend fun addMessage(sessionId: String, role: String, content: String) {
        val message = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            sessionId = sessionId,
            role = role,
            content = content
        )
        chatDao.insertMessage(message)
        // Also update session time
        // Just for brevity we keep it simple here
    }
}
