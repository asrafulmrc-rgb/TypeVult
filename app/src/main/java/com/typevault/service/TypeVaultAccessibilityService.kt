package com.typevault.service

import android.accessibilityservice.AccessibilityService
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.text.InputType
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.typevault.data.location.LocationTracker
import com.typevault.domain.usecase.RecordClipboardClipUseCase
import com.typevault.domain.usecase.RecordTypingEventUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Core AccessibilityService for TypeVault.
 *
 * Security & Privacy Guarantees:
 * 1. Completely ignores password, PIN, and sensitive input fields via both
 *    AccessibilityNodeInfo.isPassword and InputType variation bitmasks.
 * 2. Ignores events from TypeVault itself and any user-excluded apps.
 * 3. Respects Incognito Mode (zero persistence when active).
 * 4. Monitors ClipboardManager changes and records unique clips locally.
 */
@AndroidEntryPoint
class TypeVaultAccessibilityService : AccessibilityService() {

    @Inject lateinit var recordTypingEventUseCase: RecordTypingEventUseCase
    @Inject lateinit var recordClipboardClipUseCase: RecordClipboardClipUseCase
    @Inject lateinit var locationTracker: LocationTracker

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var clipboardManager: ClipboardManager
    private var currentForegroundPackage: String? = null
    private var lastClipSignature: String? = null

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        val clip = clipboardManager.primaryClip ?: return@OnPrimaryClipChangedListener
        if (clip.itemCount <= 0) return@OnPrimaryClipChangedListener

        // Android 13+ (API 33): Respect EXTRA_IS_SENSITIVE flag on clipboard items (e.g. passwords from password managers)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val isSensitive = clip.description?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
            if (isSensitive) return@OnPrimaryClipChangedListener
        }

        val text = clip.getItemAt(0).coerceToText(this)?.toString() ?: return@OnPrimaryClipChangedListener
        if (text.isBlank() || text == lastClipSignature) return@OnPrimaryClipChangedListener
        lastClipSignature = text

        val pkg = currentForegroundPackage
        val appName = pkg?.let { resolveAppName(it) }
        serviceScope.launch {
            recordClipboardClipUseCase(
                content = text,
                sourcePackageName = pkg,
                sourceAppName = appName
            )
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboardManager.addPrimaryClipChangedListener(clipListener)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            currentForegroundPackage = pkg
            return
        }

        // Never record typing inside TypeVault itself (e.g. PIN entry, search, notes)
        if (pkg == packageName) return

        if (event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
            val source = event.source
            if (isSensitiveField(event, source)) {
                source?.recycle()
                return
            }

            val fullText = extractCurrentText(event, source)
            val cursorPos = event.fromIndex + event.addedCount
            source?.recycle()

            if (fullText.isNullOrBlank()) return
            val appName = resolveAppName(pkg)

            serviceScope.launch {
                recordTypingEventUseCase(
                    packageName = pkg,
                    appName = appName,
                    newText = fullText,
                    cursorPosition = cursorPos.coerceIn(0, fullText.length),
                    locationProvider = { locationTracker.getCurrentLocationWithLabel() }
                )
            }
        }
    }

    /**
     * Multi-layered check to guarantee passwords, PINs, and masked fields are NEVER captured.
     */
    private fun isSensitiveField(event: AccessibilityEvent, node: AccessibilityNodeInfo?): Boolean {
        if (event.isPassword) return true
        if (node != null) {
            if (node.isPassword) return true
            val inputType = node.inputType
            val variation = inputType and InputType.TYPE_MASK_VARIATION
            val isPasswordVariation = variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            if (isPasswordVariation) return true

            val hint = node.hintText?.toString()?.lowercase().orEmpty()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            if (hint.contains("password") || hint.contains("passcode") || hint.contains("pin code") ||
                viewId.contains("password") || viewId.contains("pin_input") || viewId.contains("cvv")
            ) {
                return true
            }
        }
        return false
    }

    private fun extractCurrentText(event: AccessibilityEvent, node: AccessibilityNodeInfo?): String? {
        val nodeText = node?.text?.toString()
        if (!nodeText.isNullOrEmpty()) return nodeText
        return event.text.firstOrNull()?.toString()
    }

    private fun resolveAppName(pkg: String): String {
        return runCatching {
            val ai = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(pkg, 0)
            }
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::clipboardManager.isInitialized) {
            clipboardManager.removePrimaryClipChangedListener(clipListener)
        }
        serviceScope.cancel()
    }
}
