package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiService
import com.example.data.SoloTryOutRepository
import com.example.model.CpElement
import com.example.model.Major
import com.example.model.PracticeMode
import com.example.model.UiState
import com.example.ui.analytics.AnalyticsAndLeaderboardScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.bank.QuestionBankScreen
import com.example.ui.curriculum.LearningMapScreen
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.onboarding.OnboardingAndSetupScreen
import com.example.ui.onboarding.SplashOverlay
import com.example.ui.pdf.PdfUploadModalSheet
import com.example.ui.practice.PracticeScreen
import com.example.ui.practice.TopicSelectionScreen
import com.example.ui.theme.SoloTryOutTheme
import com.example.util.NetworkMonitor
import com.example.util.configureAppCheck
import com.example.viewmodel.SoloTryOutViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private enum class MainTab(val label: String, val icon: ImageVector) {
    DASBOR("Dasbor", Icons.Rounded.Home),
    PETA_MATERI("Materi", Icons.Rounded.AccountTree),
    BANK_SOAL("Bank Soal", Icons.Rounded.Bookmarks),
    ANALITIK("Analitik", Icons.Rounded.BarChart)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // CRITICAL: Configure App Check BEFORE Firebase AI / ViewModels are created
        configureAppCheck(this, intent)

        val repository = SoloTryOutRepository(applicationContext)
        val aiService = AiService()

        setContent {
            var showSplash by rememberSaveable { mutableStateOf(true) }
            var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            if (showSplash) {
                SoloTryOutTheme(major = Major.SMA) {
                    SplashOverlay(onFinished = { showSplash = false })
                }
            } else {
                val user = currentUser
                if (user == null) {
                    SoloTryOutTheme(major = Major.SMA) {
                        AuthScreen(
                            onAuthSuccess = {
                                currentUser = Firebase.auth.currentUser
                            }
                        )
                    }
                } else {
                    val uid = user.uid
                    key(uid) {
                        val vm: SoloTryOutViewModel = viewModel(
                            key = uid,
                            factory = viewModelFactory {
                                initializer {
                                    SoloTryOutViewModel(
                                        repository = repository,
                                        aiService = aiService,
                                        currentUserId = uid
                                    )
                                }
                            }
                        )
                        AuthenticatedSoloTryOutApp(viewModel = vm)
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedSoloTryOutApp(
    viewModel: SoloTryOutViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val pdfUploadsState by viewModel.pdfUploadsState.collectAsStateWithLifecycle()
    val questionsState by viewModel.questionsState.collectAsStateWithLifecycle()
    val attemptsState by viewModel.attemptsState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val pdfFlowState by viewModel.pdfFlowState.collectAsStateWithLifecycle()
    val practiceState by viewModel.practiceState.collectAsStateWithLifecycle()
    val adaptiveRecommendations by viewModel.adaptiveRecommendations.collectAsStateWithLifecycle()
    val examInfoState by viewModel.examInfoState.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val isOnline by NetworkMonitor.observeIsOnline(context).collectAsStateWithLifecycle(initialValue = true)

    val profile = (profileState as? UiState.Success)?.data
    val activeMajor = Major.fromRaw(profile?.major)
    val userGrade = profile?.grade?.toInt() ?: 10
    val savedQuestions = (questionsState as? UiState.Success)?.data ?: emptyList()
    val pdfUploads = (pdfUploadsState as? UiState.Success)?.data ?: emptyList()
    val attempts = (attemptsState as? UiState.Success)?.data ?: emptyList()
    val leaderboard = (leaderboardState as? UiState.Success)?.data ?: emptyList()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.DASBOR) }
    var topicSelectionMode by rememberSaveable { mutableStateOf<PracticeMode?>(null) }
    var showPdfModal by remember { mutableStateOf(false) }
    var pdfInitialTopic by remember { mutableStateOf("") }
    var snackbarOverrideMessage by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionMessage, snackbarOverrideMessage) {
        val msg = snackbarOverrideMessage ?: actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            snackbarOverrideMessage = null
            viewModel.clearActionMessage()
        }
    }

    SoloTryOutTheme(major = activeMajor) {
        when {
            profileState is UiState.Loading -> {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            profile != null && !profile.onboardingCompleted -> {
                OnboardingAndSetupScreen(
                    initialMajor = activeMajor,
                    initialGrade = userGrade,
                    onCompleteSetup = { selectedMajor, selectedGrade ->
                        viewModel.updateMajorAndGrade(selectedMajor, selectedGrade)
                    }
                )
            }

            practiceState.isActive -> {
                val favoriteTexts = remember(savedQuestions) {
                    savedQuestions.filter { it.favorite }.map { it.questionText }.toSet()
                }
                PracticeScreen(
                    state = practiceState,
                    favoriteQuestionTexts = favoriteTexts,
                    onSelectAnswer = { idx, letter -> viewModel.selectAnswer(idx, letter) },
                    onCheckAnswer = { idx -> viewModel.checkCurrentAnswer(idx) },
                    onRequestHint = { idx -> viewModel.requestNextHint(idx) },
                    onNavigateQuestion = { newIdx -> viewModel.navigatePracticeQuestion(newIdx) },
                    onToggleFavorite = { q -> viewModel.toggleFavoriteQuestion(q) },
                    onFinishSession = { viewModel.finishPracticeSession(profile) },
                    onClose = { viewModel.closePracticeSession() }
                )
            }

            topicSelectionMode != null -> {
                val activeMode = topicSelectionMode!!
                TopicSelectionScreen(
                    mode = activeMode,
                    major = activeMajor,
                    userGrade = userGrade,
                    onSelectTopicAndStart = { topic ->
                        topicSelectionMode = null
                        viewModel.startPracticeMode(
                            mode = activeMode,
                            major = activeMajor,
                            topicTitle = topic.title,
                            cpElement = topic.cpElement.label,
                            savedPdfQuestions = savedQuestions,
                            requestedCount = if (activeMode == PracticeMode.KILAT) 5 else topic.recommendedCount
                        )
                    },
                    onClose = { topicSelectionMode = null }
                )
            }

            else -> {
                if (currentTab != MainTab.DASBOR) {
                    BackHandler { currentTab = MainTab.DASBOR }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        floatingActionButton = {
                            if (currentTab != MainTab.ANALITIK) {
                                ExtendedFloatingActionButton(
                                    onClick = {
                                        if (!isOnline) {
                                            snackbarOverrideMessage = "Mode Offline: butuh internet untuk generate soal PDF."
                                        } else {
                                            pdfInitialTopic = ""
                                            viewModel.resetPdfFlow()
                                            showPdfModal = true
                                        }
                                    },
                                    icon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                                    text = { Text("Upload PDF") },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("fab_upload_pdf")
                                )
                            }
                        },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = currentTab == tab,
                                            onClick = { currentTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    Spacer(modifier = Modifier.weight(0.1f))
                                    MainTab.entries.forEach { tab ->
                                        NavigationRailItem(
                                            selected = currentTab == tab,
                                            onClick = { currentTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                                        )
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 840.dp)
                                ) {
                                    when (currentTab) {
                                        MainTab.DASBOR -> DashboardScreen(
                                            profile = profile,
                                            major = activeMajor,
                                            isOnline = isOnline,
                                            pdfUploads = pdfUploads,
                                            attempts = attempts,
                                            notifications = notifications,
                                            adaptiveRecommendations = adaptiveRecommendations,
                                            examInfoState = examInfoState,
                                            onOpenUploadPdf = {
                                                pdfInitialTopic = ""
                                                viewModel.resetPdfFlow()
                                                showPdfModal = true
                                            },
                                            onStartPracticeMode = { mode, topic ->
                                                if (topic == null && mode != PracticeMode.PDF_SAYA) {
                                                    topicSelectionMode = mode
                                                } else {
                                                    viewModel.startPracticeMode(
                                                        mode = mode,
                                                        major = activeMajor,
                                                        topicTitle = topic,
                                                        savedPdfQuestions = savedQuestions
                                                    )
                                                }
                                            },
                                            onPracticeCustomQuestions = { title, list ->
                                                viewModel.startPracticeWithQuestions(
                                                    mode = PracticeMode.FOKUS,
                                                    topicTitle = title,
                                                    cpElement = list.firstOrNull()?.cpElement ?: CpElement.BILANGAN.label,
                                                    sourceType = "BAWAAN",
                                                    questions = list
                                                )
                                            },
                                            onLoadAdaptiveRecommendations = {
                                                viewModel.loadAdaptiveRecommendations(profile, attempts)
                                            },
                                            onFetchExamInfo = { query ->
                                                viewModel.fetchGroundedExamInfo(activeMajor, query)
                                            },
                                            onUpdateMajorAndGrade = { m, g ->
                                                viewModel.updateMajorAndGrade(m, g)
                                            },
                                            onSignOut = {
                                                signOut(
                                                    credentialManager = credentialManager,
                                                    scope = scope
                                                )
                                            }
                                        )

                                        MainTab.PETA_MATERI -> LearningMapScreen(
                                            major = activeMajor,
                                            userGrade = userGrade,
                                            attempts = attempts,
                                            onStartTopicFocus = { topic ->
                                                viewModel.startPracticeMode(
                                                    mode = PracticeMode.FOKUS,
                                                    major = activeMajor,
                                                    topicTitle = topic.title,
                                                    cpElement = topic.cpElement.label,
                                                    savedPdfQuestions = savedQuestions
                                                )
                                            },
                                            onUploadPdfForTopic = { topic ->
                                                if (!isOnline) {
                                                    snackbarOverrideMessage = "Mode Offline: butuh internet untuk generate PDF."
                                                } else {
                                                    pdfInitialTopic = topic.title
                                                    viewModel.resetPdfFlow()
                                                    showPdfModal = true
                                                }
                                            }
                                        )

                                        MainTab.BANK_SOAL -> QuestionBankScreen(
                                            major = activeMajor,
                                            userName = profile?.name ?: "Pelajar",
                                            savedQuestions = savedQuestions,
                                            onUploadPdfClick = {
                                                if (!isOnline) {
                                                    snackbarOverrideMessage = "Mode Offline: butuh internet untuk generate PDF."
                                                } else {
                                                    pdfInitialTopic = ""
                                                    viewModel.resetPdfFlow()
                                                    showPdfModal = true
                                                }
                                            },
                                            onPracticeQuestions = { title, list ->
                                                val src = if (list.all { it.sourceType == "PDF" }) "PDF" else "BAWAAN"
                                                viewModel.startPracticeWithQuestions(
                                                    mode = if (src == "PDF") PracticeMode.PDF_SAYA else PracticeMode.FOKUS,
                                                    topicTitle = title,
                                                    cpElement = list.firstOrNull()?.cpElement ?: CpElement.BILANGAN.label,
                                                    sourceType = src,
                                                    questions = list
                                                )
                                            },
                                            onToggleFavorite = { q -> viewModel.toggleFavoriteQuestion(q) },
                                            onDeleteQuestion = { id -> viewModel.deleteSavedQuestion(id) },
                                            onShowMessage = { msg -> snackbarOverrideMessage = msg }
                                        )

                                        MainTab.ANALITIK -> AnalyticsAndLeaderboardScreen(
                                            profile = profile,
                                            attempts = attempts,
                                            leaderboard = leaderboard,
                                            currentUserId = viewModel.currentUserId,
                                            onShowMessage = { msg -> snackbarOverrideMessage = msg }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showPdfModal) {
                    PdfUploadModalSheet(
                        profile = profile,
                        flowState = pdfFlowState,
                        initialTopic = pdfInitialTopic,
                        onDismiss = {
                            showPdfModal = false
                            viewModel.resetPdfFlow()
                        },
                        onPdfInspected = { meta -> viewModel.setSelectedPdf(meta) },
                        onStartGenerate = { cfg -> viewModel.generateQuestionsFromSelectedPdf(cfg, profile) },
                        onUpdateReviewQuestion = { idx, q -> viewModel.updateReviewQuestion(idx, q) },
                        onDeleteReviewQuestion = { idx -> viewModel.deleteReviewQuestion(idx) },
                        onRegenerate = { viewModel.regenerateReviewQuestions(profile) },
                        onSaveQuestions = { startPracticeNow ->
                            viewModel.saveReviewedQuestions(
                                profile = profile,
                                startPracticeNow = startPracticeNow,
                                onSaved = { showPdfModal = false }
                            )
                        }
                    )
                }
            }
        }
    }
}
