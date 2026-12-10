package com.typevault.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.typevault.data.local.db.entity.AppExclusionEntity
import com.typevault.data.local.db.entity.ClipboardClipEntity
import com.typevault.data.local.db.entity.SmartFolderEntity
import com.typevault.data.local.db.entity.TypingSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TypingSessionDao {
    @Query("SELECT * FROM typing_sessions WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    fun observeActive(): Flow<List<TypingSessionEntity>>

    @Query("SELECT * FROM typing_sessions WHERE isDeleted = 1 ORDER BY deletedAt DESC")
    fun observeDeleted(): Flow<List<TypingSessionEntity>>

    @Query("SELECT * FROM typing_sessions WHERE id = :id")
    suspend fun getById(id: Long): TypingSessionEntity?

    @Query("SELECT * FROM typing_sessions WHERE packageName = :pkg AND isDeleted = 0 ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestForPackage(pkg: String): TypingSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TypingSessionEntity): Long

    @Query("UPDATE typing_sessions SET isFavorite = :fav WHERE id = :id")
    suspend fun updateFavorite(id: Long, fav: Boolean)

    @Query("UPDATE typing_sessions SET tags = :tags WHERE id = :id")
    suspend fun updateTags(id: Long, tags: List<String>)

    @Query("UPDATE typing_sessions SET folderId = :folderId WHERE id = :id")
    suspend fun assignFolder(id: Long, folderId: Long?)

    @Query("UPDATE typing_sessions SET isDeleted = 1, deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long)

    @Query("UPDATE typing_sessions SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("UPDATE typing_sessions SET content = '', keystrokeEvents = '[]' WHERE id = :id")
    suspend fun overwriteBeforeDelete(id: Long)

    @Query("DELETE FROM typing_sessions WHERE id = :id")
    suspend fun deletePermanently(id: Long)

    @Query("DELETE FROM typing_sessions WHERE isDeleted = 1 AND deletedAt < :cutoffMs")
    suspend fun purgeDeletedOlderThan(cutoffMs: Long)

    @Query("DELETE FROM typing_sessions WHERE isDeleted = 0 AND updatedAt < :cutoffMs")
    suspend fun purgeActiveOlderThan(cutoffMs: Long)

    @Query("SELECT * FROM typing_sessions WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    suspend fun getAllActiveSnapshot(): List<TypingSessionEntity>
}

@Dao
interface ClipboardClipDao {
    @Query("SELECT * FROM clipboard_clips WHERE isDeleted = 0 ORDER BY copiedAt DESC")
    fun observeActive(): Flow<List<ClipboardClipEntity>>

    @Query("SELECT * FROM clipboard_clips WHERE isDeleted = 1 ORDER BY deletedAt DESC")
    fun observeDeleted(): Flow<List<ClipboardClipEntity>>

    @Query("SELECT * FROM clipboard_clips WHERE id = :id")
    suspend fun getById(id: Long): ClipboardClipEntity?

    @Query("SELECT * FROM clipboard_clips WHERE contentHash = :hash LIMIT 1")
    suspend fun findByHash(hash: String): ClipboardClipEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ClipboardClipEntity): Long

    @Query("UPDATE clipboard_clips SET isFavorite = :fav WHERE id = :id")
    suspend fun updateFavorite(id: Long, fav: Boolean)

    @Query("UPDATE clipboard_clips SET tags = :tags WHERE id = :id")
    suspend fun updateTags(id: Long, tags: List<String>)

    @Query("UPDATE clipboard_clips SET content = :content, contentHash = :hash, charCount = :charCount WHERE id = :id")
    suspend fun updateContent(id: Long, content: String, hash: String, charCount: Int)

    @Query("UPDATE clipboard_clips SET folderId = :folderId WHERE id = :id")
    suspend fun assignFolder(id: Long, folderId: Long?)

    @Query("UPDATE clipboard_clips SET isDeleted = 1, deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long)

    @Query("UPDATE clipboard_clips SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("UPDATE clipboard_clips SET content = '' WHERE id = :id")
    suspend fun overwriteBeforeDelete(id: Long)

    @Query("DELETE FROM clipboard_clips WHERE id = :id")
    suspend fun deletePermanently(id: Long)

    @Query("DELETE FROM clipboard_clips WHERE isDeleted = 1 AND deletedAt < :cutoffMs")
    suspend fun purgeDeletedOlderThan(cutoffMs: Long)

    @Query("DELETE FROM clipboard_clips WHERE isDeleted = 0 AND copiedAt < :cutoffMs")
    suspend fun purgeActiveOlderThan(cutoffMs: Long)

    @Query("SELECT contentHash FROM clipboard_clips WHERE isDeleted = 0 GROUP BY contentHash HAVING COUNT(*) > 1")
    suspend fun findDuplicateHashes(): List<String>

    @Query("DELETE FROM clipboard_clips WHERE contentHash = :hash AND id NOT IN (SELECT id FROM clipboard_clips WHERE contentHash = :hash ORDER BY copiedAt DESC LIMIT 1)")
    suspend fun mergeDuplicatesForHash(hash: String)

    @Query("SELECT * FROM clipboard_clips WHERE isDeleted = 0 ORDER BY copiedAt DESC")
    suspend fun getAllActiveSnapshot(): List<ClipboardClipEntity>
}

@Dao
interface SmartFolderDao {
    @Query("SELECT * FROM smart_folders ORDER BY name ASC")
    fun observeAll(): Flow<List<SmartFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SmartFolderEntity): Long

    @Query("DELETE FROM smart_folders WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface AppExclusionDao {
    @Query("SELECT * FROM app_exclusions ORDER BY appName ASC")
    fun observeAll(): Flow<List<AppExclusionEntity>>

    @Query("SELECT isExcluded FROM app_exclusions WHERE packageName = :pkg LIMIT 1")
    suspend fun isExcluded(pkg: String): Boolean?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppExclusionEntity)
}
