package com.typevault.domain.model

data class DailyVolumePoint(
    val dayLabel: String,
    val epochDay: Long,
    val charCount: Int,
    val sessionCount: Int
)

data class AppUsageStat(
    val packageName: String,
    val appName: String,
    val totalChars: Int,
    val sessionCount: Int,
    val shareFraction: Float
)

data class ClipboardTypeStat(
    val type: ClipContentType,
    val count: Int,
    val fraction: Float
)

data class InsightStats(
    val totalSessions: Int = 0,
    val totalClips: Int = 0,
    val totalCharsTyped: Long = 0L,
    val averageWpm: Float = 0f,
    val dailyVolume: List<DailyVolumePoint> = emptyList(),
    val topApps: List<AppUsageStat> = emptyList(),
    val clipboardBreakdown: List<ClipboardTypeStat> = emptyList(),
    /** 7 rows (Mon..Sun) x 24 columns (hours 0..23) normalized 0f..1f */
    val activityHeatmap: List<List<Float>> = List(7) { List(24) { 0f } },
    val databaseSizeBytes: Long = 0L
)
