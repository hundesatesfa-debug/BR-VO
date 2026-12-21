package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.auth.signOutUser
import com.example.data.ThemeMode
import com.example.ui.AiTutorViewModel
import com.example.ui.AppScreen
import com.example.ui.ExamViewModel
import com.example.ui.components.ConstantsReferenceSheet
import com.example.ui.components.EditProfileSheet
import com.example.ui.components.StartExamModeSheet
import com.example.ui.components.UnlockExamsSheet
import com.example.ui.screens.AiTutorScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.DigitalExamScreen
import com.example.ui.screens.ExamPartsScreen
import com.example.ui.screens.ExamResultsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SubjectListScreen
import com.example.ui.theme.ApexExamTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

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
                ApexExamApp(
                    viewModel = viewModel,
                    isDarkTheme = isDarkTheme,
                )
            }
        }
    }
}

@Composable
private fun ApexExamApp(
    viewModel: ExamViewModel,
    isDarkTheme: Boolean,
    aiTutorViewModel: AiTutorViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tutorState by aiTutorViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    var showConstantsSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val auth = Firebase.auth
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            viewModel.syncAuthState(
                uid = user?.uid,
                displayName = user?.displayName,
                email = user?.email,
                photoUrl = user?.photoUrl?.toString(),
            )
        }
        auth.addAuthStateListener(listener)
        val initial = auth.currentUser
        viewModel.syncAuthState(
            uid = initial?.uid,
            displayName = initial?.displayName,
            email = initial?.email,
            photoUrl = initial?.photoUrl?.toString(),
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

    val showBottomBar = uiState.currentScreen == AppScreen.Home ||
        uiState.currentScreen == AppScreen.AiTutor ||
        uiState.currentScreen == AppScreen.Bookmarks

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = uiState.currentScreen == AppScreen.Home,
                        onClick = { viewModel.switchTopTab(AppScreen.Home) },
                        icon = {
                            Icon(
                                imageVector = if (uiState.currentScreen == AppScreen.Home) Icons.Rounded.School else Icons.Outlined.School,
                                contentDescription = "Explore streams",
                            )
                        },
                        label = { Text("Explore") },
                        modifier = Modifier.testTag("nav_explore"),
                    )
                    NavigationBarItem(
                        selected = uiState.currentScreen == AppScreen.AiTutor,
                        onClick = { viewModel.switchTopTab(AppScreen.AiTutor) },
                        icon = {
                            Icon(
                                imageVector = if (uiState.currentScreen == AppScreen.AiTutor) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                                contentDescription = "AI Tutor",
                            )
                        },
                        label = { Text("AI Tutor") },
                        modifier = Modifier.testTag("nav_ai_tutor"),
                    )
                    NavigationBarItem(
                        selected = uiState.currentScreen == AppScreen.Bookmarks,
                        onClick = { viewModel.switchTopTab(AppScreen.Bookmarks) },
                        icon = {
                            Icon(
                                imageVector = if (uiState.currentScreen == AppScreen.Bookmarks) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Saved and history",
                            )
                        },
                        label = { Text("Saved") },
                        modifier = Modifier.testTag("nav_saved"),
                    )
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
                        onOpenGeographyExams = { viewModel.openSubject("geography") },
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
                        geographyPartCount = uiState.geographyExamParts.size,
                        geographyQuestionCount = uiState.geographyExamParts.sumOf { it.questions.size },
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
                            "biology" -> "Biology Exams"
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
                    ExamResultsScreen(
                        result = screen.result,
                        examPart = examPart,
                        nextExam = nextExam,
                        isSignedIn = uiState.isSignedIn,
                        isUnlocked = uiState.isUnlocked,
                        syncSaving = uiState.syncSaving,
                        lastSyncSucceeded = uiState.lastSyncSucceeded,
                        explanations = tutorState.explanations,
                        onRequestExplanation = { q, userPick, forceRetry ->
                            aiTutorViewModel.requestExplanation(
                                examId = screen.result.examId,
                                question = q,
                                userPick = userPick,
                                forceRetry = forceRetry,
                                subjectName = when (examPart?.subjectId) {
                                    "geography" -> "Geography"
                                    "biology" -> "Biology"
                                    else -> "Physics"
                                },
                            )
                        },
                        onAskTutor = { q, userPick ->
                            val prompt = aiTutorViewModel.buildFollowUpPrompt(q, userPick)
                            viewModel.switchTopTab(AppScreen.AiTutor)
                            aiTutorViewModel.sendMessage(prompt)
                        },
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

                AppScreen.Bookmarks -> {
                    BookmarksScreen(
                        uiState = uiState,
                        onJumpToBookmark = viewModel::jumpToBookmarkedQuestion,
                        onRemoveBookmark = { bm ->
                            viewModel.toggleBookmark(
                                examId = bm.examId,
                                examTitle = bm.examTitle,
                                questionNumber = bm.questionNumber.toInt(),
                                questionPreview = bm.questionPreview,
                            )
                        },
                        onRegisterSubmit = viewModel::registerStudentProfile,
                        onOpenCloudBackup = { viewModel.showEditProfileSheet() },
                        onAuthSuccess = {
                            val user = Firebase.auth.currentUser
                            viewModel.syncAuthState(user?.uid, user?.displayName, user?.email, user?.photoUrl?.toString())
                        },
                        onAuthError = viewModel::setAuthError,
                        contentPadding = rootPadding,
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
                viewModel.syncAuthState(user?.uid, user?.displayName, user?.email, user?.photoUrl?.toString())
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
                viewModel.syncAuthState(user?.uid, user?.displayName, user?.email, user?.photoUrl?.toString())
            },
            onAuthError = viewModel::setAuthError,
            onClearProfile = { viewModel.clearLocalProfileAndSignOutState() },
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
}
