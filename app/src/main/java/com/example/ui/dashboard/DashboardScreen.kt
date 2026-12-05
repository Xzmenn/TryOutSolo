package com.example.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.config.AppConfig
import com.example.data.CurriculumCatalog
import com.example.model.GroundedExamInfo
import com.example.model.Major
import com.example.model.PdfUpload
import com.example.model.PracticeAttempt
import com.example.model.PracticeMode
import com.example.model.QuestionItem
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.majorAccentColor
import com.example.ui.theme.majorAccentContainerColor
import com.example.util.rememberReduceMotionEnabled
import com.example.viewmodel.SoloTryOutViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    profile: UserProfile?,
    major: Major,
    pdfUploads: List<PdfUpload>,
    attempts: List<PracticeAttempt>,
    notifications: List<String>,
    adaptiveRecommendations: UiState<List<QuestionItem>>?,
    examInfoState: UiState<GroundedExamInfo>?,
    loadingQuizUploadId: String? = null,
    onOpenUploadPdf: () -> Unit,
    onStartPracticeMode: (PracticeMode, String?) -> Unit,
    onPracticeCustomQuestions: (String, List<QuestionItem>) -> Unit,
    onLoadAdaptiveRecommendations: () -> Unit,
    onFetchExamInfo: (String) -> Unit,
    onUpdateMajorAndGrade: (Major, Int) -> Unit,
    onOpenReviewQuiz: (PdfUpload) -> Unit,
    onDeletePdfHistory: (PdfUpload) -> Unit,
    onSignOut: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val reduceMotion = rememberReduceMotionEnabled()
    var showProfileDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var isHistoryExpanded by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteUpload by remember { mutableStateOf<PdfUpload?>(null) }
    var customExamQuery by remember { mutableStateOf("") }

    // Array historyList terpotong maksimal 10 data (FIFO) & filter preview 5 data teratas
    val historyList = remember(pdfUploads) { SoloTryOutViewModel.trimHistoryListToMax(pdfUploads) }
    val previewHistoryList = remember(historyList) {
        SoloTryOutViewModel.filterPreviewHistory(historyList, isExpanded = false)
    }
    val extraHistoryList = remember(historyList) {
        if (historyList.size > AppConfig.MAX_PDF_HISTORY_PREVIEW) {
            historyList.drop(AppConfig.MAX_PDF_HISTORY_PREVIEW)
        } else {
            emptyList()
        }
    }

    val userName = profile?.name?.ifBlank { "Pelajar" } ?: "Pelajar"
    val userGrade = profile?.grade?.toInt() ?: 10
    val lastAttempt = attempts.firstOrNull()
    val continueTopic = lastAttempt?.topic
        ?: CurriculumCatalog.topicsFor(major, userGrade).firstOrNull()?.title
        ?: "Numerasi Kontekstual"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Minimalist Editorial Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_icon_play_1796218927120),
                        contentDescription = "Logo SoloTryOut",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                    )
                    Column {
                        Text(
                            text = "Halo, $userName",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1
                        )
                        Text(
                            text = "${major.displayName} • Kls $userGrade",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showNotificationsDialog = true },
                        modifier = Modifier.testTag("dashboard_notifications_button")
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = "Notifikasi")
                    }
                    IconButton(
                        onClick = { showProfileDialog = true },
                        modifier = Modifier.testTag("dashboard_profile_button")
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Pengaturan jurusan dan akun")
                    }
                }
            }
        }

        // 2. Compact Progress & Streak Strip
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "${profile?.streakDays ?: 0} Hari Streak",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${profile?.points ?: 0} XP Terkumpul",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showProfileDialog = true },
                        modifier = Modifier.height(36.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text(major.shortLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // 3. "Lanjutkan Latihan" Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Lanjutkan Latihan",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = continueTopic,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (lastAttempt != null) {
                            "Terakhir: ${lastAttempt.correctCount}/${lastAttempt.totalQuestions} benar • Siap tingkatkan akurasimu."
                        } else {
                            "Mulai pemanasan topik perdana sesuai Kurikulum Merdeka & jurusan ${major.shortLabel}."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { onStartPracticeMode(PracticeMode.FOKUS, continueTopic) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("continue_practice_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lanjutkan Mode Fokus")
                    }
                }
            }
        }

        // 4. Dedicated "Upload PDF & Buat Soal" Hero Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Materi Saya, Soal Saya",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Upload modul/catatan PDF (maks. 50 MB, 1000 hal.) jadi soal numerasi TKA & SNBT lengkap dengan pembahasan 2 metode.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Button(
                        onClick = onOpenUploadPdf,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dashboard_upload_pdf_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Upload PDF & Buat Soal")
                    }
                }
            }
        }

        // 5. 4 Practice Modes Grid
        item {
            Text("Pilih Mode Latihan", style = MaterialTheme.typography.titleMedium)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeTileCard(
                        mode = PracticeMode.FOKUS,
                        icon = Icons.Rounded.CenterFocusStrong,
                        onClick = { onStartPracticeMode(PracticeMode.FOKUS, null) },
                        modifier = Modifier.weight(1f)
                    )
                    ModeTileCard(
                        mode = PracticeMode.SIMULASI,
                        icon = Icons.Rounded.Timer,
                        onClick = { onStartPracticeMode(PracticeMode.SIMULASI, null) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeTileCard(
                        mode = PracticeMode.KILAT,
                        icon = Icons.Rounded.Bolt,
                        onClick = { onStartPracticeMode(PracticeMode.KILAT, null) },
                        modifier = Modifier.weight(1f)
                    )
                    ModeTileCard(
                        mode = PracticeMode.PDF_SAYA,
                        icon = Icons.Rounded.Description,
                        onClick = { onStartPracticeMode(PracticeMode.PDF_SAYA, null) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 6. Adaptive AI Recommendations (OpenRouter AI)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Rekomendasi Soal Adaptif", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Disusun khusus menargetkan topik CP terlemah & konteks ${major.shortLabel}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    when (adaptiveRecommendations) {
                        null -> {
                            OutlinedButton(
                                onClick = onLoadAdaptiveRecommendations,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("load_adaptive_ai_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buat 3 Soal Adaptif AI")
                            }
                        }
                        is UiState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text("Merancang soal adaptif dengan penalaran mendalam...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is UiState.Error -> {
                            Text(
                                text = adaptiveRecommendations.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            TextButton(onClick = onLoadAdaptiveRecommendations) {
                                Text("Coba Lagi")
                            }
                        }
                        is UiState.Success -> {
                            val list = adaptiveRecommendations.data
                            list.forEachIndexed { idx, q ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}. [${q.difficulty}] ${q.questionText}",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onPracticeCustomQuestions("Latihan Adaptif AI", list) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("start_adaptive_practice_button")
                                ) {
                                    Text("Kerjakan Paket Adaptif")
                                }
                                OutlinedButton(
                                    onClick = onLoadAdaptiveRecommendations,
                                    modifier = Modifier.height(46.dp)
                                ) {
                                    Text("Baru")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Riwayat Upload PDF Terakhir (Preview maks. 5 item, expand hingga 10, Swipe-to-Delete)
        if (historyList.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Riwayat Upload PDF Terakhir", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${historyList.size}/${AppConfig.MAX_PDF_HISTORY_STORED}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        previewHistoryList.forEachIndexed { idx, upload ->
                            key(upload.id.ifBlank { "preview_$idx" }) {
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                SwipeablePdfHistoryRow(
                                    upload = upload,
                                    reduceMotion = reduceMotion,
                                    isLoadingQuiz = loadingQuizUploadId == upload.id,
                                    onOpenReviewQuiz = { onOpenReviewQuiz(upload) },
                                    onRequestDelete = { pendingDeleteUpload = upload }
                                )
                            }
                        }

                        if (extraHistoryList.isNotEmpty()) {
                            AnimatedVisibility(
                                visible = isHistoryExpanded,
                                enter = if (reduceMotion) {
                                    EnterTransition.None
                                } else {
                                    expandVertically(
                                        animationSpec = tween(
                                            durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS,
                                            easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
                                        )
                                    ) + fadeIn(animationSpec = tween(AppConfig.DURATION_MICRO_INTERACTION_MS))
                                },
                                exit = if (reduceMotion) {
                                    ExitTransition.None
                                } else {
                                    shrinkVertically(
                                        animationSpec = tween(
                                            durationMillis = 200,
                                            easing = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)
                                        )
                                    ) + fadeOut(animationSpec = tween(150))
                                }
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    extraHistoryList.forEachIndexed { idx, upload ->
                                        key(upload.id.ifBlank { "extra_$idx" }) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            SwipeablePdfHistoryRow(
                                                upload = upload,
                                                reduceMotion = reduceMotion,
                                                isLoadingQuiz = loadingQuizUploadId == upload.id,
                                                onOpenReviewQuiz = { onOpenReviewQuiz(upload) },
                                                onRequestDelete = { pendingDeleteUpload = upload }
                                            )
                                        }
                                    }
                                }
                            }

                            val chevronRotation by animateFloatAsState(
                                targetValue = if (isHistoryExpanded) 180f else 0f,
                                animationSpec = tween(durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS),
                                label = "historyChevronRotation"
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { isHistoryExpanded = !isHistoryExpanded }
                                    .testTag("pdf_history_expand_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = if (isHistoryExpanded) {
                                            "Tutup sisa riwayat PDF"
                                        } else {
                                            "Tampilkan sisa riwayat PDF"
                                        },
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .rotate(chevronRotation)
                                    )
                                    Text(
                                        text = if (isHistoryExpanded) {
                                            "Tutup"
                                        } else {
                                            "Lihat ${extraHistoryList.size} lainnya"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Info TKA / SNBT & Kurikulum Kemendikdasmen (OpenRouter AI + rujukan resmi)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text("Info TKA, SNBT & CP Kemendikdasmen", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Cari kebijakan ujian nasional/SNBT dan rujukan resmi Kurikulum Merdeka terbaru.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Kisi-kisi Penalaran Matematika SNBT & TKA terbaru",
                            "Capaian Pembelajaran Matematika Fase E & F Kemendikdasmen"
                        ).forEach { preset ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    customExamQuery = preset
                                    onFetchExamInfo(preset)
                                },
                                label = { Text(preset, maxLines = 1) }
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customExamQuery,
                            onValueChange = { customExamQuery = it },
                            placeholder = { Text("Tanya jadwal atau kisi TKA/SNBT...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (customExamQuery.isNotBlank()) onFetchExamInfo(customExamQuery)
                            },
                            enabled = customExamQuery.isNotBlank(),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("search_exam_info_button")
                        ) {
                            Text("Cari")
                        }
                    }

                    when (examInfoState) {
                        is UiState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Menyiapkan ringkasan materi & rujukan Kemendikdasmen...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is UiState.Error -> {
                            Text(examInfoState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        is UiState.Success -> {
                            val info = examInfoState.data
                            Text(info.answerText, style = MaterialTheme.typography.bodySmall)
                            if (info.sources.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    info.sources.forEach { src ->
                                        OutlinedButton(
                                            onClick = {
                                                val parsed = android.net.Uri.parse(src.uri)
                                                if (parsed.scheme.equals("https", ignoreCase = true)) {
                                                    runCatching { uriHandler.openUri(src.uri) }
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(32.dp)
                                        ) {
                                            Text(src.title.take(28), style = MaterialTheme.typography.labelSmall)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(12.dp))
                                        }
                                    }
                                }
                            }
                        }
                        null -> Unit
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    if (showProfileDialog) {
        ProfileAndMajorDialog(
            currentMajor = major,
            currentGrade = userGrade,
            userEmail = profile?.email ?: "",
            onDismiss = { showProfileDialog = false },
            onSave = { newMajor, newGrade ->
                onUpdateMajorAndGrade(newMajor, newGrade)
                showProfileDialog = false
            },
            onSignOut = {
                showProfileDialog = false
                onSignOut()
            }
        )
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text("Notifikasi Aktivitas") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    notifications.forEach { note ->
                        Text("• $note", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsDialog = false }) { Text("Tutup") }
            }
        )
    }

    pendingDeleteUpload?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteUpload = null },
            title = { Text("Hapus Riwayat PDF?") },
            text = {
                Text("Yakin ingin menghapus riwayat \"${target.filename}\" dari daftar?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePdfHistory(target)
                        pendingDeleteUpload = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_pdf_history_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteUpload = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun SwipeablePdfHistoryRow(
    upload: PdfUpload,
    reduceMotion: Boolean,
    isLoadingQuiz: Boolean,
    onOpenReviewQuiz: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val revealWidthDp = 64.dp
    val revealWidthPx = with(LocalDensity.current) { revealWidthDp.toPx() }
    val offsetX = remember(upload.id) { Animatable(0f) }

    val isClickableReview = SoloTryOutViewModel.isReviewReadyClickable(upload.status)
    val (statusLabel, statusColor) = when (upload.status) {
        "completed" -> "Selesai" to SuccessGreen
        "review_ready" -> "Siap Review" to MaterialTheme.colorScheme.primary
        "failed" -> "Gagal" to MaterialTheme.colorScheme.error
        else -> "Proses" to MaterialTheme.colorScheme.tertiary
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .testTag("pdf_history_item_${upload.id}")
    ) {
        // Latar kanan: tombol ikon Tempat Sampah berwarna Merah yang muncul saat digeser ke kiri
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(MaterialTheme.colorScheme.errorContainer)
                .padding(end = 6.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            IconButton(
                onClick = {
                    scope.launch {
                        offsetX.animateTo(0f, animationSpec = tween(AppConfig.DURATION_MICRO_INTERACTION_MS))
                    }
                    onRequestDelete()
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("pdf_history_delete_button_${upload.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Hapus riwayat ${upload.filename}",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        // Konten baris foreground yang dapat digeser ke kiri (swipe-left) & diklik saat "Siap Review"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .background(MaterialTheme.colorScheme.surface)
                .pointerInput(upload.id, revealWidthPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                val target = if (offsetX.value < -revealWidthPx * 0.4f) -revealWidthPx else 0f
                                if (reduceMotion) {
                                    offsetX.snapTo(target)
                                } else {
                                    offsetX.animateTo(
                                        targetValue = target,
                                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f)
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch { offsetX.animateTo(0f) }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            val next = (offsetX.value + dragAmount).coerceIn(-revealWidthPx, 0f)
                            if (dragAmount < 0f || offsetX.value < 0f) {
                                change.consume()
                                scope.launch { offsetX.snapTo(next) }
                            }
                        }
                    )
                }
                .clickable(enabled = offsetX.value < -1f || isClickableReview) {
                    if (offsetX.value < -1f) {
                        scope.launch { offsetX.animateTo(0f) }
                    } else if (isClickableReview && !isLoadingQuiz) {
                        onOpenReviewQuiz()
                    }
                }
                .padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = upload.filename,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Text(
                    text = "${upload.pageCount} hal. • ${upload.questionsGenerated} soal dibuat",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isClickableReview) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable(enabled = !isLoadingQuiz) {
                            if (offsetX.value < -1f) {
                                scope.launch { offsetX.animateTo(0f) }
                            } else {
                                onOpenReviewQuiz()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("pdf_history_review_button_${upload.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isLoadingQuiz) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Mulai kuis ${upload.filename}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }
            } else {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor
                )
            }
        }
    }
}

@Composable
private fun ModeTileCard(
    mode: PracticeMode,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("mode_card_${mode.name.lowercase()}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(mode.title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileAndMajorDialog(
    currentMajor: Major,
    currentGrade: Int,
    userEmail: String,
    onDismiss: () -> Unit,
    onSave: (Major, Int) -> Unit,
    onSignOut: () -> Unit
) {
    var selectedMajor by remember { mutableStateOf(currentMajor) }
    var selectedGrade by remember { mutableIntStateOf(currentGrade.coerceIn(10, 12)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profil & Konteks Jurusan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (userEmail.isNotBlank()) {
                    Text(
                        text = "Akun: $userEmail",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("Pilih Jurusan (aksen tema otomatis berubah)", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Major.entries.forEach { m ->
                        val active = selectedMajor == m
                        FilterChip(
                            selected = active,
                            onClick = { selectedMajor = m },
                            label = { Text(m.shortLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = majorAccentContainerColor(m),
                                selectedLabelColor = majorAccentColor(m)
                            )
                        )
                    }
                }
                Text("Kelas", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 11, 12).forEach { g ->
                        FilterChip(
                            selected = selectedGrade == g,
                            onClick = { selectedGrade = g },
                            label = { Text("Kls $g") }
                        )
                    }
                }
                HorizontalDivider()
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Keluar dari Akun Google", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedMajor, selectedGrade) }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
