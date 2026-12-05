package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.config.AppConfig
import com.example.data.AiService
import com.example.data.SoloTryOutRepository
import com.example.model.CpElement
import com.example.model.Major
import com.example.model.PracticeMode
import com.example.model.UiState
import com.example.secure.CryptoManager
import com.example.secure.KeyLoader
import com.example.secure.SecureLocalStore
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
import com.example.util.rememberReduceMotionEnabled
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

        val repository = SoloTryOutRepository(applicationContext)
        val aiService = AiService(applicationContext)

        setContent {
            val reduceMotion = rememberReduceMotionEnabled()
            val targetKeyFile = remember { KeyLoader.resolveMasterKeyPath(applicationContext) }
            var isProvisioningKey by remember {
                mutableStateOf(KeyLoader.isFirstTimeProvisioningNeeded(applicationContext))
            }
            var provisioningProgress by remember { mutableFloatStateOf(0.08f) }
            var provisioningStatus by remember {
                mutableStateOf("Memeriksa keamanan master key eksternal...")
            }
            var masterKeyResult by remember {
                mutableStateOf(
                    if (isProvisioningKey) Result.failure(IllegalStateException("Menyiapkan master key perdana..."))
                    else KeyLoader.loadMasterKey(applicationContext)
                )
            }
            var showSplash by rememberSaveable { mutableStateOf(true) }
            var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

            LaunchedEffect(isProvisioningKey) {
                if (isProvisioningKey) {
                    val result = KeyLoader.provisionExternalMasterKey(
                        targetFile = targetKeyFile,
                        stepDelayMs = if (reduceMotion) 0L else 240L
                    ) { progress, status ->
                        provisioningProgress = progress
                        provisioningStatus = status
                    }
                    masterKeyResult = result
                    isProvisioningKey = false
                    if (result.isSuccess) {
                        showSplash = false
                    }
                }
            }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            val keyFailure = masterKeyResult.exceptionOrNull()
            if (isProvisioningKey) {
                SoloTryOutTheme(major = Major.SMA) {
                    MasterKeyProvisioningScreen(
                        progress = provisioningProgress,
                        statusText = provisioningStatus,
                        targetPath = targetKeyFile.absolutePath,
                        reduceMotion = reduceMotion
                    )
                }
            } else if (keyFailure != null) {
                SoloTryOutTheme(major = Major.SMA) {
                    MasterKeyErrorScreen(
                        errorMessage = keyFailure.localizedMessage ?: "Master key tidak ditemukan.",
                        targetPath = targetKeyFile.absolutePath,
                        onRetry = {
                            masterKeyResult = KeyLoader.loadMasterKey(applicationContext)
                        },
                        onGenerateKey = {
                            if (targetKeyFile.exists()) {
                                targetKeyFile.delete()
                            }
                            provisioningProgress = 0.08f
                            provisioningStatus = "Menyiapkan keamanan master key eksternal..."
                            isProvisioningKey = true
                        }
                    )
                }
            } else if (showSplash) {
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
                    val masterKeyBytes = masterKeyResult.getOrThrow()
                    val secureLocalStore = remember(masterKeyBytes) {
                        SecureLocalStore(applicationContext, CryptoManager(masterKeyBytes))
                    }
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
                        AuthenticatedSoloTryOutApp(
                            viewModel = vm,
                            secureLocalStore = secureLocalStore
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MasterKeyProvisioningScreen(
    progress: Float,
    statusText: String,
    targetPath: String,
    reduceMotion: Boolean
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(
                durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS,
                easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
            )
        },
        label = "master_key_provisioning_progress"
    )
    val percent = (animatedProgress * 100).toInt().coerceIn(0, 100)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_icon_play_1796218927120),
                    contentDescription = "Logo SoloTryOut",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                )

                Text(
                    text = "SoloTryOut",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Menyiapkan Master Key",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "$percent%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .testTag("master_key_loading_bar"),
                            strokeCap = StrokeCap.Round
                        )

                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "Path eksternal: $targetPath",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MasterKeyErrorScreen(
    errorMessage: String,
    targetPath: String,
    onRetry: () -> Unit,
    onGenerateKey: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier.widthIn(max = 500.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.errorContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Text(
                        text = "Sistem Keamanan: Master Key Tidak Ditemukan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.error
                    )

                    Text(
                        text = "Sesuai standar PROMPT UPDATE v2.1, aplikasi menolak start tanpa file master key enkripsi yang sah di luar folder aplikasi.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Path yang diperiksa:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = targetPath,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Button(
                        onClick = onGenerateKey,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Inisialisasi Master Key di Path Eksternal")
                    }

                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Coba Lagi")
                    }
                }
            }
        }
    }
}


