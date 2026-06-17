package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val content: String,
    val category: String, // e.g., "preference", "project", "habit", "person"
    val confidenceScore: Float, // 0.0 to 1.0
    val importanceScore: Int, // 1 to 5 (e.g., Critical = 5)
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
