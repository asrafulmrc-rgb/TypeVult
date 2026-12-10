package com.typevault.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.typevault.data.local.db.dao.AppExclusionDao
import com.typevault.data.local.db.dao.ClipboardClipDao
import com.typevault.data.local.db.dao.SmartFolderDao
import com.typevault.data.local.db.dao.TypingSessionDao
import com.typevault.data.local.db.entity.AppExclusionEntity
import com.typevault.data.local.db.entity.ClipboardClipEntity
import com.typevault.data.local.db.entity.SmartFolderEntity
import com.typevault.data.local.db.entity.TypingSessionEntity
import com.typevault.data.security.CryptoManager
import com.typevault.domain.model.AppCategory
import com.typevault.domain.model.AppFilterRule
import com.typevault.domain.model.ClipContentType
import com.typevault.domain.model.ClipboardClip
import com.typevault.domain.model.FolderRuleType
import com.typevault.domain.model.SecuritySettings
import com.typevault.domain.model.SmartFolder
import com.typevault.domain.model.ThemeMode
import com.typevault.domain.model.TypingSession
import com.typevault.domain.repository.ClipboardRepository
import com.typevault.domain.repository.FolderAndFilterRepository
import com.typevault.domain.repository.SettingsRepository
import com.typevault.domain.repository.TypingRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore("typevault_settings")

@Singleton
class TypingRepositoryImpl @Inject constructor(
    private val dao: TypingSessionDao
) : TypingRepository {
    override fun observeActiveSessions(): Flow<List<TypingSession>> =
        dao.observeActive().map { list -> list.map { it.toDomain() } }

    override fun observeDeletedSessions(): Flow<List<TypingSession>> =
        dao.observeDeleted().map { list -> list.map { it.toDomain() } }

    override suspend fun getSessionById(id: Long): TypingSession? = dao.getById(id)?.toDomain()

    override suspend fun getLatestSessionForPackage(packageName: String): TypingSession? =
        dao.getLatestForPackage(packageName)?.toDomain()

    override suspend fun upsertSession(session: TypingSession): Long = dao.upsert(session.toEntity())

    override suspend fun updateFavorite(id: Long, isFavorite: Boolean) = dao.updateFavorite(id, isFavorite)

    override suspend fun updateTags(id: Long, tags: List<String>) = dao.updateTags(id, tags)

    override suspend fun assignFolder(id: Long, folderId: Long?) = dao.assignFolder(id, folderId)

    override suspend fun softDelete(id: Long, deletedAt: Long) = dao.softDelete(id, deletedAt)

    override suspend fun restoreFromTrash(id: Long) = dao.restore(id)

    override suspend fun secureDeletePermanently(id: Long) {
        dao.overwriteBeforeDelete(id)
        dao.deletePermanently(id)
    }

    override suspend fun purgeDeletedOlderThan(cutoffMs: Long) = dao.purgeDeletedOlderThan(cutoffMs)

    override suspend fun purgeActiveOlderThan(cutoffMs: Long) = dao.purgeActiveOlderThan(cutoffMs)

    override suspend fun getAllActiveSnapshot(): List<TypingSession> =
        dao.getAllActiveSnapshot().map { it.toDomain() }

    private fun TypingSessionEntity.toDomain() = TypingSession(
        id = id, packageName = packageName, appName = appName, content = content,
        keystrokeEvents = keystrokeEvents, startedAt = startedAt, updatedAt = updatedAt,
        durationMs = durationMs, charCount = charCount, wordCount = wordCount,
        averageWpm = averageWpm, latitude = latitude, longitude = longitude,
        locationLabel = locationLabel, tags = tags, isFavorite = isFavorite,
        folderId = folderId, isDeleted = isDeleted, deletedAt = deletedAt
    )

    private fun TypingSession.toEntity() = TypingSessionEntity(
        id = id, packageName = packageName, appName = appName, content = content,
        keystrokeEvents = keystrokeEvents, startedAt = startedAt, updatedAt = updatedAt,
        durationMs = durationMs, charCount = charCount, wordCount = wordCount,
        averageWpm = averageWpm, latitude = latitude, longitude = longitude,
        locationLabel = locationLabel, tags = tags, isFavorite = isFavorite,
        folderId = folderId, isDeleted = isDeleted, deletedAt = deletedAt
    )
}