@Composable
private fun AuthenticatedSoloTryOutApp(
    viewModel: SoloTryOutViewModel,
    secureLocalStore: SecureLocalStore
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val reduceMotion = rememberReduceMotionEnabled()

    // Lazy Loading Menu (PROMPT UPDATE v2.1): Hanya 1 menu default (DASBOR) yang di-load saat startup
    var currentTab by rememberSaveable { mutableStateOf(MainTab.DASBOR) }
    val loadedTabs = rememberSaveable { mutableSetOf(MainTab.DASBOR.name) }
    LaunchedEffect(currentTab) {
        loadedTabs.add(currentTab.name)
    }

    val practiceState by viewModel.practiceState.collectAsStateWithLifecycle()

    // 1. Menu Default (DASBOR) streams
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val pdfUploadsState by viewModel.pdfUploadsState.collectAsStateWithLifecycle()
    val adaptiveRecommendations by viewModel.adaptiveRecommendations.collectAsStateWithLifecycle()
    val examInfoState by viewModel.examInfoState.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val loadingReviewQuizUploadId by viewModel.loadingReviewQuizUploadId.collectAsStateWithLifecycle()

    // 2. On-Demand Menu streams: Bank Soal & Practice
    val isBankNeeded = (MainTab.BANK_SOAL.name in loadedTabs) || practiceState.isActive
    val questionsState by (if (isBankNeeded) viewModel.questionsState else viewModel.emptyQuestionsState)
        .collectAsStateWithLifecycle()

    // 3. On-Demand Menu streams: Peta Materi & Analitik
    val isAttemptsNeeded = (MainTab.PETA_MATERI.name in loadedTabs) ||
        (MainTab.ANALITIK.name in loadedTabs) ||
        practiceState.isActive
    val attemptsState by (if (isAttemptsNeeded) viewModel.attemptsState else viewModel.emptyAttemptsState)
        .collectAsStateWithLifecycle()

    // 4. On-Demand Menu stream: Leaderboard Analitik
    val isLeaderboardNeeded = MainTab.ANALITIK.name in loadedTabs
    val leaderboardState by (if (isLeaderboardNeeded) viewModel.leaderboardState else viewModel.emptyLeaderboardState)
        .collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    LaunchedEffect(profile) {
        if (profile != null) {
            secureLocalStore.saveUserSessionSnapshot(profile)
        }
    }

    val activeMajor = Major.fromRaw(profile?.major)
    val userGrade = profile?.grade?.toInt() ?: 10
    val savedQuestions = (questionsState as? UiState.Success)?.data ?: emptyList()
    val pdfUploads by viewModel.historyListState.collectAsStateWithLifecycle()
    val attempts = (attemptsState as? UiState.Success)?.data ?: emptyList()
    val leaderboard = (leaderboardState as? UiState.Success)?.data ?: emptyList()

    val pdfFlowState by viewModel.pdfFlowState.collectAsStateWithLifecycle()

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

                var isBottomNavVisible by rememberSaveable { mutableStateOf(true) }
                LaunchedEffect(currentTab) {
                    isBottomNavVisible = true
                }

                val immersiveScrollConnection = remember {
                    var accumulatedDy = 0f
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (source == NestedScrollSource.UserInput) {
                                val dy = available.y
                                if ((dy < 0f && accumulatedDy > 0f) || (dy > 0f && accumulatedDy < 0f)) {
                                    accumulatedDy = 0f
                                }
                                accumulatedDy += dy
                                if (accumulatedDy < -36f && isBottomNavVisible) {
                                    isBottomNavVisible = false
                                    accumulatedDy = 0f
                                } else if (accumulatedDy > 24f && !isBottomNavVisible) {
                                    isBottomNavVisible = true
                                    accumulatedDy = 0f
                                }
                            }
                            return Offset.Zero
                        }
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        modifier = Modifier.nestedScroll(immersiveScrollConnection),
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        floatingActionButton = {
                            AnimatedVisibility(
                                visible = currentTab != MainTab.ANALITIK && (useRail || isBottomNavVisible),
                                enter = if (reduceMotion) {
                                    EnterTransition.None
                                } else {
                                    scaleIn(animationSpec = tween(AppConfig.DURATION_MICRO_INTERACTION_MS, easing = FastOutSlowInEasing)) +
                                        fadeIn(animationSpec = tween(AppConfig.DURATION_MICRO_INTERACTION_MS))
                                },
                                exit = if (reduceMotion) {
                                    ExitTransition.None
                                } else {
                                    scaleOut(animationSpec = tween(AppConfig.DURATION_MICRO_INTERACTION_MS, easing = FastOutSlowInEasing)) +
                                        fadeOut(animationSpec = tween(AppConfig.DURATION_MICRO_INTERACTION_MS))
                                }
                            ) {
                                ExtendedFloatingActionButton(
                                    onClick = {
                                        pdfInitialTopic = ""
                                        viewModel.resetPdfFlow()
                                        showPdfModal = true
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
                                AnimatedVisibility(
                                    visible = isBottomNavVisible,
                                    enter = if (reduceMotion) {
                                        EnterTransition.None
                                    } else {
                                        slideInVertically(
                                            animationSpec = tween(
                                                durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS,
                                                easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
                                            )
                                        ) { it } + fadeIn(
                                            animationSpec = tween(
                                                durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS,
                                                easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
                                            )
                                        )
                                    },
                                    exit = if (reduceMotion) {
                                        ExitTransition.None
                                    } else {
                                        slideOutVertically(
                                            animationSpec = tween(
                                                durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS,
                                                easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
                                            )
                                        ) { it } + fadeOut(
                                            animationSpec = tween(
                                                durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS,
                                                easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
                                            )
                                        )
                                    }
                                ) {
                                    NavigationBar(
                                        windowInsets = WindowInsets.navigationBars,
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
                                            pdfUploads = pdfUploads,
                                            attempts = attempts,
                                            notifications = notifications,
                                            adaptiveRecommendations = adaptiveRecommendations,
                                            examInfoState = examInfoState,
                                            loadingQuizUploadId = loadingReviewQuizUploadId,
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
                                            onOpenReviewQuiz = { upload ->
                                                viewModel.startQuizFromPdfHistory(upload)
                                            },
                                            onDeletePdfHistory = { upload ->
                                                viewModel.deletePdfHistoryItem(upload.id)
                                            },
                                            onSignOut = {
                                                secureLocalStore.clearSession()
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
                                                pdfInitialTopic = topic.title
                                                viewModel.resetPdfFlow()
                                                showPdfModal = true
                                            }
                                        )

                                        MainTab.BANK_SOAL -> QuestionBankScreen(
                                            major = activeMajor,
                                            userName = profile?.name ?: "Pelajar",
                                            savedQuestions = savedQuestions,
                                            onUploadPdfClick = {
                                                pdfInitialTopic = ""
                                                viewModel.resetPdfFlow()
                                                showPdfModal = true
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

                    if (!useRail) {
                        AnimatedVisibility(
                            visible = !isBottomNavVisible,
                            enter = if (reduceMotion) {
                                EnterTransition.None
                            } else {
                                slideInVertically(
                                    animationSpec = tween(
                                        durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS,
                                        easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
                                    )
                                ) { it } + fadeIn(
                                    animationSpec = tween(
                                        durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS,
                                        easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
                                    )
                                )
                            },
                            exit = if (reduceMotion) {
                                ExitTransition.None
                            } else {
                                slideOutVertically(
                                    animationSpec = tween(
                                        durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS,
                                        easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
                                    )
                                ) { it } + fadeOut(
                                    animationSpec = tween(
                                        durationMillis = AppConfig.DURATION_PAGE_TRANSITION_MS,
                                        easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
                                    )
                                )
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                tonalElevation = 4.dp,
                                shadowElevation = 4.dp,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                modifier = Modifier
                                    .height(48.dp)
                                    .pointerInput(Unit) {
                                        detectVerticalDragGestures { _, dragAmount ->
                                            if (dragAmount < -10f) {
                                                isBottomNavVisible = true
                                            }
                                        }
                                    }
                                    .clickable { isBottomNavVisible = true }
                                    .testTag("show_bottom_nav_handle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Tampilkan menu navigasi",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Menu",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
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
