package com.typevault.presentation

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typevault.domain.model.SecuritySettings
import com.typevault.domain.repository.SettingsRepository
import com.typevault.presentation.lock.LockScreen
import com.typevault.presentation.navigation.TypeVaultNavGraph
import com.typevault.presentation.theme.TypeVaultTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository

    private var isUnlocked by mutableStateOf(false)
    private var lastBackgroundTimestampMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Prevent screenshots & app switcher previews of sensitive typed history
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                lastBackgroundTimestampMs = System.currentTimeMillis()
            }

            override fun onStart(owner: LifecycleOwner) {
                if (lastBackgroundTimestampMs > 0L) {
                    isUnlocked = false
                }
            }
        })

        setContent {
            val settings by settingsRepository.observeSettings()
                .collectAsStateWithLifecycle(initialValue = SecuritySettings())

            TypeVaultTheme(themeMode = settings.themeMode) {
                val requiresLock = (settings.isBiometricEnabled || settings.isPinEnabled) && !isUnlocked
                if (requiresLock && settings.isOnboardingCompleted) {
                    LockScreen(
                        isBiometricEnabled = settings.isBiometricEnabled,
                        isPinEnabled = settings.isPinEnabled,
                        onUnlocked = { isUnlocked = true }
                    )
                } else {
                    TypeVaultNavGraph(isOnboardingCompleted = settings.isOnboardingCompleted)
                }
            }
        }
    }
}
