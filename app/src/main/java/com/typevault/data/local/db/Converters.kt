package com.typevault.data.local.db

import androidx.room.TypeConverter
import com.typevault.domain.model.KeystrokeEvent
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromKeystrokeList(list: List<KeystrokeEvent>): String = json.encodeToString(list)

    @TypeConverter
    fun toKeystrokeList(raw: String): List<KeystrokeEvent> =
        if (raw.isBlank()) emptyList() else runCatching { json.decodeFromString<List<KeystrokeEvent>>(raw) }.getOrDefault(emptyList())

    @TypeConverter
    fun fromStringList(list: List<String>): String = json.encodeToString(list)

    @TypeConverter
    fun toStringList(raw: String): List<String> =
        if (raw.isBlank()) emptyList() else runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
}
