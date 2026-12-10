package com.typevault.domain.model

enum class FolderRuleType {
    MANUAL,
    PACKAGE_NAME,
    TAG,
    KEYWORD
}

data class SmartFolder(
    val id: Long = 0L,
    val name: String,
    val iconName: String = "folder",
    val colorHex: Long = 0xFF4F46E5,
    val ruleType: FolderRuleType = FolderRuleType.MANUAL,
    val ruleValue: String = ""
)
