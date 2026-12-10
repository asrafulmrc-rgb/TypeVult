package com.typevault.domain.model

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class SecuritySettings(
    val isBiometricEnabled: Boolean = false,
    val isPinEnabled: Boolean = false,
    val autoLockTimeoutSeconds: Int = 60,
    val isIncognitoActive: Boolean = false,
    val isLocationTrackingEnabled: Boolean = false,
    val sessionGroupingWindowSeconds: Int = 90,
    val autoDeleteDays: Int = 0, // 0 = never
    val maxStorageMb: Int = 0,   // 0 = unlimited
    val isFloatingBubbleEnabled: Boolean = false,
    val isQuickNotificationEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isOnboardingCompleted: Boolean = false
)
