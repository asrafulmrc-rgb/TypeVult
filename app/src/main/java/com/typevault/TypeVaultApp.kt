package com.typevault

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.typevault.service.SmartCleanupWorker
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class TypeVaultApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        scheduleDailyCleanup()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val quickChannel = NotificationChannel(
                CHANNEL_QUICK_ACCESS,
                "Quick Access & Incognito",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent quick-paste and Incognito mode toggle"
                setShowBadge(false)
            }
            val overlayChannel = NotificationChannel(
                CHANNEL_FLOATING_BUBBLE,
                "Floating Bubble Overlay",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps the optional floating clipboard bubble active"
                setShowBadge(false)
            }
            manager.createNotificationChannel(quickChannel)
            manager.createNotificationChannel(overlayChannel)
        }
    }

    private fun scheduleDailyCleanup() {
        val request = PeriodicWorkRequestBuilder<SmartCleanupWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "typevault_smart_cleanup",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        const val CHANNEL_QUICK_ACCESS = "typevault_quick_access"
        const val CHANNEL_FLOATING_BUBBLE = "typevault_floating_bubble"
    }
}
