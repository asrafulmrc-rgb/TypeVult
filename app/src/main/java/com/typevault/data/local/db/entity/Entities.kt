package com.typevault.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.typevault.domain.model.KeystrokeEvent

@Entity(
    tableName = "typing_sessions",
    indices = [Index("packageName"), Index("updatedAt"), Index("isDeleted")]
)
data class TypingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val content: String,
    val keystrokeEvents: List<KeystrokeEvent>,
    val startedAt: Long,
    val updatedAt: Long,
    val durationMs: Long,
    val charCount: Int,
    val wordCount: Int,
    val averageWpm: Float,
    val latitude: Double?,
    val longitude: Double?,
    val locationLabel: String?,
    val tags: List<String>,
    val isFavorite: Boolean,
    val folderId: Long?,
    val isDeleted: Boolean,
    val deletedAt: Long?
)

@Entity(
    tableName = "clipboard_clips",
    indices = [Index("contentHash"), Index("copiedAt"), Index("isDeleted")]
)
data class ClipboardClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val content: String,
    val contentHash: String,
    val sourcePackageName: String?,
    val sourceAppName: String?,
    val copiedAt: Long,
    val contentType: String,
    val charCount: Int,
    val tags: List<String>,
    val isFavorite: Boolean,
    val folderId: Long?,
    val isDeleted: Boolean,
    val deletedAt: Long?
)

@Entity(tableName = "smart_folders")
data class SmartFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val iconName: String,
    val colorHex: Long,
    val ruleType: String,
    val ruleValue: String
)

@Entity(tableName = "app_exclusions")
data class AppExclusionEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val category: String,
    val isExcluded: Boolean
)
