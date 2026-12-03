package com.example.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.config.AppConfig
import com.example.model.QuestionItem
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.util.rememberReduceMotionEnabled
import com.example.viewmodel.PracticeSessionState

private data class SketchStroke(
    val points: List<Offset>,
    val color: Color,
    val strokeWidth: Float
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(
    state: PracticeSessionState,
    favoriteQuestionTexts: Set<String>,
    onSelectAnswer: (Int, String) -> Unit,
    onCheckAnswer: (Int) -> Unit,
    onRequestHint: (Int) -> Unit,
    onNavigateQuestion: (Int) -> Unit,
    onToggleFavorite: (QuestionItem) -> Unit,
    onFinishSession: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val reduceMotion = rememberReduceMotionEnabled()
    var showScratchpad by remember { mutableStateOf(false) }

    if (state.isFinished) {
        PracticeSummaryScreen(
            state = state,
            onClose = onClose
        )
        return
    }

    val question = state.questions.getOrNull(state.currentIndex)
    if (question == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    val isChecked = state.currentIndex in state.checkedIndices
    val selectedLetter = state.selectedAnswers[state.currentIndex]
    val hintLevel = state.hintLevelShown[state.currentIndex] ?: 0
    val isFav = question.favorite || (question.questionText in favoriteQuestionTexts)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.mode.title,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${state.currentIndex + 1}/${state.questions.size} • ${state.topicTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = "Keluar latihan")
                    }
                },
                actions = {
                    val timeValue = state.remainingSeconds ?: state.elapsedSeconds
                    val mm = timeValue / 60
                    val ss = timeValue % 60
                    val isUrgent = state.remainingSeconds != null && state.remainingSeconds < 60
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isUrgent) ErrorContainer
                                else MaterialTheme.colorScheme.primaryContainer
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = "Waktu",
                            modifier = Modifier.size(16.dp),
                            tint = if (isUrgent) ErrorRed else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = String.format(java.util.Locale.US, "%02d:%02d", mm, ss),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = if (isUrgent) ErrorRed else MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { showScratchpad = !showScratchpad },
                        modifier = Modifier.testTag("toggle_scratchpad_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Draw,
                            contentDescription = "Papan Sketsa Digital",
                            tint = if (showScratchpad) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onToggleFavorite(question) }) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Simpan ke favorit",
                            tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.currentIndex > 0) {
                        OutlinedButton(
                            onClick = { onNavigateQuestion(state.currentIndex - 1) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Sebelumnya")
                        }
                    }

                    if (!isChecked) {
                        Button(
                            onClick = { onCheckAnswer(state.currentIndex) },
                            enabled = selectedLetter != null,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("check_answer_button")
                        ) {
                            Text("Periksa Jawaban", style = MaterialTheme.typography.titleSmall)
                        }
                    } else if (state.currentIndex < state.questions.lastIndex) {
                        Button(
                            onClick = { onNavigateQuestion(state.currentIndex + 1) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("next_question_button")
                        ) {
                            Text("Soal Berikutnya", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                        }
                    } else {
                        Button(
                            onClick = onFinishSession,
                            enabled = !state.isSubmittingFinish,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("finish_practice_button")
                        ) {
                            Text(
                                text = if (state.isSubmittingFinish) "Menyimpan..." else "Selesaikan Sesi",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LinearProgressIndicator(
                    progress = { (state.currentIndex + 1).toFloat() / state.questions.size.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth()
                )

                // Metadata badges
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TagPill(question.cpElement)
                    TagPill(question.difficulty)
                    if (question.sourcePdfName.isNotBlank()) {
                        TagPill("PDF hal. ${question.sourcePage}")
                    }
                }

                // Question Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = question.questionText,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(18.dp)
                    )
                }

                // Answer Options
                val letters = listOf("A", "B", "C", "D")
                question.options.forEachIndexed { optIdx, optText ->
                    val letter = letters.getOrElse(optIdx) { "?" }
                    val isSelected = selectedLetter == letter
                    val isKey = question.correctAnswer.equals(letter, ignoreCase = true)

                    val bgColor = when {
                        isChecked && isKey -> SuccessContainer
                        isChecked && isSelected && !isKey -> ErrorContainer
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val borderColor = when {
                        isChecked && isKey -> SuccessGreen
                        isChecked && isSelected && !isKey -> ErrorRed
                        isSelected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isChecked) {
                                onSelectAnswer(state.currentIndex, letter)
                            }
                            .testTag("option_${letter.lowercase()}"),
                        colors = CardDefaults.cardColors(containerColor = bgColor),
                        border = BorderStroke(if (isSelected || (isChecked && isKey)) 1.5.dp else 1.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = letter,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = optText,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Progressive Hint Button & Drawer
                OutlinedButton(
                    onClick = { onRequestHint(state.currentIndex) },
                    enabled = hintLevel < 3,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("hint_button")
                ) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (hintLevel == 0) "Petunjuk Bertingkat (Hint 1/3)"
                        else if (hintLevel < 3) "Buka Petunjuk Berikutnya ($hintLevel/3)"
                        else "Semua Petunjuk Terbuka (3/3)"
                    )
                }

                val reflowEnter = remember(reduceMotion) {
                    if (reduceMotion) {
                        EnterTransition.None
                    } else {
                        val easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
                        expandVertically(
                            expandFrom = Alignment.Top,
                            animationSpec = tween(durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS, easing = easing)
                        ) + fadeIn(
                            animationSpec = tween(durationMillis = AppConfig.DURATION_MICRO_INTERACTION_MS, easing = FastOutSlowInEasing)
                        )
                    }
                }
                val reflowExit = remember(reduceMotion) {
                    if (reduceMotion) {
                        ExitTransition.None
                    } else {
                        shrinkVertically(
                            shrinkTowards = Alignment.Top,
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                        ) + fadeOut(
                            animationSpec = tween(durationMillis = AppConfig.DURATION_MICRO_INTERACTION_MS)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = hintLevel > 0,
                    enter = reflowEnter,
                    exit = reflowExit
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Petunjuk Konsep", style = MaterialTheme.typography.titleSmall)
                            question.hints.take(hintLevel).forEachIndexed { idx, h ->
                                Text(
                                    text = "Level ${idx + 1}: $h",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            state.aiHints[state.currentIndex]?.let { aiHint ->
                                Text(
                                    text = "Petunjuk AI Cepat: $aiHint",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (state.loadingHintIndex == state.currentIndex) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Text("Menyiapkan petunjuk cepat...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                // Multi-Method Explanations + Mode Kilat Micro-Feedback
                AnimatedVisibility(
                    visible = isChecked,
                    enter = reflowEnter,
                    exit = reflowExit
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        state.kilatFeedback[state.currentIndex]?.let { fb ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Text(
                                    text = fb,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        MultiMethodExplanationCard(explanations = question.explanations)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Digital Scratchpad Overlay (Papan Sketsa Digital)
            if (showScratchpad) {
                DigitalScratchpadOverlay(
                    onClose = { showScratchpad = false }
                )
            }
        }
    }
}

@Composable
private fun MultiMethodExplanationCard(explanations: List<String>) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val methods = explanations.ifEmpty { listOf("Pembahasan langkah demi langkah belum tersedia.") }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Pembahasan Multi-Metode (${methods.size} pendekatan)",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (methods.size > 1) {
                TabRow(selectedTabIndex = selectedTab.coerceIn(0, methods.lastIndex)) {
                    methods.forEachIndexed { idx, _ ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text("Metode ${idx + 1}") }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            Text(
                text = methods.getOrElse(selectedTab) { methods.first() },
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun DigitalScratchpadOverlay(
    onClose: () -> Unit
) {
    val strokes = remember { mutableStateListOf<SketchStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var activeColor by remember { mutableStateOf(Color(0xFF0F172A)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White.copy(alpha = 0.88f))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(activeColor) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            activePoints = listOf(offset)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            activePoints = activePoints + change.position
                        },
                        onDragEnd = {
                            if (activePoints.isNotEmpty()) {
                                strokes.add(SketchStroke(activePoints, activeColor, 6f))
                            }
                            activePoints = emptyList()
                        }
                    )
                }
        ) {
            // Subtle engineering grid background
            val step = 48f
            var x = 0f
            while (x < size.width) {
                drawLine(Color(0xFFE2E8F0), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(Color(0xFFE2E8F0), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }

            fun drawStroke(points: List<Offset>, color: Color, width: Float) {
                if (points.size < 2) return
                val path = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        lineTo(points[i].x, points[i].y)
                    }
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            strokes.forEach { drawStroke(it.points, it.color, it.strokeWidth) }
            drawStroke(activePoints, activeColor, 6f)
        }

        // Scratchpad Toolbar
        Card(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Papan Sketsa", style = MaterialTheme.typography.labelLarge)
                listOf(
                    Color(0xFF0F172A),
                    Color(0xFF1D4ED8),
                    Color(0xFFDC2626),
                    Color(0xFF15803D)
                ).forEach { col ->
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(
                                width = if (activeColor == col) 2.5.dp else 1.dp,
                                color = if (activeColor == col) Color.White else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { activeColor = col }
                    )
                }
                IconButton(
                    onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo coretan")
                }
                IconButton(
                    onClick = { strokes.clear() },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Bersihkan sketsa")
                }
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup papan sketsa")
                }
            }
        }
    }
}

@Composable
private fun PracticeSummaryScreen(
    state: PracticeSessionState,
    onClose: () -> Unit
) {
    val correctCount = state.questions.indices.count { idx ->
        state.selectedAnswers[idx].equals(state.questions[idx].correctAnswer, ignoreCase = true)
    }
    val total = state.questions.size.coerceAtLeast(1)
    val acc = (correctCount * 100) / total

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier.widthIn(max = 460.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Sesi selesai",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Text("Sesi Latihan Selesai!", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "${state.mode.title} • ${state.topicTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatMetric("Skor Benar", "$correctCount/$total")
                        StatMetric("Akurasi", "$acc%")
                        StatMetric("Poin XP", "+${state.earnedPoints}")
                    }
                    if (state.saveError != null) {
                        Text(
                            text = "Gagal menyimpan progres ke server: ${state.saveError}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onClose,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("summary_done_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kembali ke Dasbor")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TagPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
