package com.typevault.domain.model

enum class AppCategory {
    FINANCE,
    PASSWORD_MANAGER,
    MESSAGING,
    SOCIAL,
    BROWSER,
    PRODUCTIVITY,
    OTHER
}

data class AppFilterRule(
    val packageName: String,
    val appName: String,
    val category: AppCategory = AppCategory.OTHER,
    val isExcluded: Boolean = true
)
