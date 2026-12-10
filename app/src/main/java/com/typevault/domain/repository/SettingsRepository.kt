package com.typevault.domain.repository

import com.typevault.domain.model.SecuritySettings
import com.typevault.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeSettings(): Flow<SecuritySettings>
    suspend fun getSettings(): SecuritySettings
    suspend fun setBiometricEnabled(enabled: Boolean)
    suspend fun setPinEnabled(enabled: Boolean, pinHash: String?)
    suspend fun verifyPin(pin: String): Boolean
    suspend fun setAutoLockTimeout(seconds: Int)
    suspend fun setIncognitoActive(active: Boolean)
    suspend fun setLocationTrackingEnabled(enabled: Boolean)
    suspend fun setSessionGroupingWindow(seconds: Int)
    suspend fun setAutoDeleteDays(days: Int)
    suspend fun setMaxStorageMb(mb: Int)
    suspend fun setFloatingBubbleEnabled(enabled: Boolean)
    suspend fun setQuickNotificationEnabled(enabled: Boolean)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setOnboardingCompleted(completed: Boolean)
}
