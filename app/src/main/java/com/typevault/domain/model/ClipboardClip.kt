package com.typevault.domain.model

enum class ClipContentType {
    TEXT,
    URL,
    EMAIL,
    PHONE,
    CODE
}

data class ClipboardClip(
    val id: Long = 0L,
    val content: String,
    val contentHash: String,
    val sourcePackageName: String? = null,
    val sourceAppName: String? = null,
    val copiedAt: Long,
    val contentType: ClipContentType = ClipContentType.TEXT,
    val charCount: Int = content.length,
    val tags: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val folderId: Long? = null,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null
)
