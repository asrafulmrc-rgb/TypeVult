package com.typevault.domain.usecase

import android.util.Patterns
import com.typevault.domain.model.ClipContentType
import com.typevault.domain.model.ClipboardClip
import com.typevault.domain.repository.ClipboardRepository
import com.typevault.domain.repository.FolderAndFilterRepository
import com.typevault.domain.repository.SettingsRepository
import java.security.MessageDigest
import javax.inject.Inject

class RecordClipboardClipUseCase @Inject constructor(
    private val clipboardRepository: ClipboardRepository,
    private val folderAndFilterRepository: FolderAndFilterRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(
        content: String,
        sourcePackageName: String? = null,
        sourceAppName: String? = null,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        if (content.isBlank()) return

        val settings = settingsRepository.getSettings()
        if (settings.isIncognitoActive) return
        if (sourcePackageName != null && folderAndFilterRepository.isPackageExcluded(sourcePackageName)) return

        val hash = sha256(content)
        val existing = clipboardRepository.findByHash(hash)
        if (existing != null && !existing.isDeleted) {
            // Bump copiedAt timestamp instead of creating a duplicate
            clipboardRepository.upsertClip(existing.copy(copiedAt = timestampMs))
            return
        }

        val clip = ClipboardClip(
            content = content,
            contentHash = hash,
            sourcePackageName = sourcePackageName,
            sourceAppName = sourceAppName,
            copiedAt = timestampMs,
            contentType = classifyContent(content),
            charCount = content.length
        )
        clipboardRepository.upsertClip(clip)
    }

    private fun classifyContent(text: String): ClipContentType {
        val trimmed = text.trim()
        return when {
            Patterns.WEB_URL.matcher(trimmed).matches() -> ClipContentType.URL
            Patterns.EMAIL_ADDRESS.matcher(trimmed).matches() -> ClipContentType.EMAIL
            Patterns.PHONE.matcher(trimmed).matches() -> ClipContentType.PHONE
            trimmed.contains("{") && trimmed.contains("}") ||
                trimmed.contains("fun ") || trimmed.contains("const ") ||
                trimmed.contains("import ") -> ClipContentType.CODE
            else -> ClipContentType.TEXT
        }
    }

    companion object {
        fun sha256(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
