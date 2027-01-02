package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.VideoCall
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.auth.signOutUser
import com.example.data.SavedStudyPdf
import com.example.data.ThemeMode
import com.example.pdf.StudyPdfGenerator
import com.example.ui.AiTutorViewModel
import com.example.ui.AppScreen
import com.example.ui.ExamViewModel
import com.example.ui.StudyCallViewModel
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.ConstantsReferenceSheet
import com.example.ui.components.EditProfileSheet
import com.example.ui.components.StartExamModeSheet
import com.example.ui.components.UnlockExamsSheet
import com.example.update.AppUpdateViewModel
import com.example.update.UpdateStatus
import com.example.ui.screens.ActiveStudyCallScreen
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AgentScreen
import com.example.ui.screens.AiTutorScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.DigitalExamScreen
import com.example.ui.screens.ExamPartsScreen
import com.example.ui.screens.ExamResultsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyAnalysisScreen
import com.example.ui.screens.StudyCallsLobbyScreen
import com.example.ui.screens.SubjectListScreen
import com.example.ui.theme.ApexExamTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run synchronously before setContent, ViewModels, or any Firebase API call
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val viewModel: ExamViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val isDarkTheme = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            ApexExamTheme(darkTheme = isDarkTheme) {
                var showSplash by remember { mutableStateOf(true) }
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(450L)
                    showSplash = false
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    ApexExamApp(
                        viewModel = viewModel,
                        isDarkTheme = isDarkTheme,
                    )
                    AnimatedVisibility(
                        visible = showSplash,
                        exit = fadeOut(animationSpec = tween(300)),
                    ) {
                        BravoSplashOverlay()
                    }
                }
            }
        }
    }
}

