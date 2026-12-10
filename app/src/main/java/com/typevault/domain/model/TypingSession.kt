package com.typevault.domain.model

data class TypingSession(
    val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val content: String,
    val keystrokeEvents: List<KeystrokeEvent> = emptyList(),
    val startedAt: Long,
    val updatedAt: Long,
    val durationMs: Long,
    val charCount: Int,
    val wordCount: Int,
    val averageWpm: Float,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String? = null,
    val tags: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val folderId: Long? = null,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null
)
