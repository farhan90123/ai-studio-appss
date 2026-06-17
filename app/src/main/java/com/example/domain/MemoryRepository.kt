package com.example.domain

import com.example.data.local.MemoryDao
import com.example.data.local.MemoryEntity
import kotlinx.coroutines.flow.Flow

class MemoryRepository(private val memoryDao: MemoryDao) {
    val allMemories: Flow<List<MemoryEntity>> = memoryDao.getAllMemories()

    suspend fun getTopMemories(limit: Int): List<MemoryEntity> {
        return memoryDao.getTopMemories(limit)
    }

    suspend fun insertMemory(content: String, category: String = "Fact", confidence: Float = 0.9f, importance: Int = 3) {
        val existing = memoryDao.getAllMemoriesSync().find { it.content.equals(content, ignoreCase = true) }
        if (existing != null) {
            val updatedEntity = existing.copy(
                category = category,
                confidenceScore = confidence,
                importanceScore = importance,
                updatedAt = System.currentTimeMillis()
            )
            memoryDao.updateMemory(updatedEntity)
        } else {
            val entity = MemoryEntity(
                content = content,
                category = category,
                confidenceScore = confidence,
                importanceScore = importance,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            memoryDao.insertMemory(entity)
        }
    }

    suspend fun replaceMemory(oldContent: String, newContent: String, category: String = "Fact", confidence: Float = 0.9f, importance: Int = 3) {
        val existing = memoryDao.getAllMemoriesSync().find { it.content.contains(oldContent, ignoreCase = true) || oldContent.contains(it.content, ignoreCase = true) }
        if (existing != null) {
            val updatedEntity = existing.copy(
                content = newContent,
                category = category,
                confidenceScore = confidence,
                importanceScore = importance,
                updatedAt = System.currentTimeMillis()
            )
            memoryDao.updateMemory(updatedEntity)
        } else {
            // Fallback to inserting if old isn't found
            insertMemory(newContent, category, confidence, importance)
        }
    }

    suspend fun updateMemory(entity: MemoryEntity) {
        memoryDao.updateMemory(entity)
    }

    suspend fun compileMemoryContext(): String {
        val top = memoryDao.getAllMemoriesSync()
        if (top.isEmpty()) return "No specific memories yet."
        return top.joinToString("\n") { "- ${it.content}" }
    }
}