@Composable
private fun BravoSplashOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_bravo_foreground),
                    contentDescription = "BR@VO",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(84.dp),
                )
            }
            Text(
                text = "BR@VO",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Grade 12 Digital ESSLCE Prep",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ApexExamApp(
    viewModel: ExamViewModel,
    isDarkTheme: Boolean,
    aiTutorViewModel: AiTutorViewModel = viewModel(),
    studyCallViewModel: StudyCallViewModel = viewModel(),
    updateViewModel: AppUpdateViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tutorState by aiTutorViewModel.uiState.collectAsStateWithLifecycle()
    val callState by studyCallViewModel.uiState.collectAsStateWithLifecycle()
    val localVideoTrack by studyCallViewModel.localVideoTrack.collectAsStateWithLifecycle()
    val remoteVideoTracks by studyCallViewModel.remoteVideoTracks.collectAsStateWithLifecycle()
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    var showConstantsSheet by remember { mutableStateOf(false) }
    var pendingExportPdf by remember { mutableStateOf<SavedStudyPdf?>(null) }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        val target = pendingExportPdf
        pendingExportPdf = null
        if (uri != null && target != null) {
            scope.launch {
                val file = aiTutorViewModel.pdfStore.resolveFile(target)
                val msg = if (file == null || !file.exists()) {
                    "Review PDF file is missing or unavailable."
                } else {
                    val res = withContext(Dispatchers.IO) {
                        StudyPdfGenerator.copyPdfToUri(context, file, uri)
                    }
                    if (res.isSuccess) {
                        "Review PDF saved to your selected location."
                    } else {
                        "Could not save PDF copy: ${res.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
                    }
                }
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    val openSavedPdf: (SavedStudyPdf) -> Unit = { pdf ->
        val file = aiTutorViewModel.pdfStore.resolveFile(pdf)
        if (file == null || !file.exists()) {
            scope.launch { snackbarHostState.showSnackbar("Review PDF file is missing or unavailable.") }
        } else if (!StudyPdfGenerator.openPdfExternally(context, file)) {
            scope.launch { snackbarHostState.showSnackbar("No PDF viewer app found on this device.") }
        }
    }

    val shareSavedPdf: (SavedStudyPdf) -> Unit = { pdf ->
        val file = aiTutorViewModel.pdfStore.resolveFile(pdf)
        if (file == null || !file.exists()) {
            scope.launch { snackbarHostState.showSnackbar("Review PDF file is missing or unavailable.") }
        } else if (!StudyPdfGenerator.sharePdf(context, file, "${pdf.subjectName} - ${pdf.examTitle} Review")) {
            scope.launch { snackbarHostState.showSnackbar("Unable to share this PDF right now.") }
        }
    }

    val exportSavedPdf: (SavedStudyPdf) -> Unit = { pdf ->
        pendingExportPdf = pdf
        createPdfLauncher.launch(pdf.fileName)
    }

    DisposableEffect(Unit) {
        val auth = Firebase.auth
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            viewModel.syncAuthState(
                uid = user?.uid,
                displayName = user?.displayName,
                email = user?.email,
                photoUrl = user?.photoUrl?.toString(),
                emailVerified = user?.isEmailVerified == true,
            )
        }
        auth.addAuthStateListener(listener)
        val initial = auth.currentUser
        viewModel.syncAuthState(
            uid = initial?.uid,
            displayName = initial?.displayName,
            email = initial?.email,
            photoUrl = initial?.photoUrl?.toString(),
            emailVerified = initial?.isEmailVerified == true,
        )
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    LaunchedEffect(tutorState.pdfStatusMessage) {
        val msg = tutorState.pdfStatusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        aiTutorViewModel.clearPdfStatus()
    }

    LaunchedEffect(uiState.userId, uiState.displayStudentName) {
        studyCallViewModel.attachUser(uiState.userId, uiState.displayStudentName)
    }

    LaunchedEffect(Unit) {
        updateViewModel.checkForUpdatesOnStart()
    }

    val isExamActive = uiState.currentScreen is AppScreen.DigitalExam ||
        uiState.currentScreen == AppScreen.ActiveCall ||
        uiState.activeExam != null
    LaunchedEffect(isExamActive) {
        updateViewModel.setExamActive(isExamActive)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateViewModel.onHostResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Track whether user initiated a manual check so we show checking, up-to-date, or retryable error feedback
    var pendingManualUpdateFeedback by remember { mutableStateOf(false) }
    LaunchedEffect(updateState.status, pendingManualUpdateFeedback) {
        if (!pendingManualUpdateFeedback) return@LaunchedEffect
        when (val s = updateState.status) {
            is UpdateStatus.Checking -> {
                snackbarHostState.showSnackbar(
                    message = "Checking for updates...",
                    duration = SnackbarDuration.Indefinite,
                )
            }
            is UpdateStatus.UpToDate -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(s.message)
                pendingManualUpdateFeedback = false
            }
            is UpdateStatus.Error -> if (s.release == null) {
                snackbarHostState.currentSnackbarData?.dismiss()
                val action = snackbarHostState.showSnackbar(
                    message = s.message,
                    actionLabel = if (s.canRetry) "Retry" else null,
                    duration = SnackbarDuration.Long,
                )
                if (action == SnackbarResult.ActionPerformed) {
                    pendingManualUpdateFeedback = true
                    updateViewModel.checkForUpdatesManually()
                } else {
                    pendingManualUpdateFeedback = false
                }
            }
            is UpdateStatus.UpdateAvailable -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                pendingManualUpdateFeedback = false
            }
            else -> Unit
        }
    }

    val launchInstallIntent: (android.content.Intent) -> Unit = { intent ->
        val res = runCatching { context.startActivity(intent) }
        if (res.isFailure) {
            updateViewModel.reportInstallerLaunchFailed(
                "Could not open Android's package installer. Please try again.",
            )
        }
    }

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val showBottomBar = (uiState.currentScreen == AppScreen.Home ||
        uiState.currentScreen == AppScreen.AiTutor ||
        uiState.currentScreen == AppScreen.StudyCalls ||
        uiState.currentScreen == AppScreen.Bookmarks) &&
        !(uiState.currentScreen == AppScreen.AiTutor && isImeVisible)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        NavigationBarItem(
                            selected = uiState.currentScreen == AppScreen.Home,
                            onClick = { viewModel.switchTopTab(AppScreen.Home) },
                            colors = navColors,
                            icon = {
                                Icon(
                                    imageVector = if (uiState.currentScreen == AppScreen.Home) Icons.Rounded.School else Icons.Outlined.School,
                                    contentDescription = "Explore streams",
                                )
                            },
                            label = { Text("Explore", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)) },
                            modifier = Modifier.testTag("nav_explore"),
                        )
                        NavigationBarItem(
                            selected = uiState.currentScreen == AppScreen.AiTutor,
                            onClick = { viewModel.switchTopTab(AppScreen.AiTutor) },
                            colors = navColors,
                            icon = {
                                Icon(
                                    imageVector = if (uiState.currentScreen == AppScreen.AiTutor) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                                    contentDescription = "AI Tutor",
                                )
                            },
                            label = { Text("AI Tutor", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)) },
                            modifier = Modifier.testTag("nav_ai_tutor"),
                        )
                        NavigationBarItem(
                            selected = uiState.currentScreen == AppScreen.StudyCalls,
                            onClick = { viewModel.switchTopTab(AppScreen.StudyCalls) },
                            colors = navColors,
                            icon = {
                                Icon(
                                    imageVector = if (uiState.currentScreen == AppScreen.StudyCalls) Icons.Rounded.VideoCall else Icons.Outlined.VideoCall,
                                    contentDescription = "Study video calls",
                                )
                            },
                            label = { Text("Calls", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)) },
                            modifier = Modifier.testTag("nav_calls"),
                        )
                        NavigationBarItem(
                            selected = uiState.currentScreen == AppScreen.Bookmarks,
                            onClick = { viewModel.switchTopTab(AppScreen.Bookmarks) },
                            colors = navColors,
                            icon = {
                                Icon(
                                    imageVector = if (uiState.currentScreen == AppScreen.Bookmarks) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = "Saved and history",
                                )
                            },
                            label = { Text("Saved", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)) },
                            modifier = Modifier.testTag("nav_saved"),
                        )
                    }
                }
            }
        },
    ) { rootPadding ->
        Crossfade(targetState = uiState.currentScreen, label = "screen_crossfade") { screen ->
            when (screen) {
                AppScreen.Home -> {
                    HomeScreen(
                        uiState = uiState,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = { viewModel.toggleDarkMode(isDarkTheme) },
                        onSelectStream = { stream -> viewModel.navigateTo(AppScreen.Subjects(stream)) },
                        onStartFreeExam = { freePart -> viewModel.requestOpenExam(freePart) },
                        onOpenSignIn = { viewModel.showSignInSheet() },
                        onOpenEditProfile = { viewModel.showEditProfileSheet() },
                        onSignOut = {
                            val wasGoogleSignedIn = uiState.isSignedIn
                            viewModel.detachUser()
                            viewModel.clearLocalProfileAndSignOutState()
                            if (wasGoogleSignedIn) {
                                signOutUser(credentialManager = credentialManager, scope = scope)
                            }
                        },
                        onOpenPhysicsExams = { viewModel.openSubject("physics") },
                        onOpenBiologyExams = { viewModel.openSubject("biology") },
                        onOpenChemistryExams = { viewModel.openSubject("chemistry") },
                        onOpenGeographyExams = { viewModel.openSubject("geography") },
                        onOpenEconomicsExams = { viewModel.openSubject("economics") },
                        onOpenHistoryExams = { viewModel.openSubject("history") },
                        onOpenAdmin = { viewModel.navigateTo(AppScreen.Admin) },
                        onOpenMyAnalysis = { viewModel.navigateTo(AppScreen.MyAnalysis) },
                        onOpenAgentMode = { viewModel.switchToAgentMode() },
                        availableUpdateVersion = updateState.activeRelease?.versionName,
                        onCheckForUpdates = {
                            if (updateState.isTransferOrInstallActive) {
                                updateViewModel.showUpdateDialog()
                            } else {
                                pendingManualUpdateFeedback = true
                                updateViewModel.checkForUpdatesManually()
                            }
                        },
                        onOpenUpdateDialog = { updateViewModel.showUpdateDialog() },
                        contentPadding = rootPadding,
                    )
                }

                is AppScreen.Subjects -> {
                    SubjectListScreen(
                        stream = screen.stream,
                        physicsPartCount = uiState.examParts.size,
                        physicsQuestionCount = uiState.examParts.sumOf { it.questions.size },
                        biologyPartCount = uiState.biologyExamParts.size,
                        biologyQuestionCount = uiState.biologyExamParts.sumOf { it.questions.size },
                        chemistryPartCount = uiState.chemistryExamParts.size,
                        chemistryQuestionCount = uiState.chemistryExamParts.sumOf { it.questions.size },
                        geographyPartCount = uiState.geographyExamParts.size,
                        geographyQuestionCount = uiState.geographyExamParts.sumOf { it.questions.size },
                        economicsPartCount = uiState.economicsExamParts.size,
                        economicsQuestionCount = uiState.economicsExamParts.sumOf { it.questions.size },
                        historyPartCount = uiState.historyExamParts.size,
                        historyQuestionCount = uiState.historyExamParts.sumOf { it.questions.size },
                        onBack = { viewModel.navigateBack() },
                        onOpenSubject = { subjectId -> viewModel.openSubject(subjectId) },
                    )
                }

                AppScreen.ExamParts -> {
                    val subjectId = uiState.selectedSubjectId
                    ExamPartsScreen(
                        subjectId = subjectId,
                        subjectTitle = when (subjectId) {
                            "geography" -> "Geography Exams"
                            "economics" -> "Economics Exams"
                            "history" -> "History Exam"
                            "biology" -> "Biology Exams"
                            "chemistry" -> "Chemistry Exams"
                            else -> "Physics Exams"
                        },
                        examParts = uiState.currentSubjectExamParts,
                        isLoading = uiState.currentSubjectLoading,
                        loadError = uiState.currentSubjectError,
                        isSignedIn = uiState.isUnlocked,
                        progressMap = uiState.progressMap,
                        onBack = { viewModel.navigateBack() },
                        onSelectExam = { part -> viewModel.requestOpenExam(part) },
                        onOpenConstants = { showConstantsSheet = true },
                        onOpenSignIn = { viewModel.showSignInSheet() },
                    )
                }

                is AppScreen.DigitalExam -> {
                    val active = uiState.activeExam
                    if (active != null) {
                        DigitalExamScreen(
                            activeState = active,
                            bookmarkedKeys = uiState.bookmarkedKeys,
                            onSelectAnswer = viewModel::selectAnswer,
                            onGoToQuestion = viewModel::goToQuestion,
                            onToggleBookmark = { q ->
                                viewModel.toggleBookmark(
                                    examId = active.exam.id,
                                    examTitle = active.exam.title,
                                    questionNumber = q.number,
                                    questionPreview = q.prompt,
                                )
                            },
                            onOpenConstants = { showConstantsSheet = true },
                            onSubmit = viewModel::submitExam,
                            onExit = { viewModel.navigateBack() },
                        )
                    }
                }

                is AppScreen.Results -> {
                    val examPart = viewModel.getExamPart(screen.result.examId)
                    val nextExam = viewModel.getNextExamAfter(screen.result.examId)
                    val subjectId = examPart?.subjectId ?: "physics"
                    val subjectName = when (subjectId) {
                        "geography" -> "Geography"
                        "economics" -> "Economics"
                        "history" -> "History"
                        "biology" -> "Biology"
                        "chemistry" -> "Chemistry"
                        else -> "Physics"
                    }
                    val existingExamPdf = tutorState.savedPdfs.firstOrNull { it.examId == screen.result.examId }
                    ExamResultsScreen(
                        result = screen.result,
                        examPart = examPart,
                        nextExam = nextExam,
                        isSignedIn = uiState.isSignedIn,
                        isUnlocked = uiState.isUnlocked,
                        syncSaving = uiState.syncSaving,
                        lastSyncSucceeded = uiState.lastSyncSucceeded,
                        explanations = tutorState.explanations,
                        isGeneratingPdf = tutorState.isGeneratingPdf,
                        savedPdfForPrompt = tutorState.latestGeneratedPdf,
                        existingExamPdf = existingExamPdf,
                        onRequestExplanation = { q, userPick, forceRetry ->
                            aiTutorViewModel.requestExplanation(
                                examId = screen.result.examId,
                                question = q,
                                userPick = userPick,
                                forceRetry = forceRetry,
                                subjectName = subjectName,
                                subjectId = subjectId,
                            )
                        },
                        onAskTutor = { q, userPick ->
                            val prompt = aiTutorViewModel.buildFollowUpPrompt(q, userPick)
                            viewModel.switchTopTab(AppScreen.AiTutor)
                            aiTutorViewModel.sendMessage(prompt)
                        },
                        onGeneratePdf = { missed ->
                            aiTutorViewModel.generateReviewPdf(
                                examId = screen.result.examId,
                                examTitle = screen.result.examTitle,
                                subjectName = subjectName,
                                scoreCorrect = screen.result.correctCount,
                                totalScored = screen.result.scoredQuestions,
                                wrongCount = screen.result.wrongCount,
                                skippedCount = screen.result.skippedCount,
                                missedQuestions = missed,
                            )
                        },
                        onOpenPdf = openSavedPdf,
                        onExportPdf = exportSavedPdf,
                        onSharePdf = shareSavedPdf,
                        onDismissPdfPrompt = aiTutorViewModel::clearLatestGeneratedPdf,
                        onDeletePdf = { pdf -> aiTutorViewModel.deleteSavedPdf(pdf.id) },
                        onBackToExams = {
                            viewModel.openSubject(
                                subjectId = examPart?.subjectId ?: uiState.selectedSubjectId,
                                clearResultsFromStack = true,
                            )
                        },
                        onRetry = {
                            if (examPart != null) viewModel.requestOpenExam(examPart)
                        },
                        onOpenNextExam = { next -> viewModel.requestOpenExam(next) },
                        onOpenSignIn = { viewModel.showSignInSheet(nextExam?.title) },
                        subjectLabel = subjectName,
                        studentName = uiState.displayStudentName,
                    )
                }

                AppScreen.AiTutor -> {
                    AiTutorScreen(
                        tutorState = tutorState,
                        onSendMessage = aiTutorViewModel::sendMessage,
                        onClearChat = aiTutorViewModel::clearChat,
                        contentPadding = rootPadding,
                    )
                }

                AppScreen.StudyCalls -> {
                    StudyCallsLobbyScreen(
                        callState = callState,
                        isSignedIn = uiState.isSignedIn,
                        contentPadding = rootPadding,
                        onOpenSignIn = { viewModel.showSignInSheet() },
                        onRefreshRooms = studyCallViewModel::observeLobbyRooms,
                        onCreateRoom = { title, subject, mode, maxParticipants, hasCam, hasMic ->
                            studyCallViewModel.createAndJoinRoom(
                                title = title,
                                subject = subject,
                                mode = mode,
                                maxParticipants = maxParticipants,
                                hasCameraPermission = hasCam,
                                hasMicPermission = hasMic,
                                onEnteredCall = { viewModel.navigateTo(AppScreen.ActiveCall) },
                            )
                        },
                        onJoinByCode = { code, hasCam, hasMic ->
                            studyCallViewModel.joinRoomByCode(
                                code = code,
                                hasCameraPermission = hasCam,
                                hasMicPermission = hasMic,
                                onEnteredCall = { viewModel.navigateTo(AppScreen.ActiveCall) },
                            )
                        },
                        onJoinRoom = { room, hasCam, hasMic ->
                            studyCallViewModel.joinExistingRoom(
                                room = room,
                                hasCameraPermission = hasCam,
                                hasMicPermission = hasMic,
                                onEnteredCall = { viewModel.navigateTo(AppScreen.ActiveCall) },
                            )
                        },
                        onClearError = studyCallViewModel::clearError,
                    )
                }

                AppScreen.ActiveCall -> {
                    ActiveStudyCallScreen(
                        callState = callState,
                        localUid = uiState.userId,
                        localTrack = localVideoTrack,
                        remoteTracks = remoteVideoTracks,
                        eglBase = studyCallViewModel.eglBase,
                        onToggleMute = studyCallViewModel::toggleMute,
                        onToggleCamera = studyCallViewModel::toggleCamera,
                        onSwitchCamera = studyCallViewModel::switchCamera,
                        onToggleSpeaker = studyCallViewModel::toggleSpeaker,
                        onLeaveCall = {
                            studyCallViewModel.leaveCurrentCall()
                            viewModel.navigateBack()
                        },
                    )
                }

                AppScreen.Bookmarks -> {
                    BookmarksScreen(
                        uiState = uiState,
                        savedPdfs = tutorState.savedPdfs,
                        onJumpToBookmark = viewModel::jumpToBookmarkedQuestion,
                        onRemoveBookmark = { bm ->
                            viewModel.toggleBookmark(
                                examId = bm.examId,
                                examTitle = bm.examTitle,
                                questionNumber = bm.questionNumber.toInt(),
                                questionPreview = bm.questionPreview,
                            )
                        },
                        onOpenPdf = openSavedPdf,
                        onExportPdf = exportSavedPdf,
                        onSharePdf = shareSavedPdf,
                        onDeletePdf = { pdf -> aiTutorViewModel.deleteSavedPdf(pdf.id) },
                        onRegisterSubmit = viewModel::registerStudentProfile,
                        onOpenCloudBackup = { viewModel.showEditProfileSheet() },
                        onAuthSuccess = {
                            val user = Firebase.auth.currentUser
                            viewModel.syncAuthState(
                                uid = user?.uid,
                                displayName = user?.displayName,
                                email = user?.email,
                                photoUrl = user?.photoUrl?.toString(),
                                emailVerified = user?.isEmailVerified == true,
                            )
                        },
                        onAuthError = viewModel::setAuthError,
                        contentPadding = rootPadding,
                        studentName = uiState.displayStudentName,
                    )
                }

                AppScreen.Admin -> {
                    AdminScreen(
                        adminState = uiState.adminState,
                        totalQuestionsCount = uiState.allExamParts.sumOf { it.questions.size }.let { if (it > 0) it else 2674 },
                        adminEmail = uiState.userEmail,
                        isReleasing = uiState.isReleasingAnalytics,
                        updatingAgentUserId = uiState.updatingAgentUserId,
                        onReleaseAnalysis = viewModel::releaseAnalysis,
                        onUnreleaseAnalysis = viewModel::unreleaseAnalysis,
                        onSetStudentAgentRole = viewModel::setStudentAgentRole,
                        onBack = { viewModel.navigateBack() },
                        onRefresh = { viewModel.refreshAdminDashboard() },
                    )
                }

                AppScreen.MyAnalysis -> {
                    MyAnalysisScreen(
                        releaseMeta = uiState.releasedAnalyticsMeta,
                        reportState = uiState.studentReportState,
                        isSignedIn = uiState.isSignedIn,
                        onBack = { viewModel.navigateBack() },
                        onRefresh = { viewModel.refreshMyAnalysis() },
                        onPracticeExam = { examId ->
                            viewModel.getExamPart(examId)?.let { viewModel.requestOpenExam(it) }
                        },
                        onOpenSignIn = { viewModel.showSignInSheet() },
                    )
                }

                AppScreen.Agent -> {
                    AgentScreen(
                        uiState = uiState,
                        onSwitchToUserMode = { viewModel.switchToUserMode() },
                        onOpenStudyCalls = { viewModel.switchTopTab(AppScreen.StudyCalls) },
                        onOpenAiTutor = { viewModel.switchTopTab(AppScreen.AiTutor) },
                        onShowMessage = { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        },
                    )
                }
            }
        }
    }

    if (showConstantsSheet) {
        ConstantsReferenceSheet(onDismiss = { showConstantsSheet = false })
    }

    if (uiState.showUnlockSheet) {
        UnlockExamsSheet(
            targetExamTitle = uiState.unlockSheetExamTitle,
            initialProfile = uiState.localProfile,
            errorMessage = uiState.authErrorMessage,
            onRegisterSubmit = viewModel::registerStudentProfile,
            onAuthSuccess = {
                val user = Firebase.auth.currentUser
                viewModel.syncAuthState(
                    uid = user?.uid,
                    displayName = user?.displayName,
                    email = user?.email,
                    photoUrl = user?.photoUrl?.toString(),
                    emailVerified = user?.isEmailVerified == true,
                )
            },
            onAuthError = viewModel::setAuthError,
            onDismiss = viewModel::dismissUnlockSheet,
        )
    }

    if (uiState.showEditProfileSheet) {
        EditProfileSheet(
            profile = uiState.localProfile,
            isSignedIn = uiState.isSignedIn,
            themeMode = uiState.themeMode,
            errorMessage = uiState.authErrorMessage,
            onSelectThemeMode = viewModel::setThemeMode,
            onSaveProfile = viewModel::registerStudentProfile,
            onAuthSuccess = {
                val user = Firebase.auth.currentUser
                viewModel.syncAuthState(
                    uid = user?.uid,
                    displayName = user?.displayName,
                    email = user?.email,
                    photoUrl = user?.photoUrl?.toString(),
                    emailVerified = user?.isEmailVerified == true,
                )
            },
            onAuthError = viewModel::setAuthError,
            onClearProfile = { viewModel.clearLocalProfileAndSignOutState() },
            updateState = updateState,
            onCheckForUpdates = {
                if (updateState.isTransferOrInstallActive) {
                    viewModel.dismissEditProfileSheet()
                    updateViewModel.showUpdateDialog()
                } else {
                    pendingManualUpdateFeedback = true
                    updateViewModel.checkForUpdatesManually()
                }
            },
            onOpenUpdateDialog = {
                viewModel.dismissEditProfileSheet()
                updateViewModel.showUpdateDialog()
            },
            onDismiss = viewModel::dismissEditProfileSheet,
        )
    }

    uiState.modePickerExam?.let { part ->
        StartExamModeSheet(
            examPart = part,
            onStart = { practiceMode -> viewModel.startExam(part, practiceMode) },
            onDismiss = viewModel::dismissModePicker,
        )
    }

    if (updateState.shouldShowDialog) {
        AppUpdateDialog(
            state = updateState,
            onUpdateNow = { updateViewModel.startUpdateDownload(launchInstallIntent) },
            onInstallNow = {
                updateViewModel.prepareInstallIntent()?.let(launchInstallIntent)
            },
            onOpenInstallPermission = {
                val intent = updateViewModel.requestInstallPermission()
                if (intent != null) {
                    runCatching { context.startActivity(intent) }.onFailure {
                        scope.launch {
                            snackbarHostState.showSnackbar("Open Settings → Apps → BR@VO → Install unknown apps.")
                        }
                    }
                }
            },
            onCancelDownload = { updateViewModel.cancelDownload() },
            onLater = { updateViewModel.dismissUpdateDialog() },
        )
    }
}
