package com.typevault.presentation.insights

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.typevault.domain.model.InsightStats
import com.typevault.domain.repository.ClipboardRepository
import com.typevault.domain.repository.TypingRepository
import com.typevault.domain.usecase.GetInsightsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class InsightsViewModel @Inject constructor(
    @ApplicationContext context: Context,
    typingRepository: TypingRepository,
    clipboardRepository: ClipboardRepository,
    getInsightsUseCase: GetInsightsUseCase
) : ViewModel() {
    private val dbFile = context.getDatabasePath("typevault_encrypted.db")

    val stats = combine(
        typingRepository.observeActiveSessions(),
        clipboardRepository.observeActiveClips()
    ) { sessions, clips ->
        val sizeBytes = if (dbFile.exists()) dbFile.length() else 0L
        getInsightsUseCase(sessions, clips, sizeBytes)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InsightStats())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    onOpenLocationIntelligence: () -> Unit,
    viewModel: InsightsViewModel = hiltViewModel()
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Insights & Analytics") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiCard("Sessions", "${stats.totalSessions}", Modifier.weight(1f))
                KpiCard("Clips", "${stats.totalClips}", Modifier.weight(1f))
                KpiCard("Avg WPM", "${"%.0f".format(stats.averageWpm)}", Modifier.weight(1f))
            }

            Button(onClick = onOpenLocationIntelligence, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.LocationOn, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Location Intelligence & Timeline")
            }

            // 7-day Volume
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("7-Day Typing Volume", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    val maxChars = (stats.dailyVolume.maxOfOrNull { it.charCount } ?: 1).coerceAtLeast(1)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        stats.dailyVolume.forEach { day ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val barHeight = ((day.charCount.toFloat() / maxChars) * 70f).coerceAtLeast(4f)
                                Box(
                                    modifier = Modifier
                                        .size(width = 20.dp, height = barHeight.dp)
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(day.dayLabel, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Most used apps
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Most Used Apps", style = MaterialTheme.typography.titleMedium)
                    if (stats.topApps.isEmpty()) {
                        Text("No typing data yet.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        stats.topApps.forEach { app ->
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(app.appName, style = MaterialTheme.typography.bodyMedium)
                                    Text("${app.totalChars} chars", style = MaterialTheme.typography.labelMedium)
                                }
                                LinearProgressIndicator(
                                    progress = { app.shareFraction.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }
            }

            // Activity Heatmap (7x24)
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Activity Heatmap (Mon-Sun / 24h)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    stats.activityHeatmap.forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            row.forEach { intensity ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(
                                                alpha = if (intensity <= 0f) 0.08f else (0.25f + intensity * 0.75f)
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.labelMedium)
        }
    }
}
