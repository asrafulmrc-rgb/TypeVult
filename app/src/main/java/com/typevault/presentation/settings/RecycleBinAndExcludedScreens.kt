package com.typevault.presentation.settings

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.typevault.domain.model.AppFilterRule
import com.typevault.domain.repository.ClipboardRepository
import com.typevault.domain.repository.FolderAndFilterRepository
import com.typevault.domain.repository.TypingRepository
import com.typevault.presentation.components.AppIconImage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RecycleBinViewModel @Inject constructor(
    private val typingRepository: TypingRepository,
    private val clipboardRepository: ClipboardRepository
) : ViewModel() {
    val deletedSessions = typingRepository.observeDeletedSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val deletedClips = clipboardRepository.observeDeletedClips()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun restoreSession(id: Long) = viewModelScope.launch { typingRepository.restoreFromTrash(id) }
    fun secureDeleteSession(id: Long) = viewModelScope.launch { typingRepository.secureDeletePermanently(id) }
    fun restoreClip(id: Long) = viewModelScope.launch { clipboardRepository.restoreFromTrash(id) }
    fun secureDeleteClip(id: Long) = viewModelScope.launch { clipboardRepository.secureDeletePermanently(id) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecycleBinScreen(onBack: () -> Unit, viewModel: RecycleBinViewModel = hiltViewModel()) {
    val sessions by viewModel.deletedSessions.collectAsStateWithLifecycle()
    val clips by viewModel.deletedClips.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recycle Bin") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(sessions, key = { "s_${it.id}" }) { s ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("Session: ${s.appName}")
                            Text(s.content.take(60))
                        }
                        IconButton(onClick = { viewModel.restoreSession(s.id) }) { Icon(Icons.Default.Restore, contentDescription = "Restore") }
                        IconButton(onClick = { viewModel.secureDeleteSession(s.id) }) { Icon(Icons.Default.DeleteForever, contentDescription = "Secure Delete") }
                    }
                }
            }
            items(clips, key = { "c_${it.id}" }) { c ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("Clip: ${c.sourceAppName ?: "Clipboard"}")
                            Text(c.content.take(60))
                        }
                        IconButton(onClick = { viewModel.restoreClip(c.id) }) { Icon(Icons.Default.Restore, contentDescription = "Restore") }
                        IconButton(onClick = { viewModel.secureDeleteClip(c.id) }) { Icon(Icons.Default.DeleteForever, contentDescription = "Secure Delete") }
                    }
                }
            }
        }
    }
}

@HiltViewModel
class ExcludedAppsViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val folderAndFilterRepository: FolderAndFilterRepository
) : ViewModel() {

    private val installedApps: List<Pair<String, String>> = run {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .map { it.packageName to pm.getApplicationLabel(it).toString() }
            .sortedBy { it.second }
    }

    val appRules = folderAndFilterRepository.observeExcludedApps().map { rules ->
        val map = rules.associateBy { it.packageName }
        installedApps.map { (pkg, name) ->
            map[pkg] ?: AppFilterRule(packageName = pkg, appName = name, isExcluded = false)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleExcluded(rule: AppFilterRule) {
        viewModelScope.launch {
            folderAndFilterRepository.setAppExcluded(rule.copy(isExcluded = !rule.isExcluded))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExcludedAppsScreen(onBack: () -> Unit, viewModel: ExcludedAppsViewModel = hiltViewModel()) {
    val rules by viewModel.appRules.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Excluded Apps") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            items(rules, key = { it.packageName }) { rule ->
                ListItem(
                    leadingContent = { AppIconImage(rule.packageName) },
                    headlineContent = { Text(rule.appName) },
                    supportingContent = { Text(rule.packageName) },
                    trailingContent = {
                        Switch(checked = rule.isExcluded, onCheckedChange = { viewModel.toggleExcluded(rule) })
                    }
                )
            }
        }
    }
}