@Singleton
class ClipboardRepositoryImpl @Inject constructor(
    private val dao: ClipboardClipDao
) : ClipboardRepository {
    override fun observeActiveClips(): Flow<List<ClipboardClip>> =
        dao.observeActive().map { list -> list.map { it.toDomain() } }

    override fun observeDeletedClips(): Flow<List<ClipboardClip>> =
        dao.observeDeleted().map { list -> list.map { it.toDomain() } }

    override suspend fun getClipById(id: Long): ClipboardClip? = dao.getById(id)?.toDomain()

    override suspend fun findByHash(contentHash: String): ClipboardClip? = dao.findByHash(contentHash)?.toDomain()

    override suspend fun upsertClip(clip: ClipboardClip): Long = dao.upsert(clip.toEntity())

    override suspend fun updateFavorite(id: Long, isFavorite: Boolean) = dao.updateFavorite(id, isFavorite)

    override suspend fun updateTags(id: Long, tags: List<String>) = dao.updateTags(id, tags)

    override suspend fun updateContent(id: Long, newContent: String, newHash: String) =
        dao.updateContent(id, newContent, newHash, newContent.length)

    override suspend fun assignFolder(id: Long, folderId: Long?) = dao.assignFolder(id, folderId)

    override suspend fun softDelete(id: Long, deletedAt: Long) = dao.softDelete(id, deletedAt)

    override suspend fun restoreFromTrash(id: Long) = dao.restore(id)

    override suspend fun secureDeletePermanently(id: Long) {
        dao.overwriteBeforeDelete(id)
        dao.deletePermanently(id)
    }

    override suspend fun purgeDeletedOlderThan(cutoffMs: Long) = dao.purgeDeletedOlderThan(cutoffMs)

    override suspend fun purgeActiveOlderThan(cutoffMs: Long) = dao.purgeActiveOlderThan(cutoffMs)

    override suspend fun findDuplicateHashes(): List<String> = dao.findDuplicateHashes()

    override suspend fun mergeDuplicatesForHash(contentHash: String) = dao.mergeDuplicatesForHash(contentHash)

    override suspend fun getAllActiveSnapshot(): List<ClipboardClip> =
        dao.getAllActiveSnapshot().map { it.toDomain() }

    private fun ClipboardClipEntity.toDomain() = ClipboardClip(
        id = id, content = content, contentHash = contentHash,
        sourcePackageName = sourcePackageName, sourceAppName = sourceAppName,
        copiedAt = copiedAt,
        contentType = runCatching { ClipContentType.valueOf(contentType) }.getOrDefault(ClipContentType.TEXT),
        charCount = charCount, tags = tags, isFavorite = isFavorite,
        folderId = folderId, isDeleted = isDeleted, deletedAt = deletedAt
    )

    private fun ClipboardClip.toEntity() = ClipboardClipEntity(
        id = id, content = content, contentHash = contentHash,
        sourcePackageName = sourcePackageName, sourceAppName = sourceAppName,
        copiedAt = copiedAt, contentType = contentType.name,
        charCount = charCount, tags = tags, isFavorite = isFavorite,
        folderId = folderId, isDeleted = isDeleted, deletedAt = deletedAt
    )
}

