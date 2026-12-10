package com.typevault.domain.repository

import com.typevault.domain.model.TypingSession
import kotlinx.coroutines.flow.Flow

interface TypingRepository {
    fun observeActiveSessions(): Flow<List<TypingSession>>
    fun observeDeletedSessions(): Flow<List<TypingSession>>
    suspend fun getSessionById(id: Long): TypingSession?
    suspend fun getLatestSessionForPackage(packageName: String): TypingSession?
    suspend fun upsertSession(session: TypingSession): Long
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)
    suspend fun updateTags(id: Long, tags: List<String>)
    suspend fun assignFolder(id: Long, folderId: Long?)
    suspend fun softDelete(id: Long, deletedAt: Long)
    suspend fun restoreFromTrash(id: Long)
    suspend fun secureDeletePermanently(id: Long)
    suspend fun purgeDeletedOlderThan(cutoffMs: Long)
    suspend fun purgeActiveOlderThan(cutoffMs: Long)
    suspend fun getAllActiveSnapshot(): List<TypingSession>
}
