package com.typevault.domain.usecase

import com.typevault.domain.model.KeystrokeEvent
import com.typevault.domain.model.KeystrokeEventType
import com.typevault.domain.model.TypingSession
import com.typevault.domain.repository.FolderAndFilterRepository
import com.typevault.domain.repository.SettingsRepository
import com.typevault.domain.repository.TypingRepository
import javax.inject.Inject
import kotlin.math.max

/**
 * Intelligent Session Grouping:
 * Merges continuous typing events in the same app within the configured grouping window
 * into a single TypingSession, tracking keystroke deltas and WPM for Ladder Reveal 2.0.
 */
class RecordTypingEventUseCase @Inject constructor(
    private val typingRepository: TypingRepository,
    private val folderAndFilterRepository: FolderAndFilterRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(
        packageName: String,
        appName: String,
        newText: String,
        cursorPosition: Int,
        timestampMs: Long = System.currentTimeMillis(),
        locationProvider: (suspend () -> Triple<Double, Double, String?>?)? = null
    ) {
        if (newText.isBlank()) return

        val settings = settingsRepository.getSettings()
        if (settings.isIncognitoActive) return
        if (folderAndFilterRepository.isPackageExcluded(packageName)) return

        val groupingWindowMs = settings.sessionGroupingWindowSeconds * 1000L
        val latest = typingRepository.getLatestSessionForPackage(packageName)

        if (latest != null && (timestampMs - latest.updatedAt) <= groupingWindowMs) {
            if (latest.content == newText) return

            val lastEventTime = latest.keystrokeEvents.lastOrNull()?.timestampMs ?: latest.updatedAt
            val deltaMs = max(0L, timestampMs - lastEventTime)
            val eventType = when {
                newText.length > latest.content.length -> KeystrokeEventType.INSERT
                newText.length < latest.content.length -> KeystrokeEventType.DELETE
                else -> KeystrokeEventType.REPLACE
            }
            val event = KeystrokeEvent(
                timestampMs = timestampMs,
                deltaMs = deltaMs,
                textSnapshot = newText,
                cursorPosition = cursorPosition,
                eventType = eventType
            )
            // Cap stored keystroke events per session at 2,500 to keep DB lean
            val updatedEvents = (latest.keystrokeEvents + event).takeLast(2500)
            val durationMs = max(1000L, timestampMs - latest.startedAt)
            val wordCount = countWords(newText)
            val minutes = durationMs / 60_000f
            val wpm = if (minutes > 0f) (newText.length / 5f) / minutes else 0f

            typingRepository.upsertSession(
                latest.copy(
                    content = newText,
                    keystrokeEvents = updatedEvents,
                    updatedAt = timestampMs,
                    durationMs = durationMs,
                    charCount = newText.length,
                    wordCount = wordCount,
                    averageWpm = wpm.coerceIn(0f, 250f)
                )
            )
        } else {
            val loc = if (settings.isLocationTrackingEnabled) locationProvider?.invoke() else null
            val initialEvent = KeystrokeEvent(
                timestampMs = timestampMs,
                deltaMs = 0L,
                textSnapshot = newText,
                cursorPosition = cursorPosition,
                eventType = KeystrokeEventType.INSERT
            )
            val session = TypingSession(
                packageName = packageName,
                appName = appName,
                content = newText,
                keystrokeEvents = listOf(initialEvent),
                startedAt = timestampMs,
                updatedAt = timestampMs,
                durationMs = 1000L,
                charCount = newText.length,
                wordCount = countWords(newText),
                averageWpm = 0f,
                latitude = loc?.first,
                longitude = loc?.second,
                locationLabel = loc?.third
            )
            typingRepository.upsertSession(session)
        }
    }

    private fun countWords(text: String): Int {
        return text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    }
}
