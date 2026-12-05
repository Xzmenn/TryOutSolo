package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.config.AppConfig
import com.example.data.AiService
import com.example.data.CurriculumCatalog
import com.example.data.PdfPreCheckResult
import com.example.data.SoloTryOutRepository
import com.example.model.CpElement
import com.example.model.GroundedExamInfo
import com.example.model.LeaderboardEntry
import com.example.model.Major
import com.example.model.PdfGenerationConfig
import com.example.model.PdfUpload
import com.example.model.PracticeAttempt
import com.example.model.PracticeMode
import com.example.model.QuestionItem
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.util.SelectedPdfMetadata
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "SoloTryOutVM"
private const val STOP_TIMEOUT_MS = 5000L

enum class PdfPipelineStep(val label: String, val progress: Float) {
    IDLE("", 0f),
    READING("Membaca PDF…", 0.25f),
    ANALYZING("Menganalisis materi…", 0.50f),
    GENERATING("Menyusun soal numerasi…", 0.78f),
    VALIDATING("Validasi soal…", 0.94f)
}

data class PdfFlowState(
    val selectedPdf: SelectedPdfMetadata? = null,
    val preCheck: PdfPreCheckResult? = null,
    val step: PdfPipelineStep = PdfPipelineStep.IDLE,
    val activeUploadId: String = "",
    val activeConfig: PdfGenerationConfig? = null,
    val reviewQuestions: List<QuestionItem> = emptyList(),
    val removedQuestionIds: Set<String> = emptySet(),
    val errorMessage: String? = null,
    val isSaving: Boolean = false
)

data class PracticeSessionState(
    val isActive: Boolean = false,
    val mode: PracticeMode = PracticeMode.FOKUS,
    val topicTitle: String = "",
    val cpElement: String = CpElement.BILANGAN.label,
    val sourceType: String = "BAWAAN",
    val questions: List<QuestionItem> = emptyList(),
    val currentIndex: Int = 0,
    val selectedAnswers: Map<Int, String> = emptyMap(),
    val checkedIndices: Set<Int> = emptySet(),
    val hintLevelShown: Map<Int, Int> = emptyMap(),
    val aiHints: Map<Int, String> = emptyMap(),
    val loadingHintIndex: Int? = null,
    val kilatFeedback: Map<Int, String> = emptyMap(),
    val elapsedSeconds: Int = 0,
    val remainingSeconds: Int? = null,
    val isFinished: Boolean = false,
    val isSubmittingFinish: Boolean = false,
    val earnedPoints: Long = 0L,
    val saveError: String? = null,
    val pendingPdfUploadId: String = ""
)

