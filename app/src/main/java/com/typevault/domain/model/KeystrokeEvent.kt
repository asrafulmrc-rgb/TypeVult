package com.typevault.domain.model

import kotlinx.serialization.Serializable

/**
 * Represents a single keystroke or text mutation snapshot inside a TypingSession.
 * Powers Ladder Reveal 2.0 (character-by-character playback, inter-keystroke timing,
 * scrubbing, and Diff View).
 */
@Serializable
data class KeystrokeEvent(
    val timestampMs: Long,
    val deltaMs: Long,
    val textSnapshot: String,
    val cursorPosition: Int,
    val eventType: KeystrokeEventType
)

@Serializable
enum class KeystrokeEventType {
    INSERT,
    DELETE,
    REPLACE
}
