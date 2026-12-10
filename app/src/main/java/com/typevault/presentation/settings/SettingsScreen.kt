package com.typevault.presentation.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.typevault.domain.model.SecuritySettings
import com.typevault.domain.model.ThemeMode
import com.typevault.domain.repository.ClipboardRepository
import com.typevault.domain.repository.SettingsRepository
import com.typevault.domain.repository.TypingRepository
import com.typevault.domain.usecase.ExportImportUseCase
import com.typevault.service.FloatingBubbleService
import com.typevault.service.NotificationHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val typingRepository: TypingRepository,
    private val clipboardRepository: ClipboardRepository,
    private val exportImportUseCase: ExportImportUseCase,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    val settings = settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SecuritySettings())

    fun setBiometric(enabled: Boolean) = viewModelScope.launch { settingsRepository.setBiometricEnabled(enabled) }
    fun setPin(pin: String) = viewModelScope.launch { settingsRepository.setPinEnabled(true, pin) }
    fun disablePin() = viewModelScope.launch { settingsRepository.setPinEnabled(false, null) }
    fun setIncognito(active: Boolean) = viewModelScope.launch {
        settingsRepository.setIncognitoActive(active)
        if (settings.value.isQuickNotificationEnabled) {
            notificationHelper.showQuickAccessNotification(context, active)
        }
    }
    fun setLocation(enabled: Boolean) = viewModelScope.launch { settingsRepository.setLocationTrackingEnabled(enabled) }
    fun setAutoDeleteDays(days: Int) = viewModelScope.launch { settingsRepository.setAutoDeleteDays(days) }
    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }

    fun setQuickNotification(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setQuickNotificationEnabled(enabled)
        if (enabled) notificationHelper.showQuickAccessNotification(context, settings.value.isIncognitoActive)
        else notificationHelper.cancelQuickAccessNotification(context)
    }

    fun setFloatingBubble(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setFloatingBubbleEnabled(enabled)
        val intent = Intent(context, FloatingBubbleService::class.java)
        if (enabled && Settings.canDrawOverlays(context)) {
            context.startForegroundService(intent)
        } else {
            context.stopService(intent)
        }
    }

    fun exportPlainText(onFileReady: (Uri) -> Unit) = viewModelScope.launch {
        val file = exportImportUseCase.exportPlainText(
            typingRepository.getAllActiveSnapshot(),
            clipboardRepository.getAllActiveSnapshot()
        )
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        onFileReady(uri)
    }

    fun exportEncryptedZip(password: String, onFileReady: (Uri) -> Unit) = viewModelScope.launch {
        val file = exportImportUseCase.exportEncryptedZip(
            typingRepository.getAllActiveSnapshot(),
            clipboardRepository.getAllActiveSnapshot(),
            password
        )
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        onFileReady(uri)
    }

    fun importJson(rawJson: String, onComplete: (Int, Int) -> Unit) = viewModelScope.launch {
        val (s, c) = exportImportUseCase.importFromJsonString(rawJson)
        onComplete(s, c)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenRecycleBin: () -> Unit,
    onOpenExcludedApps: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showPinDialog by remember { mutableStateOf(false) }
    var showZipDialog by remember { mutableStateOf(false) }
    var pinDraft by remember { mutableStateOf("") }
    var zipPassword by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val raw = context.contentResolver.openInputStream(it)?.bufferedReader()?.readText() ?: return@let
            viewModel.importJson(raw) { sessions, clips ->
                Toast.makeText(context, "Imported $sessions sessions & $clips clips", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun shareUri(uri: Uri, mime: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export TypeVault"))
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Settings") }) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
        ) {
            SectionHeader("Security & Privacy")
            ListItem(
                headlineContent = { Text("Incognito Mode") },
                supportingContent = { Text("Pause all typing and clipboard capture") },
                trailingContent = { Switch(checked = s.isIncognitoActive, onCheckedChange = viewModel::setIncognito) }
            )
            ListItem(
                headlineContent = { Text("Biometric Unlock") },
                supportingContent = { Text("Require fingerprint/face when opening") },
                trailingContent = { Switch(checked = s.isBiometricEnabled, onCheckedChange = viewModel::setBiometric) }
            )
            ListItem(
                headlineContent = { Text(if (s.isPinEnabled) "Vault PIN Enabled" else "Set Vault PIN") },
                supportingContent = { Text("PBKDF2-HMAC-SHA256 protected fallback PIN") },
                modifier = Modifier.clickable {
                    if (s.isPinEnabled) viewModel.disablePin() else showPinDialog = true
                }
            )
            ListItem(
                headlineContent = { Text("Excluded Apps") },
                supportingContent = { Text("Choose apps never monitored by TypeVault") },
                modifier = Modifier.clickable(onClick = onOpenExcludedApps)
            )
            ListItem(
                headlineContent = { Text("Location Tracking") },
                supportingContent = { Text("Tag typing sessions with current place") },
                trailingContent = { Switch(checked = s.isLocationTrackingEnabled, onCheckedChange = viewModel::setLocation) }
            )

            HorizontalDivider()
            SectionHeader("Productivity & Overlays")
            ListItem(
                headlineContent = { Text("Quick-Access Notification") },
                supportingContent = { Text("Copy last clip or toggle Incognito from shade") },
                trailingContent = { Switch(checked = s.isQuickNotificationEnabled, onCheckedChange = viewModel::setQuickNotification) }
            )
            ListItem(
                headlineContent = { Text("Floating Bubble Overlay") },
                supportingContent = { Text("Requires Draw Over Other Apps permission") },
                trailingContent = {
                    Switch(
                        checked = s.isFloatingBubbleEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !Settings.canDrawOverlays(context)) {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                            } else {
                                viewModel.setFloatingBubble(enabled)
                            }
                        }
                    )
                }
            )

            HorizontalDivider()
            SectionHeader("Cleanup, Backup & Theme")
            ListItem(
                headlineContent = { Text("Recycle Bin (30-Day Retention)") },
                supportingContent = { Text("Restore or securely overwrite deleted items") },
                modifier = Modifier.clickable(onClick = onOpenRecycleBin)
            )
            ListItem(
                headlineContent = { Text("Auto-Delete After 90 Days") },
                supportingContent = { Text(if (s.autoDeleteDays > 0) "Enabled (${s.autoDeleteDays} days)" else "Disabled") },
                trailingContent = {
                    Switch(
                        checked = s.autoDeleteDays > 0,
                        onCheckedChange = { viewModel.setAutoDeleteDays(if (it) 90 else 0) }
                    )
                }
            )
            ListItem(
                headlineContent = { Text("Export Encrypted ZIP (AES-256)") },
                modifier = Modifier.clickable { showZipDialog = true }
            )
            ListItem(
                headlineContent = { Text("Export Plain Text") },
                modifier = Modifier.clickable {
                    viewModel.exportPlainText { uri -> shareUri(uri, "text/plain") }
                }
            )
            ListItem(
                headlineContent = { Text("Import Backup (JSON)") },
                modifier = Modifier.clickable { importLauncher.launch(arrayOf("application/json", "*/*")) }
            )
            ListItem(
                headlineContent = { Text("Theme: ${s.themeMode.name}") },
                supportingContent = { Text("Tap to cycle System / Light / Dark") },
                modifier = Modifier.clickable {
                    val next = when (s.themeMode) {
                        ThemeMode.SYSTEM -> ThemeMode.LIGHT
                        ThemeMode.LIGHT -> ThemeMode.DARK
                        ThemeMode.DARK -> ThemeMode.SYSTEM
                    }
                    viewModel.setTheme(next)
                }
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set Vault PIN") },
            text = {
                OutlinedTextField(
                    value = pinDraft,
                    onValueChange = { pinDraft = it },
                    label = { Text("4-8 digit PIN") },
                    visualTransformation = PasswordVisualTransformation()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pinDraft.length >= 4) {
                        viewModel.setPin(pinDraft)
                        pinDraft = ""
                        showPinDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }

    if (showZipDialog) {
        AlertDialog(
            onDismissRequest = { showZipDialog = false },
            title = { Text("Encrypt Export ZIP") },
            text = {
                OutlinedTextField(
                    value = zipPassword,
                    onValueChange = { zipPassword = it },
                    label = { Text("Archive password") },
                    visualTransformation = PasswordVisualTransformation()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (zipPassword.isNotBlank()) {
                        viewModel.exportEncryptedZip(zipPassword) { uri -> shareUri(uri, "application/zip") }
                        zipPassword = ""
                        showZipDialog = false
                    }
                }) { Text("Export") }
            },
            dismissButton = { TextButton(onClick = { showZipDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    )
}
