package com.typevault.domain.usecase

import com.typevault.domain.repository.ClipboardRepository
import com.typevault.domain.repository.SettingsRepository
import com.typevault.domain.repository.TypingRepository
import javax.inject.Inject

class SmartCleanupUseCase @Inject constructor(
    private val typingRepository: TypingRepository,
    private val clipboardRepository: ClipboardRepository,
    private val settingsRepository: SettingsRepository
) {
    companion object {
        const val RECYCLE_BIN_RETENTION_MS = 30L * 24 * 60 * 60 * 1000L
    }

    suspend fun runScheduledCleanup(nowMs: Long = System.currentTimeMillis()) {
        // 1. Permanently purge Recycle Bin items older than 30 days
        val recycleCutoff = nowMs - RECYCLE_BIN_RETENTION_MS
        typingRepository.purgeDeletedOlderThan(recycleCutoff)
        clipboardRepository.purgeDeletedOlderThan(recycleCutoff)

        // 2. Auto-delete active items older than user-configured age
        val settings = settingsRepository.getSettings()
        if (settings.autoDeleteDays > 0) {
            val ageCutoff = nowMs - (settings.autoDeleteDays.toLong() * 24 * 60 * 60 * 1000L)
            typingRepository.purgeActiveOlderThan(ageCutoff)
            clipboardRepository.purgeActiveOlderThan(ageCutoff)
        }
    }

    suspend fun findAndMergeDuplicateClips(): Int {
        val dupHashes = clipboardRepository.findDuplicateHashes()
        dupHashes.forEach { hash ->
            clipboardRepository.mergeDuplicatesForHash(hash)
        }
        return dupHashes.size
    }
}
