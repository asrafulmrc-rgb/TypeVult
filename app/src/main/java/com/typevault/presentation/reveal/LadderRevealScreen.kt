package com.typevault.presentation.reveal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.typevault.domain.model.TypingSession
import com.typevault.domain.repository.TypingRepository
import com.typevault.domain.usecase.ComputeDiffUseCase
import com.typevault.domain.usecase.DiffOp
import com.typevault.domain.usecase.DiffSegment
import com.typevault.presentation.components.copyToClipboard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LadderRevealViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val typingRepository: TypingRepository,
    private val computeDiffUseCase: ComputeDiffUseCase
) : ViewModel() {

    private val sessionId: Long = checkNotNull(savedStateHandle["sessionId"])
    private val _session = MutableStateFlow<TypingSession?>(null)
    val session = _session.asStateFlow()

    init {
        viewModelScope.launch {
            _session.value = typingRepository.getSessionById(sessionId)
        }
    }

    fun computeDiff(oldText: String, newText: String): List<DiffSegment> =
        computeDiffUseCase(oldText, newText)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LadderRevealScreen(
    onBack: () -> Unit,
    viewModel: LadderRevealViewModel = hiltViewModel()
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var speedMultiplier by remember { mutableFloatStateOf(1.5f) }

    val events = session?.keystrokeEvents.orEmpty()
    val maxIdx = (events.size - 1).coerceAtLeast(0)

    LaunchedEffect(isPlaying, currentIndex, speedMultiplier, events.size) {
        if (isPlaying && currentIndex < maxIdx) {
            val nextDelta = events[currentIndex + 1].deltaMs.coerceIn(35L, 1200L)
            delay((nextDelta / speedMultiplier).toLong().coerceAtLeast(16L))
            currentIndex++
        } else if (currentIndex >= maxIdx) {
            isPlaying = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(session?.appName ?: "Ladder Reveal 2.0") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    session?.let { s ->
                        IconButton(onClick = { copyToClipboard(context, s.content) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                        }
                    }
                }
            )
        }
    ) { padding ->
        val s = session
        if (s == null) {
            Column(Modifier.fillMaxSize().padding(padding), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("Loading session...")
            }
            return@Scaffold
        }

        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Playback") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Diff View") })
            }

            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Avg Speed: ${"%.1f".format(s.averageWpm)} WPM • ${events.size} keystrokes",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Playback text canvas
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val shownText = if (events.isNotEmpty()) events[currentIndex.coerceIn(0, maxIdx)].textSnapshot else s.content
                        Text(
                            text = shownText,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(16.dp)
                        )
                    }

                    // Keystroke timing sparkline visualization
                    if (events.size > 1) {
                        Text("Inter-keystroke Timing", style = MaterialTheme.typography.labelMedium)
                        val barColor = MaterialTheme.colorScheme.secondary
                        val activeColor = MaterialTheme.colorScheme.primary
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            val step = size.width / events.size.toFloat()
                            val maxDelta = events.maxOf { it.deltaMs }.coerceAtLeast(100L).toFloat()
                            events.forEachIndexed { idx, ev ->
                                val h = (ev.deltaMs / maxDelta).coerceIn(0.1f, 1f) * size.height
                                drawLine(
                                    color = if (idx <= currentIndex) activeColor else barColor.copy(alpha = 0.4f),
                                    start = Offset(idx * step, size.height),
                                    end = Offset(idx * step, size.height - h),
                                    strokeWidth = (step * 0.7f).coerceAtLeast(2f)
                                )
                            }
                        }
                    }

                    // Scrubber
                    if (maxIdx > 0) {
                        Slider(
                            value = currentIndex.toFloat(),
                            onValueChange = {
                                isPlaying = false
                                currentIndex = it.toInt()
                            },
                            valueRange = 0f..maxIdx.toFloat()
                        )
                    }

                    // Controls + Speed
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(onClick = {
                            if (currentIndex >= maxIdx) currentIndex = 0
                            isPlaying = !isPlaying
                        }) {
                            Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play/Pause")
                        }
                        FilledTonalIconButton(onClick = {
                            isPlaying = false
                            currentIndex = 0
                        }) {
                            Icon(Icons.Default.Replay, contentDescription = "Restart")
                        }
                        Text("Speed: ${"%.1f".format(speedMultiplier)}x", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = speedMultiplier,
                            onValueChange = { speedMultiplier = it },
                            valueRange = 0.5f..8.0f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                // Diff View between first snapshot and final content
                val initial = events.firstOrNull()?.textSnapshot.orEmpty()
                val diffSegments = remember(initial, s.content) { viewModel.computeDiff(initial, s.content) }
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Edits from initial draft to final text",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        val annotated = buildAnnotatedString {
                            diffSegments.forEach { seg ->
                                when (seg.op) {
                                    DiffOp.EQUAL -> append(seg.text)
                                    DiffOp.INSERT -> withStyle(
                                        SpanStyle(background = Color(0x4410B981), color = Color(0xFF065F46))
                                    ) { append(seg.text) }
                                    DiffOp.DELETE -> withStyle(
                                        SpanStyle(
                                            background = Color(0x44EF4444),
                                            color = Color(0xFF991B1B),
                                            textDecoration = TextDecoration.LineThrough
                                        )
                                    ) { append(seg.text) }
                                }
                            }
                        }
                        Text(annotated, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
                    }
                }
            }
        }
    }
}
