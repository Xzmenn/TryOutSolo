package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    val saveError: String? = null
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

    private var timerJob: Job? = null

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
        _pdfFlowState.value = PdfFlowState(selectedPdf = metadata)
        viewModelScope.launch {
            val check = aiService.preCheckPdfNumericContent(metadata.bytes, metadata.filename)
            if (check.isSuccess) {
                _pdfFlowState.update { it.copy(preCheck = check.getOrNull()) }
            }
        }
    }

    fun resetPdfFlow() {
        _pdfFlowState.value = PdfFlowState()
    }

    fun generateQuestionsFromSelectedPdf(config: PdfGenerationConfig, profile: UserProfile?) {
        val pdf = _pdfFlowState.value.selectedPdf ?: return
        if (_pdfFlowState.value.step != PdfPipelineStep.IDLE) return
        viewModelScope.launch {
            _pdfFlowState.update {
                it.copy(
                    step = PdfPipelineStep.READING,
                    activeConfig = config,
                    errorMessage = null
                )
            }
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
            val uploadId = uploadRes.getOrThrow()
            _pdfFlowState.update { it.copy(activeUploadId = uploadId, step = PdfPipelineStep.ANALYZING) }

            delay(350L)
            _pdfFlowState.update { it.copy(step = PdfPipelineStep.GENERATING) }

            val genRes = aiService.generateQuestionsFromPdf(pdf.bytes, pdf.filename, config)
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
            repository.updatePdfUploadStatus(uploadId, "review_ready", generated.size)

            _pdfFlowState.update {
                it.copy(
                    step = PdfPipelineStep.IDLE,
                    reviewQuestions = generated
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
            if (index in list.indices) {
                list.removeAt(index)
            }
            state.copy(reviewQuestions = list)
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
            val res = repository.saveReviewedQuestions(state.activeUploadId, toSave, profile)
            if (res.isFailure) {
                _pdfFlowState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan soal ke Bank Soal."
                    )
                }
                return@launch
            }

            val pdfName = state.selectedPdf?.filename ?: "Materi PDF"
            _notifications.update {
                listOf("${toSave.size} soal berhasil dibuat dari PDF $pdfName.") + it.take(9)
            }
            _actionMessage.value = "${toSave.size} soal berhasil disimpan ke Bank Soal Pribadi."
            _pdfFlowState.value = PdfFlowState()
            if (startPracticeNow) {
                startPracticeWithQuestions(
                    mode = PracticeMode.PDF_SAYA,
                    topicTitle = toSave.firstOrNull()?.topic ?: pdfName,
                    cpElement = toSave.firstOrNull()?.cpElement ?: CpElement.BILANGAN.label,
                    sourceType = "PDF",
                    questions = toSave
                )
            }
            onSaved()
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
        questions: List<QuestionItem>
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
            remainingSeconds = initialTimer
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
