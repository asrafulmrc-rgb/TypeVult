package com.typevault.presentation.clips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.typevault.domain.model.ClipboardClip
import com.typevault.domain.model.SearchFilter
import com.typevault.domain.repository.ClipboardRepository
import com.typevault.domain.repository.SettingsRepository
import com.typevault.domain.usecase.RecordClipboardClipUseCase
import com.typevault.domain.usecase.SearchHistoryUseCase
import com.typevault.domain.usecase.SmartCleanupUseCase
import com.typevault.presentation.components.IncognitoBanner
import com.typevault.presentation.components.SwipeActionContainer
import com.typevault.presentation.components.copyToClipboard
import com.typevault.presentation.components.formatTimestamp
import com.typevault.presentation.components.shareText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ClipsUiState(
    val clips: List<ClipboardClip> = emptyList(),
    val filter: SearchFilter = SearchFilter(),
    val isIncognito: Boolean = false
)

@HiltViewModel
class ClipsViewModel @Inject constructor(
    private val clipboardRepository: ClipboardRepository,
    private val settingsRepository: SettingsRepository,
    private val searchHistoryUseCase: SearchHistoryUseCase,
    private val smartCleanupUseCase: SmartCleanupUseCase
) : ViewModel() {

    private val filterFlow = MutableStateFlow(SearchFilter())

    val uiState = combine(
        clipboardRepository.observeActiveClips(),
        settingsRepository.observeSettings(),
        filterFlow
    ) { clips, settings, filter ->
        ClipsUiState(
            clips = searchHistoryUseCase.filterClips(clips, filter),
            filter = filter,
            isIncognito = settings.isIncognitoActive
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ClipsUiState())

    fun updateQuery(q: String) { filterFlow.update { it.copy(query = q) } }
    fun toggleFavoritesOnly() { filterFlow.update { it.copy(favoritesOnly = !it.favoritesOnly) } }
    fun toggleFavorite(clip: ClipboardClip) {
        viewModelScope.launch { clipboardRepository.updateFavorite(clip.id, !clip.isFavorite) }
    }
    fun softDelete(id: Long) {
        viewModelScope.launch { clipboardRepository.softDelete(id, System.currentTimeMillis()) }
    }
    fun editClip(clip: ClipboardClip, newText: String) {
        viewModelScope.launch {
            clipboardRepository.updateContent(
                clip.id,
                newText,
                RecordClipboardClipUseCase.sha256(newText)
            )
        }
    }
    fun mergeDuplicates() {
        viewModelScope.launch { smartCleanupUseCase.findAndMergeDuplicateClips() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipsScreen(
    viewModel: ClipsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editingClip by remember { mutableStateOf<ClipboardClip?>(null) }
    var editDraft by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Clipboard Clips") },
                actions = {
                    IconButton(onClick = viewModel::mergeDuplicates) {
                        Icon(Icons.Default.CleaningServices, contentDescription = "Merge Duplicates")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            IncognitoBanner(state.isIncognito)

            OutlinedTextField(
                value = state.filter.query,
                onValueChange = viewModel::updateQuery,
                placeholder = { Text("Search clipboard history...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            )

            Row(Modifier.padding(horizontal = 16.dp)) {
                FilterChip(
                    selected = state.filter.favoritesOnly,
                    onClick = viewModel::toggleFavoritesOnly,
                    label = { Text("Favorites") }
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.clips, key = { it.id }) { clip ->
                    SwipeActionContainer(
                        onSwipeFavorite = { viewModel.toggleFavorite(clip) },
                        onSwipeDelete = { viewModel.softDelete(clip.id) }
                    ) {
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AssistChip(onClick = {}, label = { Text(clip.contentType.name) })
                                    Text(
                                        "${clip.sourceAppName ?: "Clipboard"} • ${formatTimestamp(clip.copiedAt)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(clip.content, style = MaterialTheme.typography.bodyLarge, maxLines = 5, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(6.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { viewModel.toggleFavorite(clip) }) {
                                        Icon(
                                            if (clip.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = "Favorite"
                                        )
                                    }
                                    IconButton(onClick = { editingClip = clip; editDraft = clip.content }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit")
                                    }
                                    IconButton(onClick = { copyToClipboard(context, clip.content) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                                    }
                                    IconButton(onClick = { shareText(context, clip.content) }) {
                                        Icon(Icons.Default.Share, contentDescription = "Share")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingClip?.let { clip ->
        AlertDialog(
            onDismissRequest = { editingClip = null },
            title = { Text("Edit Clip") },
            text = {
                OutlinedTextField(value = editDraft, onValueChange = { editDraft = it }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.editClip(clip, editDraft)
                    editingClip = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingClip = null }) { Text("Cancel") }
            }
        )
    }
}