class SoloTryOutViewModel(
    private val repository: SoloTryOutRepository,
    private val aiService: AiService,
    val currentUserId: String
) : ViewModel() {

    private fun <T> kotlinx.coroutines.flow.Flow<T>.toUiStateFlow(): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Stream error", root)
                emit(UiState.Error(root.localizedMessage ?: "Gagal memuat data Firestore."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow()

    val pdfUploadsState: StateFlow<UiState<List<PdfUpload>>> =
        repository.observePdfUploads(currentUserId).toUiStateFlow()

    private val _deletedHistoryIds = MutableStateFlow<Set<String>>(emptySet())

    // Struktur data array reaktif (historyList) untuk Riwayat Upload PDF (maks. 10 item FIFO)
    val historyListState: StateFlow<List<PdfUpload>> =
        combine(pdfUploadsState, _deletedHistoryIds) { state, deletedIds ->
            val raw = (state as? UiState.Success)?.data ?: emptyList()
            val visible = raw.filterNot { it.id in deletedIds }
            trimHistoryListToMax(visible)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val questionsState: StateFlow<UiState<List<QuestionItem>>> =
        repository.observeQuestions(currentUserId).toUiStateFlow()

    val attemptsState: StateFlow<UiState<List<PracticeAttempt>>> =
        repository.observeAttempts(currentUserId).toUiStateFlow()

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard(currentUserId).toUiStateFlow()

    // Fallback flows untuk lazy loading menu saat tab belum diaktifkan (PROMPT UPDATE v2.1)
    val emptyQuestionsState: StateFlow<UiState<List<QuestionItem>>> =
        MutableStateFlow(UiState.Success(emptyList()))
    val emptyAttemptsState: StateFlow<UiState<List<PracticeAttempt>>> =
        MutableStateFlow(UiState.Success(emptyList()))
    val emptyLeaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        MutableStateFlow(UiState.Success(emptyList()))

    private val _pdfFlowState = MutableStateFlow(PdfFlowState())
    val pdfFlowState: StateFlow<PdfFlowState> = _pdfFlowState.asStateFlow()

    private val _practiceState = MutableStateFlow(PracticeSessionState())
    val practiceState: StateFlow<PracticeSessionState> = _practiceState.asStateFlow()

    private val _adaptiveRecommendations = MutableStateFlow<UiState<List<QuestionItem>>?>(null)
    val adaptiveRecommendations: StateFlow<UiState<List<QuestionItem>>?> = _adaptiveRecommendations.asStateFlow()

    private val _examInfoState = MutableStateFlow<UiState<GroundedExamInfo>?>(null)
    val examInfoState: StateFlow<UiState<GroundedExamInfo>?> = _examInfoState.asStateFlow()

    private val _notifications = MutableStateFlow<List<String>>(
        listOf("Selamat datang di SoloTryOut! Unggah PDF materi atau pilih topik CP Kemendikdasmen untuk mulai.")
    )
    val notifications: StateFlow<List<String>> = _notifications.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _loadingReviewQuizUploadId = MutableStateFlow<String?>(null)
    val loadingReviewQuizUploadId: StateFlow<String?> = _loadingReviewQuizUploadId.asStateFlow()

    private var timerJob: Job? = null
    private var preCheckJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun updateMajorAndGrade(major: Major, grade: Int, name: String? = null) {
        viewModelScope.launch {
            val res = repository.updateMajorAndGrade(major, grade, name, markOnboardingDone = true)
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan profil jurusan."
            } else {
                _actionMessage.value = "Profil diperbarui ke ${major.displayName} Kelas $grade."
            }
        }
    }

    // --- PDF UPLOAD & AI GENERATION PIPELINE ---
    fun setSelectedPdf(metadata: SelectedPdfMetadata) {
        preCheckJob?.cancel()
        _pdfFlowState.value = PdfFlowState(selectedPdf = metadata)
        preCheckJob = viewModelScope.launch {
            val check = aiService.preCheckPdfNumericContent(metadata.bytes, metadata.filename)
            if (check.isSuccess) {
                _pdfFlowState.update { it.copy(preCheck = check.getOrNull()) }
            }
        }
    }

    fun resetPdfFlow() {
        preCheckJob?.cancel()
        val currentPdf = _pdfFlowState.value.selectedPdf
        if (currentPdf != null) {
            repository.purgePdfMemoryAndCache(currentPdf)
        }
        _pdfFlowState.value = PdfFlowState()
    }

    fun generateQuestionsFromSelectedPdf(config: PdfGenerationConfig, profile: UserProfile?) {
        val pdf = _pdfFlowState.value.selectedPdf ?: return
        if (_pdfFlowState.value.step != PdfPipelineStep.IDLE) return
        preCheckJob?.cancel()
        val existingUploadId = _pdfFlowState.value.activeUploadId
        viewModelScope.launch {
            _pdfFlowState.update {
                it.copy(
                    step = PdfPipelineStep.READING,
                    activeConfig = config,
                    errorMessage = null
                )
            }
            val uploadId = if (existingUploadId.isNotBlank()) {
                val statusReset = repository.updatePdfUploadStatus(existingUploadId, "processing", 0)
                if (statusReset.isFailure) {
                    val created = repository.createPdfUpload(
                        filename = pdf.filename,
                        pageCount = pdf.pageCount,
                        major = config.major,
                        topic = config.specificTopic.ifBlank { _pdfFlowState.value.preCheck?.detectedTopic ?: "Materi PDF" }
                    )
                    if (created.isFailure) {
                        _pdfFlowState.update {
                            it.copy(
                                step = PdfPipelineStep.IDLE,
                                errorMessage = created.exceptionOrNull()?.localizedMessage ?: "Gagal mencatat upload."
                            )
                        }
                        return@launch
                    }
                    created.getOrThrow()
                } else {
                    existingUploadId
                }
            } else {
                val uploadRes = repository.createPdfUpload(
                    filename = pdf.filename,
                    pageCount = pdf.pageCount,
                    major = config.major,
                    topic = config.specificTopic.ifBlank { _pdfFlowState.value.preCheck?.detectedTopic ?: "Materi PDF" }
                )
                if (uploadRes.isFailure) {
                    _pdfFlowState.update {
                        it.copy(
                            step = PdfPipelineStep.IDLE,
                            errorMessage = uploadRes.exceptionOrNull()?.localizedMessage ?: "Gagal mencatat upload."
                        )
                    }
                    return@launch
                }
                uploadRes.getOrThrow()
            }
            _pdfFlowState.update { it.copy(activeUploadId = uploadId, step = PdfPipelineStep.ANALYZING) }

            delay(350L)
            _pdfFlowState.update { it.copy(step = PdfPipelineStep.GENERATING) }

            val genRes = aiService.generateQuestionsFromPdf(
                pdfBytes = pdf.bytes,
                filename = pdf.filename,
                config = config,
                detectedSubject = _pdfFlowState.value.preCheck?.detectedSubject.orEmpty()
            )
            if (genRes.isFailure) {
                repository.updatePdfUploadStatus(uploadId, "failed", 0)
                _pdfFlowState.update {
                    it.copy(
                        step = PdfPipelineStep.IDLE,
                        errorMessage = genRes.exceptionOrNull()?.localizedMessage ?: "Gagal menyusun soal dari PDF."
                    )
                }
                return@launch
            }

            _pdfFlowState.update { it.copy(step = PdfPipelineStep.VALIDATING) }
            val generated = genRes.getOrThrow().distinctBy { it.questionText.trim().lowercase() }

            // Simpan soal ke Firestore segera saat status menjadi "review_ready"
            // agar data soal dipertahankan meski user menutup halaman review.
            val saveRes = repository.saveGeneratedQuestionsForReview(uploadId, generated, profile)
            if (saveRes.isFailure) {
                repository.updatePdfUploadStatus(uploadId, "failed", 0)
                _pdfFlowState.update {
                    it.copy(
                        step = PdfPipelineStep.IDLE,
                        errorMessage = saveRes.exceptionOrNull()?.localizedMessage
                            ?: "Gagal menyimpan soal berstatus Siap Review."
                    )
                }
                return@launch
            }

            val persistedQuestions = saveRes.getOrThrow()
            _pdfFlowState.update {
                it.copy(
                    step = PdfPipelineStep.IDLE,
                    reviewQuestions = persistedQuestions,
                    removedQuestionIds = emptySet()
                )
            }
        }
    }

    fun updateReviewQuestion(index: Int, updated: QuestionItem) {
        _pdfFlowState.update { state ->
            val list = state.reviewQuestions.toMutableList()
            if (index in list.indices) {
                list[index] = updated
            }
            state.copy(reviewQuestions = list)
        }
    }

    fun deleteReviewQuestion(index: Int) {
        _pdfFlowState.update { state ->
            val list = state.reviewQuestions.toMutableList()
            val updatedRemoved = state.removedQuestionIds.toMutableSet()
            if (index in list.indices) {
                val removed = list.removeAt(index)
                if (removed.id.isNotBlank()) {
                    updatedRemoved.add(removed.id)
                }
            }
            state.copy(reviewQuestions = list, removedQuestionIds = updatedRemoved)
        }
    }

    fun regenerateReviewQuestions(profile: UserProfile?) {
        val cfg = _pdfFlowState.value.activeConfig ?: return
        generateQuestionsFromSelectedPdf(cfg, profile)
    }

    fun saveReviewedQuestions(profile: UserProfile?, startPracticeNow: Boolean, onSaved: () -> Unit) {
        val state = _pdfFlowState.value
        val toSave = state.reviewQuestions
        if (toSave.isEmpty()) return

        viewModelScope.launch {
            _pdfFlowState.update { it.copy(isSaving = true, errorMessage = null) }
            val activeUploadId = state.activeUploadId
            val selectedPdfMeta = state.selectedPdf

            val syncRes = if (activeUploadId.isNotBlank()) {
                repository.syncReviewedQuestions(
                    uploadId = activeUploadId,
                    questions = toSave,
                    removedQuestionIds = state.removedQuestionIds
                )
            } else {
                Result.success(Unit)
            }

            if (syncRes.isFailure) {
                _pdfFlowState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = syncRes.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan perubahan soal."
                    )
                }
                return@launch
            }

            // Hapus data file PDF asli dari memori & cache agar aplikasi tetap ringan (optimasi storage)
            repository.purgePdfMemoryAndCache(selectedPdfMeta)

            val pdfName = selectedPdfMeta?.filename ?: "Materi PDF"
            _notifications.update {
                listOf("${toSave.size} soal siap dikerjakan dari PDF $pdfName.") + it.take(9)
            }
            _actionMessage.value = if (startPracticeNow) {
                "${toSave.size} soal siap dikerjakan. Selesaikan kuis untuk mengubah status ke Selesai."
            } else {
                "${toSave.size} soal dipertahankan. Ketuk 'Siap Review' di riwayat kapan saja untuk mulai kuis."
            }
            _pdfFlowState.value = PdfFlowState()
            if (startPracticeNow) {
                startPracticeWithQuestions(
                    mode = PracticeMode.PDF_SAYA,
                    topicTitle = toSave.firstOrNull()?.topic ?: pdfName,
                    cpElement = toSave.firstOrNull()?.cpElement ?: CpElement.BILANGAN.label,
                    sourceType = "PDF",
                    questions = toSave,
                    pendingPdfUploadId = activeUploadId
                )
            }
            onSaved()
        }
    }

    /**
     * Membuka halaman kuis dari item riwayat PDF berstatus "Siap Review".
     * Status tetap "review_ready" sampai user benar-benar menyelesaikan sesi kuis.
     */
    fun startQuizFromPdfHistory(upload: PdfUpload) {
        if (!isReviewReadyClickable(upload.status) || _loadingReviewQuizUploadId.value != null) return
        viewModelScope.launch {
            _loadingReviewQuizUploadId.value = upload.id
            val res = repository.getQuestionsForPdfUpload(
                uploadId = upload.id,
                fallbackFilename = upload.filename,
                expectedLimit = upload.questionsGenerated.toInt().coerceIn(1, 50)
            )
            _loadingReviewQuizUploadId.value = null
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Gagal memuat soal kuis PDF."
                return@launch
            }
            val loadedQuestions = res.getOrThrow()
            if (loadedQuestions.isEmpty()) {
                _actionMessage.value = "Data soal untuk ${upload.filename} belum tersimpan. Silakan buat ulang dari PDF."
                return@launch
            }
            startPracticeWithQuestions(
                mode = PracticeMode.PDF_SAYA,
                topicTitle = upload.topic.ifBlank { loadedQuestions.first().topic.ifBlank { upload.filename } },
                cpElement = loadedQuestions.first().cpElement.ifBlank { CpElement.BILANGAN.label },
                sourceType = "PDF",
                questions = loadedQuestions,
                pendingPdfUploadId = upload.id
            )
        }
    }

    fun deletePdfHistoryItem(uploadId: String) {
        if (uploadId.isBlank()) return
        _deletedHistoryIds.update { it + uploadId }
        viewModelScope.launch {
            val res = repository.deletePdfUpload(uploadId)
            if (res.isFailure) {
                _deletedHistoryIds.update { it - uploadId }
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus riwayat PDF."
            } else {
                _actionMessage.value = "Riwayat upload PDF dihapus."
            }
        }
    }

    // --- QUESTION BANK ACTIONS ---
    fun toggleFavoriteQuestion(question: QuestionItem) {
        viewModelScope.launch {
            val res = if (question.id.startsWith("bawaan_")) {
                repository.saveBuiltInQuestionAsFavorite(question)
            } else {
                repository.toggleFavorite(question.id, !question.favorite)
            }
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Gagal mengubah status favorit."
            } else {
                _actionMessage.value = "Status favorit soal diperbarui."
            }
        }
    }

    fun deleteSavedQuestion(questionId: String) {
        viewModelScope.launch {
            val res = repository.deleteQuestion(questionId)
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus soal."
            } else {
                _actionMessage.value = "Soal dihapus dari Bank Soal Pribadi."
            }
        }
    }

    // --- PRACTICE MODES ---
    fun startPracticeMode(
        mode: PracticeMode,
        major: Major,
        topicTitle: String? = null,
        cpElement: String? = null,
        savedPdfQuestions: List<QuestionItem> = emptyList(),
        requestedCount: Int? = null
    ) {
        val pool = when (mode) {
            PracticeMode.PDF_SAYA -> {
                val pdfOnly = savedPdfQuestions.filter { it.sourceType == "PDF" }
                if (pdfOnly.isNotEmpty()) pdfOnly.take(requestedCount ?: 10) else savedPdfQuestions.take(requestedCount ?: 10)
            }
            PracticeMode.KILAT -> {
                val matchingSaved = savedPdfQuestions.filter {
                    topicTitle == null || it.topic.contains(topicTitle, ignoreCase = true)
                }
                val builtIn = CurriculumCatalog.questionsForMode(major, topicTitle, count = 12)
                (matchingSaved + builtIn)
                    .distinctBy { it.questionText }
                    .take(requestedCount ?: 5)
            }
            PracticeMode.SIMULASI -> {
                val target = requestedCount ?: 10
                (CurriculumCatalog.questionsForMode(major, topicTitle, count = target) + savedPdfQuestions)
                    .distinctBy { it.questionText }
                    .take(target)
            }
            PracticeMode.FOKUS -> {
                val target = requestedCount ?: 6
                val matchingSaved = savedPdfQuestions.filter {
                    topicTitle == null || it.topic.contains(topicTitle, ignoreCase = true)
                }
                (matchingSaved + CurriculumCatalog.questionsForMode(major, topicTitle, count = target))
                    .distinctBy { it.questionText }
                    .take(target)
            }
        }

        if (pool.isEmpty()) {
            _actionMessage.value = "Belum ada soal di Bank Soal PDF Saya. Unggah PDF materi terlebih dahulu."
            return
        }

        val resolvedSource = when {
            pool.all { it.sourceType == "PDF" } -> "PDF"
            pool.any { it.sourceType == "PDF" } -> "CAMPURAN"
            else -> "BAWAAN"
        }

        startPracticeWithQuestions(
            mode = mode,
            topicTitle = topicTitle ?: pool.first().topic,
            cpElement = cpElement ?: pool.first().cpElement,
            sourceType = resolvedSource,
            questions = pool
        )
    }

    fun startPracticeWithQuestions(
        mode: PracticeMode,
        topicTitle: String,
        cpElement: String,
        sourceType: String,
        questions: List<QuestionItem>,
        pendingPdfUploadId: String = ""
    ) {
        timerJob?.cancel()
        val initialTimer = if (mode.hasTimer) questions.size * 90 else null
        _practiceState.value = PracticeSessionState(
            isActive = true,
            mode = mode,
            topicTitle = topicTitle,
            cpElement = cpElement,
            sourceType = sourceType,
            questions = questions,
            remainingSeconds = initialTimer,
            pendingPdfUploadId = pendingPdfUploadId
        )
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val cur = _practiceState.value
                if (!cur.isActive || cur.isFinished) break
                val nextElapsed = cur.elapsedSeconds + 1
                val nextRemaining = cur.remainingSeconds?.let { (it - 1).coerceAtLeast(0) }
                _practiceState.update {
                    it.copy(
                        elapsedSeconds = nextElapsed,
                        remainingSeconds = nextRemaining
                    )
                }
                if (nextRemaining == 0) {
                    finishPracticeSession(profile = (profileState.value as? UiState.Success)?.data)
                    break
                }
            }
        }
    }

    fun selectAnswer(index: Int, letter: String) {
        _practiceState.update { state ->
            if (index in state.checkedIndices) state
            else state.copy(selectedAnswers = state.selectedAnswers + (index to letter))
        }
    }

    fun checkCurrentAnswer(index: Int) {
        val state = _practiceState.value
        val question = state.questions.getOrNull(index) ?: return
        val selected = state.selectedAnswers[index] ?: return
        _practiceState.update { it.copy(checkedIndices = it.checkedIndices + index) }

        if (state.mode == PracticeMode.KILAT) {
            val isCorrect = selected.equals(question.correctAnswer, ignoreCase = true)
            viewModelScope.launch {
                val res = aiService.generateKilatFeedback(question, selected, isCorrect)
                if (res.isSuccess) {
                    _practiceState.update { st ->
                        st.copy(kilatFeedback = st.kilatFeedback + (index to res.getOrThrow()))
                    }
                }
            }
        }
    }

    fun requestNextHint(index: Int) {
        val state = _practiceState.value
        val question = state.questions.getOrNull(index) ?: return
        val currentLevel = state.hintLevelShown[index] ?: 0
        if (currentLevel >= 3) return
        val nextLevel = currentLevel + 1

        _practiceState.update {
            it.copy(hintLevelShown = it.hintLevelShown + (index to nextLevel))
        }

        // If built-in hints don't cover this level, fetch fast AI hint via OpenRouter
        if (question.hints.size < nextLevel) {
            if (state.loadingHintIndex == index) return
            viewModelScope.launch {
                _practiceState.update { it.copy(loadingHintIndex = index) }
                val res = aiService.generateFastHint(question, nextLevel)
                _practiceState.update { st ->
                    st.copy(
                        loadingHintIndex = null,
                        aiHints = if (res.isSuccess) st.aiHints + (index to res.getOrThrow()) else st.aiHints
                    )
                }
            }
        }
    }

    fun navigatePracticeQuestion(newIndex: Int) {
        _practiceState.update { state ->
            if (newIndex in state.questions.indices) state.copy(currentIndex = newIndex) else state
        }
    }

    fun finishPracticeSession(profile: UserProfile?) {
        val state = _practiceState.value
        if (!state.isActive || state.isFinished || state.isSubmittingFinish) return
        timerJob?.cancel()
        _practiceState.update { it.copy(isSubmittingFinish = true) }

        val correctCount = state.questions.indices.count { idx ->
            state.selectedAnswers[idx].equals(state.questions[idx].correctAnswer, ignoreCase = true)
        }
        val major = Major.fromRaw(profile?.major)

        viewModelScope.launch {
            val res = repository.recordPracticeAttempt(
                mode = state.mode,
                major = major,
                topic = state.topicTitle,
                cpElement = state.cpElement,
                sourceType = state.sourceType,
                totalQuestions = state.questions.size,
                correctCount = correctCount,
                durationSeconds = state.elapsedSeconds,
                profile = profile
            )
            // Setelah user menyelesaikan soal dari PDF: hapus PDF asli agar aplikasi tidak berat & ubah status jadi "Selesai"
            if (state.pendingPdfUploadId.isNotBlank()) {
                repository.completePdfUploadAfterPractice(
                    uploadId = state.pendingPdfUploadId,
                    questionsGenerated = state.questions.size
                )
            }
            _practiceState.update {
                it.copy(
                    isFinished = true,
                    isSubmittingFinish = false,
                    checkedIndices = it.questions.indices.toSet(),
                    earnedPoints = res.getOrDefault(0L),
                    saveError = res.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    companion object {
        /**
         * Menentukan apakah item riwayat PDF berstatus "Siap Review" dapat diklik untuk membuka kuis.
         */
        fun isReviewReadyClickable(status: String): Boolean = status == "review_ready"

        /**
         * Status PDF tetap "review_ready" saat user menutup halaman, dan hanya berubah menjadi
         * "completed" ("Selesai") setelah user menyelesaikan sesi kuis soal tersebut.
         */
        fun resolveNextPdfStatusAfterQuiz(currentStatus: String): String =
            if (currentStatus == "review_ready") "completed" else currentStatus

        /**
         * Memotong array historyList agar maksimal menyimpan 10 data terbaru (manajemen FIFO).
         * Data di atas batas ke-10 (riwayat paling lama) otomatis terbuang.
         */
        fun trimHistoryListToMax(
            rawList: List<PdfUpload>,
            maxItems: Int = AppConfig.MAX_PDF_HISTORY_STORED
        ): List<PdfUpload> = rawList.take(maxItems.coerceAtLeast(0))

        /**
         * Logika filtering array historyList untuk tampilan preview halaman utama:
         * secara default hanya mengembalikan 5 item teratas, atau seluruh 10 item jika diperluas.
         */
        fun filterPreviewHistory(
            historyList: List<PdfUpload>,
            isExpanded: Boolean,
            previewLimit: Int = AppConfig.MAX_PDF_HISTORY_PREVIEW
        ): List<PdfUpload> = if (isExpanded) {
            trimHistoryListToMax(historyList)
        } else {
            historyList.take(previewLimit.coerceAtLeast(0))
        }
    }

    fun closePracticeSession() {
        timerJob?.cancel()
        _practiceState.value = PracticeSessionState()
    }

    // --- ADAPTIVE AI RECOMMENDATIONS (OpenRouter) ---
    fun loadAdaptiveRecommendations(profile: UserProfile?, attempts: List<PracticeAttempt>) {
        if (_adaptiveRecommendations.value is UiState.Loading) return
        val major = Major.fromRaw(profile?.major)
        val grade = profile?.grade?.toInt() ?: 10
        val weakTopics = attempts
            .groupBy { it.topic }
            .mapValues { (_, list) ->
                val tot = list.sumOf { it.totalQuestions }.coerceAtLeast(1L)
                val cor = list.sumOf { it.correctCount }
                (cor * 100.0) / tot
            }
            .entries
            .sortedBy { it.value }
            .take(2)
            .map { it.key }

        val totalQ = attempts.sumOf { it.totalQuestions }
        val totalC = attempts.sumOf { it.correctCount }
        val summary = if (totalQ > 0) {
            "Total $totalQ soal dikerjakan, akurasi ${(totalC * 100 / totalQ)}%."
        } else {
            "Pengguna baru memulai latihan numerasi."
        }

        viewModelScope.launch {
            _adaptiveRecommendations.value = UiState.Loading
            val res = aiService.generateAdaptiveRecommendations(major, grade, weakTopics, summary)
            _adaptiveRecommendations.value = if (res.isSuccess) {
                UiState.Success(res.getOrThrow())
            } else {
                UiState.Error(res.exceptionOrNull()?.localizedMessage ?: "Gagal membuat rekomendasi adaptif.")
            }
        }
    }

    // --- EXAM & CURRICULUM INFO (OpenRouter) ---
    fun fetchGroundedExamInfo(major: Major, query: String) {
        if (_examInfoState.value is UiState.Loading) return
        viewModelScope.launch {
            _examInfoState.value = UiState.Loading
            val res = aiService.fetchExamAndCurriculumInfo(major, query)
            _examInfoState.value = if (res.isSuccess) {
                UiState.Success(res.getOrThrow())
            } else {
                UiState.Error(res.exceptionOrNull()?.localizedMessage ?: "Gagal mencari informasi terkini.")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}
