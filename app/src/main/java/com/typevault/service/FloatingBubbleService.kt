package com.typevault.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.typevault.TypeVaultApp
import com.typevault.domain.repository.ClipboardRepository
import com.typevault.presentation.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Optional floating bubble overlay (requires SYSTEM_ALERT_WINDOW) for 1-tap access
 * to the most recent clipboard clip or launching TypeVault's quick search.
 */
@AndroidEntryPoint
class FloatingBubbleService : Service() {

    @Inject lateinit var clipboardRepository: ClipboardRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var windowManager: WindowManager? = null
    private var bubbleView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, buildNotification())
        if (Settings.canDrawOverlays(this)) {
            attachBubble()
        } else {
            stopSelf()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachBubble() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 320
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
            setBackgroundColor(0xE61E1B4B.toInt())
        }

        val btn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_edit)
            setBackgroundColor(0x00000000)
            setColorFilter(0xFFFFFFFF.toInt())
            contentDescription = "Copy latest clip"
            setOnClickListener { copyLatestClip() }
        }
        container.addView(btn)

        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x; initY = params.y
                    touchX = event.rawX; touchY = event.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (event.rawX - touchX).toInt()
                    params.y = initY + (event.rawY - touchY).toInt()
                    windowManager?.updateViewLayout(container, params)
                    true
                }
                else -> false
            }
        }

        bubbleView = container
        windowManager?.addView(container, params)
    }

    private fun copyLatestClip() {
        scope.launch {
            val latest = clipboardRepository.observeActiveClips().first().firstOrNull()
            if (latest != null) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("TypeVault", latest.content))
                Toast.makeText(this@FloatingBubbleService, "Copied latest clip", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@FloatingBubbleService, "No clips yet", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, TypeVaultApp.CHANNEL_FLOATING_BUBBLE)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("TypeVault Floating Bubble")
            .setContentText("Tap bubble to copy latest clip")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        bubbleView?.let { windowManager?.removeView(it) }
        scope.cancel()
    }

    companion object {
        private const val NOTIFICATION_ID = 4042
    }
}