@Singleton
class FolderAndFilterRepositoryImpl @Inject constructor(
    private val folderDao: SmartFolderDao,
    private val exclusionDao: AppExclusionDao
) : FolderAndFilterRepository {
    override fun observeSmartFolders(): Flow<List<SmartFolder>> =
        folderDao.observeAll().map { list ->
            list.map {
                SmartFolder(
                    id = it.id, name = it.name, iconName = it.iconName,
                    colorHex = it.colorHex,
                    ruleType = runCatching { FolderRuleType.valueOf(it.ruleType) }.getOrDefault(FolderRuleType.MANUAL),
                    ruleValue = it.ruleValue
                )
            }
        }

    override suspend fun upsertFolder(folder: SmartFolder): Long =
        folderDao.upsert(
            SmartFolderEntity(
                id = folder.id, name = folder.name, iconName = folder.iconName,
                colorHex = folder.colorHex, ruleType = folder.ruleType.name, ruleValue = folder.ruleValue
            )
        )

    override suspend fun deleteFolder(id: Long) = folderDao.delete(id)

    override fun observeExcludedApps(): Flow<List<AppFilterRule>> =
        exclusionDao.observeAll().map { list ->
            list.map {
                AppFilterRule(
                    packageName = it.packageName, appName = it.appName,
                    category = runCatching { AppCategory.valueOf(it.category) }.getOrDefault(AppCategory.OTHER),
                    isExcluded = it.isExcluded
                )
            }
        }

    override suspend fun isPackageExcluded(packageName: String): Boolean =
        exclusionDao.isExcluded(packageName) ?: false

    override suspend fun setAppExcluded(rule: AppFilterRule) =
        exclusionDao.upsert(
            AppExclusionEntity(
                packageName = rule.packageName, appName = rule.appName,
                category = rule.category.name, isExcluded = rule.isExcluded
            )
        )
}

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cryptoManager: CryptoManager
) : SettingsRepository {
    private object Keys {
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val PIN = booleanPreferencesKey("pin_enabled")
        val AUTO_LOCK = intPreferencesKey("auto_lock_sec")
        val INCOGNITO = booleanPreferencesKey("incognito_active")
        val LOCATION = booleanPreferencesKey("location_enabled")
        val GROUP_WINDOW = intPreferencesKey("group_window_sec")
        val AUTO_DELETE = intPreferencesKey("auto_delete_days")
        val MAX_STORAGE = intPreferencesKey("max_storage_mb")
        val BUBBLE = booleanPreferencesKey("floating_bubble")
        val QUICK_NOTIF = booleanPreferencesKey("quick_notif")
        val THEME = stringPreferencesKey("theme_mode")
        val ONBOARDED = booleanPreferencesKey("onboarding_completed")
    }

    override fun observeSettings(): Flow<SecuritySettings> =
        context.settingsDataStore.data.map { prefs ->
            SecuritySettings(
                isBiometricEnabled = prefs[Keys.BIOMETRIC] ?: false,
                isPinEnabled = prefs[Keys.PIN] ?: false,
                autoLockTimeoutSeconds = prefs[Keys.AUTO_LOCK] ?: 60,
                isIncognitoActive = prefs[Keys.INCOGNITO] ?: false,
                isLocationTrackingEnabled = prefs[Keys.LOCATION] ?: false,
                sessionGroupingWindowSeconds = prefs[Keys.GROUP_WINDOW] ?: 90,
                autoDeleteDays = prefs[Keys.AUTO_DELETE] ?: 0,
                maxStorageMb = prefs[Keys.MAX_STORAGE] ?: 0,
                isFloatingBubbleEnabled = prefs[Keys.BUBBLE] ?: false,
                isQuickNotificationEnabled = prefs[Keys.QUICK_NOTIF] ?: false,
                themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME] ?: ThemeMode.SYSTEM.name) }
                    .getOrDefault(ThemeMode.SYSTEM),
                isOnboardingCompleted = prefs[Keys.ONBOARDED] ?: false
            )
        }

    override suspend fun getSettings(): SecuritySettings = observeSettings().first()

    override suspend fun setBiometricEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BIOMETRIC] = enabled }
    }

    override suspend fun setPinEnabled(enabled: Boolean, pinHash: String?) {
        if (enabled && pinHash != null) {
            cryptoManager.savePinHash(pinHash)
        } else if (!enabled) {
            cryptoManager.clearPinHash()
        }
        context.settingsDataStore.edit { it[Keys.PIN] = enabled }
    }

    override suspend fun verifyPin(pin: String): Boolean = cryptoManager.verifyPin(pin)

    override suspend fun setAutoLockTimeout(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.AUTO_LOCK] = seconds }
    }

    override suspend fun setIncognitoActive(active: Boolean) {
        context.settingsDataStore.edit { it[Keys.INCOGNITO] = active }
    }

    override suspend fun setLocationTrackingEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.LOCATION] = enabled }
    }

    override suspend fun setSessionGroupingWindow(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.GROUP_WINDOW] = seconds }
    }

    override suspend fun setAutoDeleteDays(days: Int) {
        context.settingsDataStore.edit { it[Keys.AUTO_DELETE] = days }
    }

    override suspend fun setMaxStorageMb(mb: Int) {
        context.settingsDataStore.edit { it[Keys.MAX_STORAGE] = mb }
    }

    override suspend fun setFloatingBubbleEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BUBBLE] = enabled }
    }

    override suspend fun setQuickNotificationEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.QUICK_NOTIF] = enabled }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME] = mode.name }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        context.settingsDataStore.edit { it[Keys.ONBOARDED] = completed }
    }
}
