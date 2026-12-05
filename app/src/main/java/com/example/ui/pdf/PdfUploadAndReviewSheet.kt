package com.example.ui.pdf

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.DifficultyLevel
import com.example.model.Major
import com.example.model.PdfGenerationConfig
import com.example.model.QuestionItem
import com.example.model.QuestionType
import com.example.model.UserProfile
import com.example.util.PdfHelper
import com.example.viewmodel.PdfFlowState
import com.example.viewmodel.PdfPipelineStep
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PdfUploadModalSheet(
    profile: UserProfile?,
    flowState: PdfFlowState,
    initialTopic: String = "",
    onDismiss: () -> Unit,
    onPdfInspected: (com.example.util.SelectedPdfMetadata) -> Unit,
    onStartGenerate: (PdfGenerationConfig) -> Unit,
    onUpdateReviewQuestion: (Int, QuestionItem) -> Unit,
    onDeleteReviewQuestion: (Int) -> Unit,
    onRegenerate: () -> Unit,
    onSaveQuestions: (startPracticeNow: Boolean) -> Unit
) {
    // If review questions are ready, show full-screen mandatory Review Dialog!
    if (flowState.reviewQuestions.isNotEmpty()) {
        PdfMandatoryReviewDialog(
            pdfName = flowState.selectedPdf?.filename ?: "Materi PDF",
            questions = flowState.reviewQuestions,
            isSaving = flowState.isSaving,
            errorMessage = flowState.errorMessage,
            onUpdateQuestion = onUpdateReviewQuestion,
            onDeleteQuestion = onDeleteReviewQuestion,
            onRegenerate = onRegenerate,
            onSaveOnly = { onSaveQuestions(false) },
            onSaveAndPractice = { onSaveQuestions(true) },
            onDismiss = onDismiss
        )
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedMajor by remember(profile?.major) {
        mutableStateOf(Major.fromRaw(profile?.major))
    }
    var selectedType by remember { mutableStateOf(QuestionType.CAMPURAN) }
    var selectedDifficulty by remember { mutableStateOf(DifficultyLevel.SEDANG) }
    var selectedCount by remember { mutableIntStateOf(5) }
    var customCountMode by remember { mutableStateOf(false) }
    var specificTopic by remember(initialTopic) { mutableStateOf(initialTopic) }
    var consentChecked by remember { mutableStateOf(true) }
    var localError by remember { mutableStateOf<String?>(null) }

    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val usedToday = if (profile?.dailyUploadDate == todayStr) profile.dailyPdfUploads.toInt() else 0
    val quotaRemaining = (5 - usedToday).coerceAtLeast(0)

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            localError = null
            scope.launch {
                val res = PdfHelper.inspectPdf(context, uri)
                if (res.isSuccess) {
                    onPdfInspected(res.getOrThrow())
                } else {
                    localError = res.exceptionOrNull()?.localizedMessage ?: "Gagal membuka PDF."
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Upload PDF & Buat Soal",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Kuota gratis hari ini: tersisa $quotaRemaining dari 5 file",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                }
            }

            // File Selection Card
            val pdf = flowState.selectedPdf
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = flowState.step == PdfPipelineStep.IDLE) {
                        pdfPickerLauncher.launch(arrayOf("application/pdf"))
                    }
                    .testTag("pick_pdf_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val bmp = pdf?.firstPagePreview
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Pratinjau halaman 1 PDF",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 48.dp, height = 64.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.UploadFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pdf?.filename ?: "Pilih file PDF materi (maks. 50 MB, 1000 hal.)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (pdf != null) {
                                val mb = String.format(Locale.US, "%.2f", pdf.sizeBytes / (1024f * 1024f))
                                "${pdf.pageCount} halaman • $mb MB • Ketuk untuk ganti"
                            } else {
                                "Mendukung PDF buku, slide guru, maupun hasil scan"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Low-latency Pre-Check warning if PDF lacks numeric content
            val preCheck = flowState.preCheck
            if (preCheck != null) {
                if (!preCheck.hasSufficientNumeracy && preCheck.warningMessage.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(com.example.ui.theme.WarningContainer)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = com.example.ui.theme.WarningAmber
                        )
                        Text(
                            text = preCheck.warningMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = com.example.ui.theme.WarningAmber
                        )
                    }
                } else if (preCheck.detectedTopic.isNotBlank() || preCheck.detectedSubject.isNotBlank()) {
                    val subjectLabel = preCheck.detectedSubject.takeIf { it.isNotBlank() }
                        ?.let { "Mapel: $it • " } ?: ""
                    val topicLabel = preCheck.detectedTopic.takeIf { it.isNotBlank() && specificTopic.isBlank() }
                        ?.let { "Topik: $it" } ?: ""
                    if (subjectLabel.isNotBlank() || topicLabel.isNotBlank()) {
                        Text(
                            text = "$subjectLabel$topicLabel".trimEnd(' ', '•'),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Configuration Controls
            Text("Konteks Jurusan", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Major.entries.forEach { major ->
                    FilterChip(
                        selected = selectedMajor == major,
                        onClick = { selectedMajor = major },
                        label = { Text(major.shortLabel) }
                    )
                }
            }

            Text("Jenis Soal", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuestionType.entries.forEach { qType ->
                    FilterChip(
                        selected = selectedType == qType,
                        onClick = { selectedType = qType },
                        label = { Text(qType.label) }
                    )
                }
            }

            Text("Tingkat Kesulitan", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DifficultyLevel.entries.forEach { diff ->
                    FilterChip(
                        selected = selectedDifficulty == diff,
                        onClick = { selectedDifficulty = diff },
                        label = { Text(diff.label) }
                    )
                }
            }

            Text("Jumlah Soal", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(5, 10, 20).forEach { count ->
                    FilterChip(
                        selected = !customCountMode && selectedCount == count,
                        onClick = {
                            customCountMode = false
                            selectedCount = count
                        },
                        label = { Text("$count soal") }
                    )
                }
                FilterChip(
                    selected = customCountMode,
                    onClick = { customCountMode = true },
                    label = { Text("Kustom ($selectedCount)") }
                )
            }
            if (customCountMode) {
                Slider(
                    value = selectedCount.toFloat(),
                    onValueChange = { selectedCount = it.toInt().coerceIn(1, 50) },
                    valueRange = 1f..50f
                )
            }

            OutlinedTextField(
                value = specificTopic,
                onValueChange = { specificTopic = it },
                label = { Text("Topik Spesifik (opsional)") },
                placeholder = { Text("mis. subnetting CIDR, rasio aspek, fungsi kuadrat") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { consentChecked = !consentChecked }
            ) {
                Checkbox(
                    checked = consentChecked,
                    onCheckedChange = { consentChecked = it }
                )
                Text(
                    text = "Saya memastikan file PDF ini tidak mengandung data sensitif/pribadi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val errMsg = localError ?: flowState.errorMessage
            if (!errMsg.isNullOrBlank()) {
                Text(
                    text = errMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (flowState.step != PdfPipelineStep.IDLE) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = flowState.step.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    LinearProgressIndicator(
                        progress = { flowState.step.progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Estimasi 10–45 detik menggunakan OpenRouter AI untuk akurasi numerasi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Button(
                onClick = {
                    if (quotaRemaining <= 0) {
                        localError = "Kuota harian 5 PDF tercapai. Coba lagi besok."
                        return@Button
                    }
                    if (!consentChecked) {
                        localError = "Centang persetujuan privasi materi terlebih dahulu."
                        return@Button
                    }
                    onStartGenerate(
                        PdfGenerationConfig(
                            major = selectedMajor,
                            grade = profile?.grade?.toInt() ?: 10,
                            questionType = selectedType,
                            difficulty = selectedDifficulty,
                            questionCount = selectedCount,
                            specificTopic = specificTopic.trim()
                        )
                    )
                },
                enabled = pdf != null && flowState.step == PdfPipelineStep.IDLE,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_pdf_questions_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate $selectedCount Soal Numerasi")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfMandatoryReviewDialog(
    pdfName: String,
    questions: List<QuestionItem>,
    isSaving: Boolean,
    errorMessage: String?,
    onUpdateQuestion: (Int, QuestionItem) -> Unit,
    onDeleteQuestion: (Int) -> Unit,
    onRegenerate: () -> Unit,
    onSaveOnly: () -> Unit,
    onSaveAndPractice: () -> Unit,
    onDismiss: () -> Unit
) {
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Review Wajib Soal PDF", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${questions.size} soal siap direview sebelum masuk Bank Soal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                        }
                    },
                    actions = {
                        TextButton(onClick = onRegenerate, enabled = !isSaving) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Regenerate")
                        }
                    }
                )
            },
            bottomBar = {
                Surface(
                    tonalElevation = 3.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!errorMessage.isNullOrBlank()) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSaveOnly,
                                enabled = questions.isNotEmpty() && !isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("review_save_button")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Simpan")
                            }
                            Button(
                                onClick = onSaveAndPractice,
                                enabled = questions.isNotEmpty() && !isSaving,
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("review_practice_now_button")
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Latihan Sekarang")
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(modifier = Modifier.height(4.dp)) }
                itemsIndexed(questions) { idx, q ->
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Dari PDF: $pdfName, halaman ${q.sourcePage}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { editingIndex = idx },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit soal", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeleteQuestion(idx) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Hapus soal",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "${idx + 1}. ${q.questionText}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )

                            val letters = listOf("A", "B", "C", "D")
                            q.options.forEachIndexed { oIdx, opt ->
                                val letter = letters.getOrElse(oIdx) { "?" }
                                val isKey = q.correctAnswer.equals(letter, ignoreCase = true)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isKey) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "$letter.",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = opt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isKey) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Kunci jawaban",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            if (q.explanations.isNotEmpty()) {
                                Text(
                                    text = "Pembahasan (${q.explanations.size} metode): ${q.explanations.first()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }

    val editIdx = editingIndex
    if (editIdx != null && editIdx in questions.indices) {
        EditQuestionDialog(
            question = questions[editIdx],
            onDismiss = { editingIndex = null },
            onConfirm = { updated ->
                onUpdateQuestion(editIdx, updated)
                editingIndex = null
            }
        )
    }
}

@Composable
private fun EditQuestionDialog(
    question: QuestionItem,
    onDismiss: () -> Unit,
    onConfirm: (QuestionItem) -> Unit
) {
    var qText by remember { mutableStateOf(question.questionText) }
    var optA by remember { mutableStateOf(question.options.getOrElse(0) { "" }) }
    var optB by remember { mutableStateOf(question.options.getOrElse(1) { "" }) }
    var optC by remember { mutableStateOf(question.options.getOrElse(2) { "" }) }
    var optD by remember { mutableStateOf(question.options.getOrElse(3) { "" }) }
    var key by remember { mutableStateOf(question.correctAnswer) }
    var exp1 by remember { mutableStateOf(question.explanations.getOrElse(0) { "" }) }
    var exp2 by remember { mutableStateOf(question.explanations.getOrElse(1) { "" }) }
    var editError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Soal PDF") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (editError != null) {
                    Text(
                        text = editError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = qText,
                    onValueChange = {
                        qText = it
                        editError = null
                    },
                    label = { Text("Teks Pertanyaan") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Opsi A") })
                OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Opsi B") })
                OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Opsi C") })
                OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("Opsi D") })
                Text("Kunci Jawaban", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("A", "B", "C", "D").forEach { letter ->
                        FilterChip(
                            selected = key == letter,
                            onClick = { key = letter },
                            label = { Text(letter) }
                        )
                    }
                }
                OutlinedTextField(
                    value = exp1,
                    onValueChange = { exp1 = it },
                    label = { Text("Pembahasan Metode 1") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = exp2,
                    onValueChange = { exp2 = it },
                    label = { Text("Pembahasan Metode 2") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedQuestion = qText.trim()
                    if (trimmedQuestion.length < 5) {
                        editError = "Teks pertanyaan minimal 5 karakter."
                        return@Button
                    }
                    val opts = listOf(optA.trim(), optB.trim(), optC.trim(), optD.trim())
                    if (opts.any { it.isBlank() }) {
                        editError = "Keempat opsi jawaban wajib diisi."
                        return@Button
                    }
                    val exps = listOf(exp1.trim(), exp2.trim()).filter { it.isNotBlank() }
                    onConfirm(
                        question.copy(
                            questionText = trimmedQuestion,
                            options = opts,
                            correctAnswer = key,
                            explanations = exps.ifEmpty { question.explanations }
                        )
                    )
                }
            ) {
                Text("Simpan Perubahan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
