package com.typevault.domain.usecase

import android.content.Context
import com.typevault.domain.model.ClipContentType
import com.typevault.domain.model.ClipboardClip
import com.typevault.domain.model.KeystrokeEvent
import com.typevault.domain.model.TypingSession
import com.typevault.domain.repository.ClipboardRepository
import com.typevault.domain.repository.TypingRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@Serializable
data class ExportBundle(
    val exportedAt: Long,
    val version: Int = 1,
    val sessions: List<ExportSessionDto>,
    val clips: List<ExportClipDto>
)

@Serializable
data class ExportSessionDto(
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
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String? = null,
    val tags: List<String> = emptyList(),
    val isFavorite: Boolean = false
)

@Serializable
data class ExportClipDto(
    val content: String,
    val contentHash: String,
    val sourcePackageName: String? = null,
    val sourceAppName: String? = null,
    val copiedAt: Long,
    val contentType: String,
    val tags: List<String> = emptyList(),
    val isFavorite: Boolean = false
)

class ExportImportUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val typingRepository: TypingRepository,
    private val clipboardRepository: ClipboardRepository
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    suspend fun exportPlainText(
        sessions: List<TypingSession>,
        clips: List<ClipboardClip>
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "TypeVault_Export_${timestampName()}.txt")
        val sb = StringBuilder()
        sb.appendLine("=== TYPEVAULT EXPORT ===")
        sb.appendLine("Sessions: ${sessions.size} | Clips: ${clips.size}")
        sb.appendLine()
        sessions.forEach { s ->
            sb.appendLine("[SESSION] ${s.appName} (${Date(s.startedAt)}) | ${s.charCount} chars")
            if (!s.locationLabel.isNullOrBlank()) sb.appendLine("Location: ${s.locationLabel}")
            if (s.tags.isNotEmpty()) sb.appendLine("Tags: ${s.tags.joinToString(", ")}")
            sb.appendLine(s.content)
            sb.appendLine("-".repeat(48))
        }
        clips.forEach { c ->
            sb.appendLine("[CLIP:${c.contentType}] ${c.sourceAppName ?: "Unknown"} (${Date(c.copiedAt)})")
            sb.appendLine(c.content)
            sb.appendLine("-".repeat(48))
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    suspend fun exportEncryptedZip(
        sessions: List<TypingSession>,
        clips: List<ClipboardClip>,
        password: String
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val jsonFile = File(dir, "typevault_backup.json")
        val zipFileOut = File(dir, "TypeVault_Encrypted_${timestampName()}.zip")
        if (zipFileOut.exists()) zipFileOut.delete()

        val bundle = ExportBundle(
            exportedAt = System.currentTimeMillis(),
            sessions = sessions.map {
                ExportSessionDto(
                    packageName = it.packageName,
                    appName = it.appName,
                    content = it.content,
                    keystrokeEvents = it.keystrokeEvents,
                    startedAt = it.startedAt,
                    updatedAt = it.updatedAt,
                    durationMs = it.durationMs,
                    charCount = it.charCount,
                    wordCount = it.wordCount,
                    averageWpm = it.averageWpm,
                    latitude = it.latitude,
                    longitude = it.longitude,
                    locationLabel = it.locationLabel,
                    tags = it.tags,
                    isFavorite = it.isFavorite
                )
            },
            clips = clips.map {
                ExportClipDto(
                    content = it.content,
                    contentHash = it.contentHash,
                    sourcePackageName = it.sourcePackageName,
                    sourceAppName = it.sourceAppName,
                    copiedAt = it.copiedAt,
                    contentType = it.contentType.name,
                    tags = it.tags,
                    isFavorite = it.isFavorite
                )
            }
        )
        jsonFile.writeText(json.encodeToString(bundle), Charsets.UTF_8)

        val zipParameters = ZipParameters().apply {
            isEncryptFiles = true
            encryptionMethod = EncryptionMethod.AES
            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
        }
        ZipFile(zipFileOut, password.toCharArray()).addFile(jsonFile, zipParameters)

        // Securely wipe intermediate unencrypted JSON
        jsonFile.writeBytes(ByteArray(jsonFile.length().toInt().coerceAtLeast(1)))
        jsonFile.delete()
        return zipFileOut
    }

    suspend fun importFromJsonString(rawJson: String): Pair<Int, Int> {
        val bundle = json.decodeFromString<ExportBundle>(rawJson)
        var sCount = 0
        var cCount = 0
        bundle.sessions.forEach { dto ->
            typingRepository.upsertSession(
                TypingSession(
                    packageName = dto.packageName,
                    appName = dto.appName,
                    content = dto.content,
                    keystrokeEvents = dto.keystrokeEvents,
                    startedAt = dto.startedAt,
                    updatedAt = dto.updatedAt,
                    durationMs = dto.durationMs,
                    charCount = dto.charCount,
                    wordCount = dto.wordCount,
                    averageWpm = dto.averageWpm,
                    latitude = dto.latitude,
                    longitude = dto.longitude,
                    locationLabel = dto.locationLabel,
                    tags = dto.tags,
                    isFavorite = dto.isFavorite
                )
            )
            sCount++
        }
        bundle.clips.forEach { dto ->
            val existing = clipboardRepository.findByHash(dto.contentHash)
            if (existing == null) {
                clipboardRepository.upsertClip(
                    ClipboardClip(
                        content = dto.content,
                        contentHash = dto.contentHash,
                        sourcePackageName = dto.sourcePackageName,
                        sourceAppName = dto.sourceAppName,
                        copiedAt = dto.copiedAt,
                        contentType = runCatching { ClipContentType.valueOf(dto.contentType) }
                            .getOrDefault(ClipContentType.TEXT),
                        tags = dto.tags,
                        isFavorite = dto.isFavorite
                    )
                )
                cCount++
            }
        }
        return sCount to cCount
    }

    private fun timestampName(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
}
