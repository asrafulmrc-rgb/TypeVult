package com.typevault.presentation.typing

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.typevault.domain.model.SearchFilter
import com.typevault.domain.model.TypingSession
import com.typevault.domain.repository.SettingsRepository
import com.typevault.domain.repository.TypingRepository
import com.typevault.domain.usecase.SearchHistoryUseCase
import com.typevault.presentation.components.AppIconImage
import com.typevault.presentation.components.IncognitoBanner
import com.typevault.presentation.components.SwipeActionContainer
import com.typevault.presentation.components.TagChipRow
import com.typevault.presentation.components.copyToClipboard
import com.typevault.presentation.components.formatDuration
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

data class TypingUiState(
    val sessions: List<TypingSession> = emptyList(),
    val filter: SearchFilter = SearchFilter(),
    val selectedIds: Set<Long> = emptySet(),
    val isIncognito: Boolean = false
)

@HiltViewModel
class TypingHistoryViewModel @Inject constructor(
    private val typingRepository: TypingRepository,
    private val settingsRepository: SettingsRepository,
    private val searchHistoryUseCase: SearchHistoryUseCase
) : ViewModel() {

    private val filterFlow = MutableStateFlow(SearchFilter())
    private val selectedFlow = MutableStateFlow<Set<Long>>(emptySet())

    val uiState = combine(
        typingRepository.observeActiveSessions(),
        settingsRepository.observeSettings(),
        filterFlow,
        selectedFlow
    ) { sessions, settings, filter, selected ->
        TypingUiState(
            sessions = searchHistoryUseCase.filterSessions(sessions, filter),
            filter = filter,
            selectedIds = selected,
            isIncognito = settings.isIncognitoActive
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TypingUiState())

    fun updateQuery(q: String) {
        filterFlow.update { it.copy(query = q) }
    }

    fun toggleFavoritesOnly() {
        filterFlow.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    }

    fun toggleFuzzy() {
        filterFlow.update { it.copy(fuzzyEnabled = !it.fuzzyEnabled) }
    }

    fun toggleSelection(id: Long) {
        selectedFlow.update { set -> if (id in set) set - id else set + id }
    }

    fun clearSelection() {
        selectedFlow.value = emptySet()
    }

    fun toggleFavorite(session: TypingSession) {
        viewModelScope.launch { typingRepository.updateFavorite(session.id, !session.isFavorite) }
    }

    fun softDelete(id: Long) {
        viewModelScope.launch { typingRepository.softDelete(id, System.currentTimeMillis()) }
    }

    fun bulkDeleteSelected() {
        val ids = selectedFlow.value
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            ids.forEach { typingRepository.softDelete(it, now) }
            selectedFlow.value = emptySet()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TypingHistoryScreen(
    onOpenReveal: (Long) -> Unit,
    viewModel: TypingHistoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            if (state.selectedIds.isNotEmpty()) {
                TopAppBar(
                    title = { Text("${state.selectedIds.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = viewModel::clearSelection) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::bulkDeleteSelected) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete selected")
                        }
                    }
                )
            } else {
                TopAppBar(title = { Text("Typing Sessions") })
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            IncognitoBanner(state.isIncognito)

            OutlinedTextField(
                value = state.filter.query,
                onValueChange = viewModel::updateQuery,
                placeholder = { Text("Search sessions (fuzzy enabled)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            )

            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.filter.favoritesOnly,
                    onClick = viewModel::toggleFavoritesOnly,
                    label = { Text("Favorites") }
                )
                FilterChip(
                    selected = state.filter.fuzzyEnabled,
                    onClick = viewModel::toggleFuzzy,
                    label = { Text("Fuzzy Search") }
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.sessions, key = { it.id }) { session ->
                    val isSelected = session.id in state.selectedIds
                    SwipeActionContainer(
                        onSwipeFavorite = { viewModel.toggleFavorite(session) },
                        onSwipeDelete = { viewModel.softDelete(session.id) }
                    ) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (state.selectedIds.isNotEmpty()) viewModel.toggleSelection(session.id)
                                        else onOpenReveal(session.id)
                                    },
                                    onLongClick = { viewModel.toggleSelection(session.id) }
                                )
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AppIconImage(session.packageName)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(session.appName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${formatTimestamp(session.updatedAt)} • ${formatDuration(session.durationMs)} • ${session.charCount} chars",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.toggleFavorite(session) }) {
                                        Icon(
                                            if (session.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = "Favorite",
                                            tint = if (session.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = session.content,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!session.locationLabel.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.height(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(session.locationLabel, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                TagChipRow(session.tags)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                    IconButton(onClick = { onOpenReveal(session.id) }) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Ladder Reveal 2.0")
                                    }
                                    IconButton(onClick = { copyToClipboard(context, session.content) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                                    }
                                    IconButton(onClick = { shareText(context, session.content) }) {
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
}
