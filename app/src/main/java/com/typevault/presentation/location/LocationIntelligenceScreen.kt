package com.typevault.presentation.location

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.typevault.data.location.LocationTracker
import com.typevault.domain.model.TypingSession
import com.typevault.domain.repository.TypingRepository
import com.typevault.domain.usecase.SearchHistoryUseCase
import com.typevault.presentation.components.formatTimestamp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlaceCluster(
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val sessions: List<TypingSession>
)

@HiltViewModel
class LocationIntelligenceViewModel @Inject constructor(
    typingRepository: TypingRepository,
    val locationTracker: LocationTracker
) : ViewModel() {

    val clusters = typingRepository.observeActiveSessions().map { list ->
        list.filter { it.latitude != null && it.longitude != null }
            .groupBy { it.locationLabel ?: "${"%.3f".format(it.latitude)}, ${"%.3f".format(it.longitude)}" }
            .map { (label, items) ->
                PlaceCluster(
                    label = label,
                    latitude = items.first().latitude!!,
                    longitude = items.first().longitude!!,
                    sessions = items
                )
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationIntelligenceScreen(
    onBack: () -> Unit,
    onOpenReveal: (Long) -> Unit,
    viewModel: LocationIntelligenceViewModel = hiltViewModel()
) {
    val clusters by viewModel.clusters.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var nearbySessions by remember { mutableStateOf<List<TypingSession>?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Location Intelligence") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        val loc = viewModel.locationTracker.getCurrentLocationWithLabel()
                        if (loc != null) {
                            val all = clusters.flatMap { it.sessions }
                            nearbySessions = all.filter {
                                SearchHistoryUseCase.haversineMeters(loc.first, loc.second, it.latitude!!, it.longitude!!) <= 500.0
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = null)
                Text("  What did I type near this place? (500m)")
            }

            Spacer(Modifier.height(12.dp))

            val displayed = nearbySessions
            if (displayed != null) {
                Text("Nearby Sessions (${displayed.size})", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(displayed) { s ->
                        Card(onClick = { onOpenReveal(s.id) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text("${s.appName} • ${formatTimestamp(s.startedAt)}", style = MaterialTheme.typography.labelMedium)
                                Text(s.content, maxLines = 3, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(clusters) { cluster ->
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(cluster.label, style = MaterialTheme.typography.titleMedium)
                                Text("${cluster.sessions.size} typing sessions recorded here", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.height(6.dp))
                                cluster.sessions.take(3).forEach { s ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${s.appName}: ${s.content.take(36)}", style = MaterialTheme.typography.bodySmall)
                                        Text(formatTimestamp(s.startedAt), style = MaterialTheme.typography.labelSmall)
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
