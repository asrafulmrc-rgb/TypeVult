package com.typevault.domain.usecase

import com.typevault.domain.model.ClipboardClip
import com.typevault.domain.model.SearchFilter
import com.typevault.domain.model.TypingSession
import javax.inject.Inject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Provides full-text + fuzzy Levenshtein search along with multi-facet filtering
 * by app, date range, tag, folder, favorites, and geographic radius.
 */
class SearchHistoryUseCase @Inject constructor() {

    fun filterSessions(sessions: List<TypingSession>, filter: SearchFilter): List<TypingSession> {
        return sessions.filter { s ->
            val matchesQuery = matchesText(s.content, s.appName, s.tags, filter.query, filter.fuzzyEnabled)
            val matchesApp = filter.packageName == null || s.packageName == filter.packageName
            val matchesStart = filter.startTimeMs == null || s.updatedAt >= filter.startTimeMs
            val matchesEnd = filter.endTimeMs == null || s.updatedAt <= filter.endTimeMs
            val matchesTag = filter.tag == null || s.tags.contains(filter.tag)
            val matchesFolder = filter.folderId == null || s.folderId == filter.folderId
            val matchesFav = !filter.favoritesOnly || s.isFavorite
            val matchesGeo = if (filter.nearLatitude != null && filter.nearLongitude != null) {
                s.latitude != null && s.longitude != null &&
                    haversineMeters(filter.nearLatitude, filter.nearLongitude, s.latitude, s.longitude) <= filter.radiusMeters
            } else true

            matchesQuery && matchesApp && matchesStart && matchesEnd &&
                matchesTag && matchesFolder && matchesFav && matchesGeo
        }
    }

    fun filterClips(clips: List<ClipboardClip>, filter: SearchFilter): List<ClipboardClip> {
        return clips.filter { c ->
            val matchesQuery = matchesText(c.content, c.sourceAppName.orEmpty(), c.tags, filter.query, filter.fuzzyEnabled)
            val matchesApp = filter.packageName == null || c.sourcePackageName == filter.packageName
            val matchesStart = filter.startTimeMs == null || c.copiedAt >= filter.startTimeMs
            val matchesEnd = filter.endTimeMs == null || c.copiedAt <= filter.endTimeMs
            val matchesTag = filter.tag == null || c.tags.contains(filter.tag)
            val matchesFolder = filter.folderId == null || c.folderId == filter.folderId
            val matchesFav = !filter.favoritesOnly || c.isFavorite

            matchesQuery && matchesApp && matchesStart && matchesEnd &&
                matchesTag && matchesFolder && matchesFav
        }
    }

    private fun matchesText(
        content: String,
        appName: String,
        tags: List<String>,
        query: String,
        fuzzy: Boolean
    ): Boolean {
        if (query.isBlank()) return true
        val q = query.trim().lowercase()
        if (content.lowercase().contains(q) ||
            appName.lowercase().contains(q) ||
            tags.any { it.lowercase().contains(q) }
        ) {
            return true
        }
        if (!fuzzy || q.length < 3) return false

        val words = content.lowercase().split(Regex("\\W+")).filter { it.length >= 3 }
        val maxDist = if (q.length <= 5) 1 else 2
        return words.any { w ->
            kotlin.math.abs(w.length - q.length) <= maxDist && levenshtein(w, q) <= maxDist
        }
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = i - 1
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev else 1 + min(prev, min(dp[j], dp[j - 1]))
                prev = temp
            }
        }
        return dp[b.length]
    }

    companion object {
        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            return r * 2 * atan2(sqrt(a), sqrt(1 - a))
        }
    }
}
