package com.typevault.domain.repository

import com.typevault.domain.model.ClipboardClip
import kotlinx.coroutines.flow.Flow

interface ClipboardRepository {
    fun observeActiveClips(): Flow<List<ClipboardClip>>
    fun observeDeletedClips(): Flow<List<ClipboardClip>>
    suspend fun getClipById(id: Long): ClipboardClip?
    suspend fun findByHash(contentHash: String): ClipboardClip?
    suspend fun upsertClip(clip: ClipboardClip): Long
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)
    suspend fun updateTags(id: Long, tags: List<String>)
    suspend fun updateContent(id: Long, newContent: String, newHash: String)
    suspend fun assignFolder(id: Long, folderId: Long?)
    suspend fun softDelete(id: Long, deletedAt: Long)
    suspend fun restoreFromTrash(id: Long)
    suspend fun secureDeletePermanently(id: Long)
    suspend fun purgeDeletedOlderThan(cutoffMs: Long)
    suspend fun purgeActiveOlderThan(cutoffMs: Long)
    suspend fun findDuplicateHashes(): List<String>
    suspend fun mergeDuplicatesForHash(contentHash: String)
    suspend fun getAllActiveSnapshot(): List<ClipboardClip>
}
