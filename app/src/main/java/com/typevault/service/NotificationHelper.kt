package com.typevault.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.typevault.TypeVaultApp
import com.typevault.domain.repository.ClipboardRepository
import com.typevault.domain.repository.SettingsRepository
import com.typevault.presentation.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor() {
    fun showQuickAccessNotification(context: Context, isIncognito: Boolean) {
        val openIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val incognitoIntent = PendingIntent.getBroadcast(
            context, 1,
            Intent(context, NotificationActionReceiver::class.java).setAction(ACTION_TOGGLE_INCOGNITO),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val copyIntent = PendingIntent.getBroadcast(
            context, 2,
            Intent(context, NotificationActionReceiver::class.java).setAction(ACTION_COPY_LAST_CLIP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val status = if (isIncognito) "Incognito Mode ON (Paused)" else "Local Vault Active"
        val toggleLabel = if (isIncognito) "Resume Capture" else "Go Incognito"

        val notification = NotificationCompat.Builder(context, TypeVaultApp.CHANNEL_QUICK_ACCESS)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("TypeVault")
            .setContentText(status)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, toggleLabel, incognitoIntent)
            .addAction(0, "Copy Last Clip", copyIntent)
            .build()

        val nm = context.getSystemService(NotificationManager::class.java)
        nm.notify(QUICK_NOTIF_ID, notification)
    }

    fun cancelQuickAccessNotification(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.cancel(QUICK_NOTIF_ID)
    }

    companion object {
        const val QUICK_NOTIF_ID = 4041
        const val ACTION_TOGGLE_INCOGNITO = "com.typevault.ACTION_TOGGLE_INCOGNITO"
        const val ACTION_COPY_LAST_CLIP = "com.typevault.ACTION_COPY_LAST_CLIP"
    }
}

@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var clipboardRepository: ClipboardRepository
    @Inject lateinit var notificationHelper: NotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    NotificationHelper.ACTION_TOGGLE_INCOGNITO -> {
                        val current = settingsRepository.getSettings().isIncognitoActive
                        val next = !current
                        settingsRepository.setIncognitoActive(next)
                        notificationHelper.showQuickAccessNotification(context, next)
                    }
                    NotificationHelper.ACTION_COPY_LAST_CLIP -> {
                        val latest = clipboardRepository.observeActiveClips().first().firstOrNull()
                        if (latest != null) {
                            CoroutineScope(Dispatchers.Main).launch {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("TypeVault", latest.content))
                                Toast.makeText(context, "Copied latest clip", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var notificationHelper: NotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = settingsRepository.getSettings()
                if (settings.isQuickNotificationEnabled) {
                    notificationHelper.showQuickAccessNotification(context, settings.isIncognitoActive)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
