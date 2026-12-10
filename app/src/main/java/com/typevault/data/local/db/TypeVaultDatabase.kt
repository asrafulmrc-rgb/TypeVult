package com.typevault.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.typevault.data.local.db.dao.AppExclusionDao
import com.typevault.data.local.db.dao.ClipboardClipDao
import com.typevault.data.local.db.dao.SmartFolderDao
import com.typevault.data.local.db.dao.TypingSessionDao
import com.typevault.data.local.db.entity.AppExclusionEntity
import com.typevault.data.local.db.entity.ClipboardClipEntity
import com.typevault.data.local.db.entity.SmartFolderEntity
import com.typevault.data.local.db.entity.TypingSessionEntity

@Database(
    entities = [
        TypingSessionEntity::class,
        ClipboardClipEntity::class,
        SmartFolderEntity::class,
        AppExclusionEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class TypeVaultDatabase : RoomDatabase() {
    abstract fun typingSessionDao(): TypingSessionDao
    abstract fun clipboardClipDao(): ClipboardClipDao
    abstract fun smartFolderDao(): SmartFolderDao
    abstract fun appExclusionDao(): AppExclusionDao
}
