package com.typevault.domain.usecase

import com.typevault.domain.model.AppUsageStat
import com.typevault.domain.model.ClipContentType
import com.typevault.domain.model.ClipboardClip
import com.typevault.domain.model.ClipboardTypeStat
import com.typevault.domain.model.DailyVolumePoint
import com.typevault.domain.model.InsightStats
import com.typevault.domain.model.TypingSession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

class GetInsightsUseCase @Inject constructor() {

    operator fun invoke(
        sessions: List<TypingSession>,
        clips: List<ClipboardClip>,
        databaseSizeBytes: Long
    ): InsightStats {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        val totalChars = sessions.sumOf { it.charCount.toLong() }
        val avgWpm = sessions.map { it.averageWpm }.filter { it > 0f }.let { list ->
            if (list.isEmpty()) 0f else list.average().toFloat()
        }

        // Last 7 days daily volume
        val sessionsByDay = sessions.groupBy {
            Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate()
        }
        val dailyVolume = (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val daySessions = sessionsByDay[date].orEmpty()
            DailyVolumePoint(
                dayLabel = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                epochDay = date.toEpochDay(),
                charCount = daySessions.sumOf { it.charCount },
                sessionCount = daySessions.size
            )
        }

        // Top apps
        val appGroups = sessions.groupBy { it.packageName }
        val topApps = appGroups.entries.map { (pkg, list) ->
            val chars = list.sumOf { it.charCount }
            AppUsageStat(
                packageName = pkg,
                appName = list.first().appName,
                totalChars = chars,
                sessionCount = list.size,
                shareFraction = if (totalChars > 0L) chars.toFloat() / totalChars.toFloat() else 0f
            )
        }.sortedByDescending { it.totalChars }.take(6)

        // Clipboard breakdown
        val clipTotal = clips.size.coerceAtLeast(1)
        val clipboardBreakdown = ClipContentType.entries.map { type ->
            val count = clips.count { it.contentType == type }
            ClipboardTypeStat(type = type, count = count, fraction = count.toFloat() / clipTotal)
        }.filter { it.count > 0 }

        // 7x24 Activity Heatmap
        val rawGrid = Array(7) { IntArray(24) }
        var maxCell = 1
        sessions.forEach { s ->
            val zdt = Instant.ofEpochMilli(s.startedAt).atZone(zone)
            val dow = (zdt.dayOfWeek.value - 1).coerceIn(0, 6)
            val hour = zdt.hour.coerceIn(0, 23)
            rawGrid[dow][hour] += s.charCount.coerceAtLeast(1)
            if (rawGrid[dow][hour] > maxCell) maxCell = rawGrid[dow][hour]
        }
        val heatmap = rawGrid.map { row ->
            row.map { count -> count.toFloat() / maxCell.toFloat() }
        }

        return InsightStats(
            totalSessions = sessions.size,
            totalClips = clips.size,
            totalCharsTyped = totalChars,
            averageWpm = avgWpm,
            dailyVolume = dailyVolume,
            topApps = topApps,
            clipboardBreakdown = clipboardBreakdown,
            activityHeatmap = heatmap,
            databaseSizeBytes = databaseSizeBytes
        )
    }
}
