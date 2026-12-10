package com.typevault.domain.model

data class SearchFilter(
    val query: String = "",
    val fuzzyEnabled: Boolean = true,
    val packageName: String? = null,
    val startTimeMs: Long? = null,
    val endTimeMs: Long? = null,
    val tag: String? = null,
    val folderId: Long? = null,
    val favoritesOnly: Boolean = false,
    val nearLatitude: Double? = null,
    val nearLongitude: Double? = null,
    val radiusMeters: Double = 500.0
)
