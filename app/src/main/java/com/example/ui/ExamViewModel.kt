package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminDashboardSnapshot
import com.example.data.AnalyticsReleaseRecord
import com.example.data.AppMode
import com.example.data.BookmarkRecord
import com.example.data.ExamAssetLoader
import com.example.data.ExamAttemptRecord
import com.example.data.ExamPart
import com.example.data.ExamProgressRecord
import com.example.data.LocalAttemptResult
import com.example.data.ProgressRepository
import com.example.data.StreamType
import com.example.data.StudentProfile
import com.example.data.StudentProfileRecord
import com.example.data.StudentProfileStore
import com.example.data.StudentReportRecord
import com.example.data.ThemeMode
import com.example.data.USER_ROLE_AGENT
import com.example.data.USER_ROLE_STUDENT
import com.example.data.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val ADMIN_EMAIL = "hundesatesfa@gmail.com"

sealed interface AppScreen {
    data object Home : AppScreen
    data class Subjects(val stream: StreamType) : AppScreen
    data object ExamParts : AppScreen
    data class DigitalExam(val examId: String, val practiceMode: Boolean) : AppScreen
    data class Results(val result: LocalAttemptResult) : AppScreen
    data object AiTutor : AppScreen
    data object StudyCalls : AppScreen
    data object ActiveCall : AppScreen
    data object Bookmarks : AppScreen
    data object Admin : AppScreen
    data object MyAnalysis : AppScreen
    data object Agent : AppScreen
}

data class ActiveExamState(
    val exam: ExamPart,
    val practiceMode: Boolean,
    val currentQuestionIndex: Int = 0,
    val selectedAnswers: Map<Int, String> = emptyMap(),
    val elapsedSeconds: Int = 0,
    val isSubmitting: Boolean = false,
) {
    val totalSeconds: Int get() = (exam.durationMinutes * 60).coerceAtLeast(60)
    val remainingSeconds: Int get() = (totalSeconds - elapsedSeconds).coerceAtLeast(0)
}

data class MainUiState(
    val currentScreen: AppScreen = AppScreen.Home,
    val backStack: List<AppScreen> = emptyList(),
    val examParts: List<ExamPart> = emptyList(),
    val isLoadingExams: Boolean = true,
    val examLoadError: String? = null,
    val geographyExamParts: List<ExamPart> = emptyList(),
    val isLoadingGeography: Boolean = true,
    val geographyLoadError: String? = null,
    val economicsExamParts: List<ExamPart> = emptyList(),
    val isLoadingEconomics: Boolean = true,
    val economicsLoadError: String? = null,
    val historyExamParts: List<ExamPart> = emptyList(),
    val isLoadingHistory: Boolean = true,
    val historyLoadError: String? = null,
    val biologyExamParts: List<ExamPart> = emptyList(),
    val isLoadingBiology: Boolean = true,
    val biologyLoadError: String? = null,
    val chemistryExamParts: List<ExamPart> = emptyList(),
    val isLoadingChemistry: Boolean = true,
    val chemistryLoadError: String? = null,
    val selectedSubjectId: String = "physics",
    val activeExam: ActiveExamState? = null,
    val localProfile: StudentProfile? = null,
    val userId: String? = null,
    val userDisplayName: String? = null,
    val userEmail: String? = null,
    val userPhotoUrl: String? = null,
    val userEmailVerified: Boolean = false,
    val attemptsState: UiState<List<ExamAttemptRecord>> = UiState.Success(emptyList()),
    val progressMap: Map<String, ExamProgressRecord> = emptyMap(),
    val bookmarksState: UiState<List<BookmarkRecord>> = UiState.Success(emptyList()),
    val unlockSheetExamTitle: String? = null,
    val showUnlockSheet: Boolean = false,
    val showEditProfileSheet: Boolean = false,
    val authErrorMessage: String? = null,
    val statusMessage: String? = null,
    val syncSaving: Boolean = false,
    val lastSyncSucceeded: Boolean? = null,
    val pendingOpenExamIdAfterAuth: String? = null,
    val modePickerExam: ExamPart? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val adminState: UiState<AdminDashboardSnapshot> = UiState.Loading,
    val isReleasingAnalytics: Boolean = false,
    val releasedAnalyticsMeta: AnalyticsReleaseRecord? = null,
    val studentReportState: UiState<StudentReportRecord?> = UiState.Success(null),
    val userRole: String = USER_ROLE_STUDENT,
    val agentCode: String = "",
    val agentPromotedAtMillis: Long? = null,
    val activeMode: AppMode = AppMode.STUDENT,
    val updatingAgentUserId: String? = null,
) {
    val isSignedIn: Boolean get() = !userId.isNullOrBlank()
    val isAdmin: Boolean
        get() = isSignedIn && userEmailVerified && userEmail.equals(ADMIN_EMAIL, ignoreCase = true)
    val isAgent: Boolean
        get() = isSignedIn && userRole.equals(USER_ROLE_AGENT, ignoreCase = true)
    val isRegistered: Boolean get() = localProfile != null
    /** Exams beyond Part 1 unlock once the student registers their info OR signs in with Google. */
    val isUnlocked: Boolean get() = isRegistered || isSignedIn
    val allExamParts: List<ExamPart>
        get() = examParts + biologyExamParts + chemistryExamParts + geographyExamParts + economicsExamParts + historyExamParts
    val currentSubjectExamParts: List<ExamPart>
        get() = when (selectedSubjectId) {
            "geography" -> geographyExamParts
            "economics" -> economicsExamParts
            "history" -> historyExamParts
            "biology" -> biologyExamParts
            "chemistry" -> chemistryExamParts
            else -> examParts
        }
    val currentSubjectLoading: Boolean
        get() = when (selectedSubjectId) {
            "geography" -> isLoadingGeography
            "economics" -> isLoadingEconomics
            "history" -> isLoadingHistory
            "biology" -> isLoadingBiology
            "chemistry" -> isLoadingChemistry
            else -> isLoadingExams
        }
    val currentSubjectError: String?
        get() = when (selectedSubjectId) {
            "geography" -> geographyLoadError
            "economics" -> economicsLoadError
            "history" -> historyLoadError
            "biology" -> biologyLoadError
            "chemistry" -> chemistryLoadError
            else -> examLoadError
        }
    val displayStudentName: String?
        get() = localProfile?.fullName?.takeIf { it.isNotBlank() } ?: userDisplayName
    val bookmarkedKeys: Set<String>
        get() = when (val st = bookmarksState) {
            is UiState.Success -> st.data.map { "${it.examId}_q${it.questionNumber}" }.toSet()
            else -> emptySet()
        }
}

class ExamViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProgressRepository(application)
    private val localStore = StudentProfileStore(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var attemptsJob: Job? = null
    private var progressJob: Job? = null
    private var bookmarksJob: Job? = null
    private var profileJob: Job? = null
    private var releaseJob: Job? = null
    private var pendingSyncJob: Job? = null
    private var timerJob: Job? = null

    init {
        loadLocalState()
        loadExamCatalog()
    }

    private fun loadLocalState() {
        val profile = localStore.loadProfile()
        _uiState.update {
            it.copy(
                localProfile = profile,
                themeMode = localStore.loadThemeMode(),
                attemptsState = UiState.Success(localStore.loadAttempts()),
                progressMap = localStore.loadProgress(),
                bookmarksState = UiState.Success(localStore.loadBookmarks()),
            )
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        localStore.saveThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
    }

    private fun loadExamCatalog() {
        viewModelScope.launch {
            try {
                val parts = withContext(Dispatchers.IO) {
                    ExamAssetLoader.loadPhysicsExams(getApplication())
                }
                _uiState.update {
                    it.copy(examParts = parts, isLoadingExams = false, examLoadError = null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingExams = false,
                        examLoadError = e.localizedMessage ?: "Failed to load Physics exams.",
                    )
                }
            }
        }
        viewModelScope.launch {
            try {
                val geoParts = withContext(Dispatchers.IO) {
                    ExamAssetLoader.loadGeographyExams(getApplication())
                }
                _uiState.update {
                    it.copy(
                        geographyExamParts = geoParts,
                        isLoadingGeography = false,
                        geographyLoadError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingGeography = false,
                        geographyLoadError = e.localizedMessage ?: "Failed to load Geography exams.",
                    )
                }
            }
        }
        viewModelScope.launch {
            try {
                val econParts = withContext(Dispatchers.IO) {
                    ExamAssetLoader.loadEconomicsExams(getApplication())
                }
                _uiState.update {
                    it.copy(
                        economicsExamParts = econParts,
                        isLoadingEconomics = false,
                        economicsLoadError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingEconomics = false,
                        economicsLoadError = e.localizedMessage ?: "Failed to load Economics exams.",
                    )
                }
            }
        }
        viewModelScope.launch {
            try {
                val histParts = withContext(Dispatchers.IO) {
                    ExamAssetLoader.loadHistoryExams(getApplication())
                }
                _uiState.update {
                    it.copy(
                        historyExamParts = histParts,
                        isLoadingHistory = false,
                        historyLoadError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingHistory = false,
                        historyLoadError = e.localizedMessage ?: "Failed to load History exams.",
                    )
                }
            }
        }
        viewModelScope.launch {
            try {
                val bioParts = withContext(Dispatchers.IO) {
                    ExamAssetLoader.loadBiologyExams(getApplication())
                }
                _uiState.update {
                    it.copy(
                        biologyExamParts = bioParts,
                        isLoadingBiology = false,
                        biologyLoadError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingBiology = false,
                        biologyLoadError = e.localizedMessage ?: "Failed to load Biology exams.",
                    )
                }
            }
        }
        viewModelScope.launch {
            try {
                val chemParts = withContext(Dispatchers.IO) {
                    ExamAssetLoader.loadChemistryExams(getApplication())
                }
                _uiState.update {
                    it.copy(
                        chemistryExamParts = chemParts,
                        isLoadingChemistry = false,
                        chemistryLoadError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingChemistry = false,
                        chemistryLoadError = e.localizedMessage ?: "Failed to load Chemistry exams.",
                    )
                }
            }
        }
    }

    fun openSubject(subjectId: String, clearResultsFromStack: Boolean = false) {
        _uiState.update { st ->
            val target = AppScreen.ExamParts
            val baseStack = if (clearResultsFromStack) {
                st.backStack.filterNot { it is AppScreen.Results || it is AppScreen.DigitalExam || it == target }
            } else if (st.currentScreen == target) {
                st.backStack
            } else {
                st.backStack + st.currentScreen
            }
            st.copy(
                selectedSubjectId = subjectId,
                backStack = baseStack,
                currentScreen = target,
            )
        }
    }

    fun registerStudentProfile(profile: StudentProfile) {
        localStore.saveProfile(profile)
        val pendingId = _uiState.value.pendingOpenExamIdAfterAuth
        val pendingExam = pendingId?.let { id -> _uiState.value.allExamParts.firstOrNull { it.id == id } }
        val wasEdit = _uiState.value.showEditProfileSheet

        _uiState.update {
            it.copy(
                localProfile = profile,
                showUnlockSheet = false,
                showEditProfileSheet = false,
                pendingOpenExamIdAfterAuth = null,
                modePickerExam = pendingExam ?: it.modePickerExam,
                statusMessage = if (wasEdit) {
                    "Profile updated."
                } else {
                    "Welcome, ${profile.fullName.substringBefore(" ")}! All Physics, Biology & Geography exams are unlocked."
                },
            )
        }

        // If already signed in with Google, sync profile to Firestore too
        if (_uiState.value.isSignedIn) {
            viewModelScope.launch {
                repository.saveUserProfile(profile)
            }
        }
    }

    fun clearLocalProfileAndSignOutState() {
        localStore.clearProfile()
        _uiState.update {
            it.copy(
                localProfile = null,
                showEditProfileSheet = false,
                statusMessage = "Signed out of student profile.",
            )
        }
    }

    fun syncAuthState(
        uid: String?,
        displayName: String?,
        email: String?,
        photoUrl: String?,
        emailVerified: Boolean = false,
    ) {
        val current = _uiState.value.userId
        if (uid.isNullOrBlank()) {
            detachUser()
            return
        }
        if (current == uid && attemptsJob?.isActive == true) {
            _uiState.update {
                it.copy(
                    userDisplayName = displayName,
                    userEmail = email,
                    userPhotoUrl = photoUrl,
                    userEmailVerified = emailVerified,
                )
            }
            return
        }
        detachUser()
        _uiState.update {
            it.copy(
                userId = uid,
                userDisplayName = displayName,
                userEmail = email,
                userPhotoUrl = photoUrl,
                userEmailVerified = emailVerified,
                attemptsState = UiState.Loading,
                bookmarksState = UiState.Loading,
                showUnlockSheet = false,
                showEditProfileSheet = false,
                authErrorMessage = null,
            )
        }
        attachUserListeners(uid)

        val pendingId = _uiState.value.pendingOpenExamIdAfterAuth
        if (pendingId != null) {
            val part = _uiState.value.allExamParts.firstOrNull { it.id == pendingId }
            _uiState.update {
                it.copy(
                    pendingOpenExamIdAfterAuth = null,
                    modePickerExam = part,
                    statusMessage = "Signed in with Google! Cloud sync active.",
                )
            }
        }
    }

    private fun attachUserListeners(uid: String) {
        profileJob = viewModelScope.launch {
            var syncedOnce = false
            repository.observeUserProfile(uid)
                .catch { error ->
                    val fs = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fs == null && error is CancellationException) throw error
                }
                .collect { remote ->
                    if (remote != null) {
                        val stream = if (remote.stream == StreamType.SOCIAL.id) StreamType.SOCIAL else StreamType.NATURAL
                        val local = StudentProfile(
                            fullName = remote.fullName,
                            phoneNumber = remote.phoneNumber,
                            stream = stream,
                            grade = remote.grade.toInt().coerceIn(9, 12),
                        )
                        localStore.saveProfile(local)
                        val wasAgent = _uiState.value.isAgent
                        val nowAgent = remote.isAgent
                        val resolvedRole = if (nowAgent) USER_ROLE_AGENT else USER_ROLE_STUDENT
                        val promotedAtMs = remote.agentPromotedAt?.toDate()?.time

                        if (nowAgent) {
                            val firstTimeForUid = !localStore.hasAutoOpenedAgentForUid(uid)
                            val justPromotedLive = syncedOnce && !wasAgent
                            val shouldAutoOpen = justPromotedLive || firstTimeForUid
                            if (shouldAutoOpen) {
                                localStore.markAutoOpenedAgentForUid(uid)
                                localStore.savePreferredMode(AppMode.AGENT)
                            }
                            val targetMode = if (shouldAutoOpen) AppMode.AGENT else localStore.loadPreferredMode()
                            _uiState.update { st ->
                                val isBusy = st.currentScreen is AppScreen.DigitalExam || st.currentScreen == AppScreen.ActiveCall
                                val autoNavigate = shouldAutoOpen && !isBusy
                                st.copy(
                                    localProfile = local,
                                    userRole = resolvedRole,
                                    agentCode = remote.agentCode,
                                    agentPromotedAtMillis = promotedAtMs,
                                    activeMode = targetMode,
                                    currentScreen = if (autoNavigate) AppScreen.Agent else st.currentScreen,
                                    backStack = if (autoNavigate) emptyList() else st.backStack,
                                    statusMessage = if (justPromotedLive) {
                                        "You have been promoted to BR@VO Agent! Agent Mode is unlocked."
                                    } else if (firstTimeForUid) {
                                        "Welcome to Agent Mode! Use the top button anytime to switch back."
                                    } else {
                                        st.statusMessage
                                    },
                                )
                            }
                        } else {
                            if (wasAgent || _uiState.value.activeMode == AppMode.AGENT) {
                                localStore.clearAutoOpenedAgentForUid(uid)
                                localStore.savePreferredMode(AppMode.STUDENT)
                            }
                            _uiState.update { st ->
                                val revokeScreen = st.currentScreen == AppScreen.Agent
                                st.copy(
                                    localProfile = local,
                                    userRole = USER_ROLE_STUDENT,
                                    agentCode = "",
                                    agentPromotedAtMillis = null,
                                    activeMode = AppMode.STUDENT,
                                    currentScreen = if (revokeScreen) AppScreen.Home else st.currentScreen,
                                    backStack = if (revokeScreen) emptyList() else st.backStack,
                                    statusMessage = if (wasAgent && syncedOnce) {
                                        "Agent access was removed by the admin."
                                    } else {
                                        st.statusMessage
                                    },
                                )
                            }
                        }
                        syncedOnce = true
                    } else if (!syncedOnce) {
                        syncedOnce = true
                        val existingLocal = _uiState.value.localProfile
                        if (existingLocal != null) {
                            repository.saveUserProfile(existingLocal)
                        }
                    }
                }
        }

        attemptsJob = viewModelScope.launch {
            repository.observeAttempts(uid)
                .catch { error ->
                    val fs = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fs == null && error is CancellationException) throw error
                    if (Firebase.auth.currentUser?.uid == uid) {
                        _uiState.update {
                            it.copy(
                                attemptsState = UiState.Error(
                                    fs?.localizedMessage ?: error.localizedMessage ?: "Could not load attempt history.",
                                ),
                            )
                        }
                    }
                }
                .collect { list ->
                    _uiState.update { it.copy(attemptsState = UiState.Success(list)) }
                }
        }

        progressJob = viewModelScope.launch {
            repository.observeProgress(uid)
                .catch { error ->
                    val fs = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fs == null && error is CancellationException) throw error
                }
                .collect { list ->
                    _uiState.update { st -> st.copy(progressMap = list.associateBy { it.examId }) }
                }
        }

        bookmarksJob = viewModelScope.launch {
            repository.observeBookmarks(uid)
                .catch { error ->
                    val fs = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fs == null && error is CancellationException) throw error
                    if (Firebase.auth.currentUser?.uid == uid) {
                        _uiState.update {
                            it.copy(
                                bookmarksState = UiState.Error(
                                    fs?.localizedMessage ?: error.localizedMessage ?: "Could not load bookmarks.",
                                ),
                            )
                        }
                    }
                }
                .collect { list ->
                    _uiState.update { it.copy(bookmarksState = UiState.Success(list)) }
                }
        }

        pendingSyncJob?.cancel()
        pendingSyncJob = viewModelScope.launch(Dispatchers.IO) {
            val queued = localStore.loadPendingSync()
            if (queued.isEmpty()) return@launch
            for (item in queued) {
                if (Firebase.auth.currentUser?.uid != uid) break
                val syncRes = repository.saveAttemptAndProgress(item.result)
                if (syncRes.isSuccess) {
                    localStore.removePendingSync(item.id)
                } else {
                    break
                }
            }
        }

        releaseJob?.cancel()
        releaseJob = viewModelScope.launch {
            repository.observeAnalyticsRelease(uid)
                .catch { error ->
                    val fs = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fs == null && error is CancellationException) throw error
                }
                .collect { meta ->
                    _uiState.update { it.copy(releasedAnalyticsMeta = meta) }
                    if (meta != null && meta.isReleased && meta.releaseId.isNotBlank()) {
                        _uiState.update { it.copy(studentReportState = UiState.Loading) }
                        val repRes = repository.fetchStudentReport(uid, meta.releaseId)
                        if (Firebase.auth.currentUser?.uid == uid) {
                            repRes.onSuccess { report ->
                                _uiState.update { it.copy(studentReportState = UiState.Success(report)) }
                            }.onFailure { err ->
                                _uiState.update {
                                    it.copy(
                                        studentReportState = UiState.Error(
                                            err.localizedMessage ?: "Unable to load released analysis.",
                                        ),
                                    )
                                }
                            }
                        }
                    } else {
                        _uiState.update { it.copy(studentReportState = UiState.Success(null)) }
                    }
                }
        }
    }

    fun detachUser() {
        profileJob?.cancel()
        attemptsJob?.cancel()
        progressJob?.cancel()
        bookmarksJob?.cancel()
        releaseJob?.cancel()
        pendingSyncJob?.cancel()
        profileJob = null
        attemptsJob = null
        progressJob = null
        bookmarksJob = null
        releaseJob = null
        pendingSyncJob = null
        _uiState.update {
            it.copy(
                userId = null,
                userDisplayName = null,
                userEmail = null,
                userPhotoUrl = null,
                userEmailVerified = false,
                attemptsState = UiState.Success(localStore.loadAttempts()),
                progressMap = localStore.loadProgress(),
                bookmarksState = UiState.Success(localStore.loadBookmarks()),
                pendingOpenExamIdAfterAuth = null,
                lastSyncSucceeded = null,
                adminState = UiState.Loading,
                releasedAnalyticsMeta = null,
                studentReportState = UiState.Success(null),
                userRole = USER_ROLE_STUDENT,
                agentCode = "",
                agentPromotedAtMillis = null,
                activeMode = AppMode.STUDENT,
                updatingAgentUserId = null,
                currentScreen = if (it.currentScreen == AppScreen.Agent) AppScreen.Home else it.currentScreen,
            )
        }
        localStore.savePreferredMode(AppMode.STUDENT)
    }

    fun refreshAdminDashboard() {
        if (!_uiState.value.isAdmin) {
            _uiState.update {
                it.copy(
                    adminState = UiState.Error(
                        "Only the verified administrator account can access this dashboard.",
                    ),
                )
            }
            return
        }
        _uiState.update { it.copy(adminState = UiState.Loading) }
        viewModelScope.launch {
            val result = repository.fetchAdminDashboardData(examCatalog = _uiState.value.allExamParts)
            result.onSuccess { snapshot ->
                _uiState.update {
                    it.copy(
                        adminState = UiState.Success(snapshot),
                        releasedAnalyticsMeta = snapshot.currentRelease ?: it.releasedAnalyticsMeta,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        adminState = UiState.Error(
                            err.localizedMessage ?: "Unable to load admin analytics. Verify you are signed in with the admin Google account.",
                        ),
                    )
                }
            }
        }
    }

    fun releaseAnalysis(releaseTitle: String) {
        if (!_uiState.value.isAdmin) return
        val snapshot = (_uiState.value.adminState as? UiState.Success)?.data ?: return
        if (_uiState.value.isReleasingAnalytics) return
        _uiState.update { it.copy(isReleasingAnalytics = true) }
        viewModelScope.launch {
            val res = repository.releaseAnalyticsToStudents(
                releaseTitle = releaseTitle,
                cohort = snapshot.cohortAnalytics,
            )
            res.onSuccess { releaseRecord ->
                _uiState.update { st ->
                    val updatedSnapshot = (st.adminState as? UiState.Success)?.data?.copy(currentRelease = releaseRecord)
                    st.copy(
                        isReleasingAnalytics = false,
                        releasedAnalyticsMeta = releaseRecord,
                        adminState = updatedSnapshot?.let { UiState.Success(it) } ?: st.adminState,
                        statusMessage = "Analysis released to ${releaseRecord.totalRankedStudents} ranked students.",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isReleasingAnalytics = false,
                        statusMessage = err.localizedMessage ?: "Could not release analysis right now.",
                    )
                }
            }
        }
    }

    fun unreleaseAnalysis() {
        if (!_uiState.value.isAdmin) return
        val current = (_uiState.value.adminState as? UiState.Success)?.data?.currentRelease ?: return
        if (_uiState.value.isReleasingAnalytics) return
        _uiState.update { it.copy(isReleasingAnalytics = true) }
        viewModelScope.launch {
            val res = repository.unreleaseAnalytics(current)
            res.onSuccess { hiddenRecord ->
                _uiState.update { st ->
                    val updatedSnapshot = (st.adminState as? UiState.Success)?.data?.copy(currentRelease = hiddenRecord)
                    st.copy(
                        isReleasingAnalytics = false,
                        releasedAnalyticsMeta = hiddenRecord,
                        adminState = updatedSnapshot?.let { UiState.Success(it) } ?: st.adminState,
                        statusMessage = "Released analysis is now hidden from students.",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isReleasingAnalytics = false,
                        statusMessage = err.localizedMessage ?: "Could not hide analysis right now.",
                    )
                }
            }
        }
    }

    fun refreshMyAnalysis() {
        val uid = _uiState.value.userId ?: return
        val meta = _uiState.value.releasedAnalyticsMeta
        if (meta == null || !meta.isReleased || meta.releaseId.isBlank()) {
            _uiState.update { it.copy(studentReportState = UiState.Success(null)) }
            return
        }
        _uiState.update { it.copy(studentReportState = UiState.Loading) }
        viewModelScope.launch {
            val res = repository.fetchStudentReport(uid, meta.releaseId)
            res.onSuccess { report ->
                _uiState.update { it.copy(studentReportState = UiState.Success(report)) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        studentReportState = UiState.Error(
                            err.localizedMessage ?: "Could not load your released analysis.",
                        ),
                    )
                }
            }
        }
    }

    fun setStudentAgentRole(student: StudentProfileRecord, promote: Boolean) {
        if (!_uiState.value.isAdmin) return
        val targetId = student.userId.ifBlank { student.id }
        if (targetId.isBlank() || _uiState.value.updatingAgentUserId != null) return
        _uiState.update { it.copy(updatingAgentUserId = targetId) }
        viewModelScope.launch {
            val res = repository.setUserAgentRole(student, promote)
            res.onSuccess { updated ->
                _uiState.update { st ->
                    val currentSnapshot = (st.adminState as? UiState.Success)?.data
                    val nextSnapshot = currentSnapshot?.copy(
                        students = currentSnapshot.students.map { existing ->
                            val existingId = existing.userId.ifBlank { existing.id }
                            if (existingId == targetId) updated else existing
                        },
                    )
                    val firstName = updated.fullName.ifBlank { "Student" }.substringBefore(" ")
                    st.copy(
                        updatingAgentUserId = null,
                        adminState = nextSnapshot?.let { UiState.Success(it) } ?: st.adminState,
                        statusMessage = if (promote) {
                            "$firstName promoted to Agent (${updated.agentCode}). Their Agent page unlocks automatically."
                        } else {
                            "Removed Agent role from $firstName."
                        },
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        updatingAgentUserId = null,
                        statusMessage = err.localizedMessage ?: "Could not update agent role right now.",
                    )
                }
            }
        }
    }

    fun switchToAgentMode() {
        if (!_uiState.value.isAgent) return
        stopTimer()
        localStore.savePreferredMode(AppMode.AGENT)
        _uiState.update {
            it.copy(
                activeMode = AppMode.AGENT,
                currentScreen = AppScreen.Agent,
                backStack = emptyList(),
                activeExam = null,
            )
        }
    }

    fun switchToUserMode() {
        localStore.savePreferredMode(AppMode.STUDENT)
        _uiState.update {
            it.copy(
                activeMode = AppMode.STUDENT,
                currentScreen = AppScreen.Home,
                backStack = emptyList(),
            )
        }
    }

    fun navigateTo(screen: AppScreen) {
        _uiState.update { st ->
            if (st.currentScreen == screen) return@update st
            st.copy(
                backStack = st.backStack + st.currentScreen,
                currentScreen = screen,
            )
        }
    }

    fun switchTopTab(target: AppScreen) {
        stopTimer()
        if (target != AppScreen.Agent && _uiState.value.activeMode == AppMode.AGENT) {
            localStore.savePreferredMode(AppMode.STUDENT)
        }
        _uiState.update {
            it.copy(
                currentScreen = target,
                backStack = emptyList(),
                activeMode = if (target == AppScreen.Agent) AppMode.AGENT else AppMode.STUDENT,
                activeExam = if (target == AppScreen.Home || target == AppScreen.AiTutor || target == AppScreen.StudyCalls || target == AppScreen.Bookmarks) null else it.activeExam,
            )
        }
    }

    fun navigateBack(): Boolean {
        val current = _uiState.value.currentScreen
        if (current is AppScreen.DigitalExam) {
            stopTimer()
        }
        val stack = _uiState.value.backStack
        if (stack.isEmpty()) {
            if (current != AppScreen.Home) {
                _uiState.update { it.copy(currentScreen = AppScreen.Home, activeExam = null) }
                return true
            }
            return false
        }
        val prev = stack.last()
        _uiState.update {
            it.copy(
                currentScreen = prev,
                backStack = stack.dropLast(1),
                activeExam = if (current is AppScreen.DigitalExam) null else it.activeExam,
            )
        }
        return true
    }

    fun requestOpenExam(exam: ExamPart) {
        if (!exam.isFree && !_uiState.value.isUnlocked) {
            _uiState.update {
                it.copy(
                    showUnlockSheet = true,
                    unlockSheetExamTitle = exam.title,
                    pendingOpenExamIdAfterAuth = exam.id,
                    authErrorMessage = null,
                )
            }
            return
        }
        _uiState.update { it.copy(modePickerExam = exam) }
    }

    fun dismissModePicker() {
        _uiState.update { it.copy(modePickerExam = null) }
    }

    fun startExam(exam: ExamPart, practiceMode: Boolean, initialQuestionNumber: Int? = null) {
        val startIdx = if (initialQuestionNumber != null) {
            exam.questions.indexOfFirst { it.number == initialQuestionNumber }.coerceAtLeast(0)
        } else {
            0
        }
        stopTimer()
        _uiState.update { st ->
            st.copy(
                modePickerExam = null,
                activeExam = ActiveExamState(
                    exam = exam,
                    practiceMode = practiceMode,
                    currentQuestionIndex = startIdx,
                ),
                lastSyncSucceeded = null,
                backStack = st.backStack + st.currentScreen,
                currentScreen = AppScreen.DigitalExam(exam.id, practiceMode),
            )
        }
        startTimer()
    }

    fun jumpToBookmarkedQuestion(bookmark: BookmarkRecord) {
        val exam = _uiState.value.allExamParts.firstOrNull { it.id == bookmark.examId } ?: return
        if (!exam.isFree && !_uiState.value.isUnlocked) {
            requestOpenExam(exam)
            return
        }
        startExam(exam, practiceMode = true, initialQuestionNumber = bookmark.questionNumber.toInt())
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val active = _uiState.value.activeExam ?: break
                if (active.isSubmitting) break
                val nextElapsed = active.elapsedSeconds + 1
                _uiState.update { st ->
                    st.activeExam?.let { cur ->
                        st.copy(activeExam = cur.copy(elapsedSeconds = nextElapsed))
                    } ?: st
                }
                if (!active.practiceMode && nextElapsed >= active.totalSeconds) {
                    submitExam()
                    break
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    fun selectAnswer(questionNumber: Int, label: String) {
        _uiState.update { st ->
            val cur = st.activeExam ?: return@update st
            if (cur.practiceMode && cur.selectedAnswers.containsKey(questionNumber)) return@update st
            st.copy(
                activeExam = cur.copy(
                    selectedAnswers = cur.selectedAnswers + (questionNumber to label),
                ),
            )
        }
    }

    fun goToQuestion(index: Int) {
        _uiState.update { st ->
            val cur = st.activeExam ?: return@update st
            val clamped = index.coerceIn(0, (cur.exam.questions.size - 1).coerceAtLeast(0))
            st.copy(activeExam = cur.copy(currentQuestionIndex = clamped))
        }
    }

    fun submitExam() {
        val active = _uiState.value.activeExam ?: return
        if (active.isSubmitting) return
        stopTimer()
        _uiState.update { st -> st.copy(activeExam = active.copy(isSubmitting = true)) }

        var correct = 0
        var wrong = 0
        var skipped = 0
        var scored = 0

        active.exam.questions.forEach { q ->
            if (q.correctAnswer.isNotBlank()) {
                scored++
                val picked = active.selectedAnswers[q.number]
                when {
                    picked.isNullOrBlank() -> skipped++
                    picked.equals(q.correctAnswer, ignoreCase = true) -> correct++
                    else -> wrong++
                }
            }
        }

        val result = LocalAttemptResult(
            examId = active.exam.id,
            examTitle = active.exam.title,
            totalQuestions = active.exam.questions.size,
            scoredQuestions = scored.coerceAtLeast(1),
            correctCount = correct,
            wrongCount = wrong,
            skippedCount = skipped,
            durationSeconds = active.elapsedSeconds,
            selectedAnswers = active.selectedAnswers,
        )

        val isCloud = _uiState.value.isSignedIn
        val isLocalRegistered = _uiState.value.isRegistered

        // Always keep an offline copy for registered or Google-signed-in students
        if (isLocalRegistered || isCloud) {
            localStore.saveAttemptAndProgress(result)
        }

        _uiState.update { st ->
            val cleanedStack = st.backStack.filterNot { it is AppScreen.DigitalExam }
            st.copy(
                activeExam = null,
                backStack = cleanedStack,
                currentScreen = AppScreen.Results(result),
                attemptsState = if (!isCloud && isLocalRegistered) UiState.Success(localStore.loadAttempts()) else st.attemptsState,
                progressMap = if (!isCloud && isLocalRegistered) localStore.loadProgress() else st.progressMap,
                syncSaving = isCloud,
                lastSyncSucceeded = if (!isCloud && isLocalRegistered) false else null,
            )
        }

        if (isCloud) {
            viewModelScope.launch {
                val res = repository.saveAttemptAndProgress(result)
                if (res.isFailure) {
                    withContext(Dispatchers.IO) {
                        localStore.enqueuePendingSync(result)
                    }
                }
                _uiState.update {
                    it.copy(
                        syncSaving = false,
                        lastSyncSucceeded = res.isSuccess,
                        statusMessage = if (res.isFailure) {
                            "Score saved offline and queued for automatic cloud sync."
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    fun toggleBookmark(
        examId: String,
        examTitle: String,
        questionNumber: Int,
        questionPreview: String,
    ) {
        if (!_uiState.value.isUnlocked) {
            _uiState.update {
                it.copy(
                    showUnlockSheet = true,
                    unlockSheetExamTitle = "Bookmarks & Saved History",
                    authErrorMessage = null,
                )
            }
            return
        }
        val key = "${examId}_q$questionNumber"
        val currently = _uiState.value.bookmarkedKeys.contains(key)

        if (!_uiState.value.isSignedIn) {
            val updated = localStore.toggleBookmark(examId, examTitle, questionNumber, questionPreview)
            _uiState.update { it.copy(bookmarksState = UiState.Success(updated)) }
            return
        }

        viewModelScope.launch {
            val res = repository.toggleBookmark(
                examId = examId,
                examTitle = examTitle,
                questionNumber = questionNumber,
                questionPreview = questionPreview,
                currentlyBookmarked = currently,
            )
            if (res.isFailure) {
                _uiState.update {
                    it.copy(statusMessage = "Unable to update bookmark right now.")
                }
            }
        }
    }

    fun showSignInSheet(title: String? = null) {
        _uiState.update {
            it.copy(
                showUnlockSheet = true,
                unlockSheetExamTitle = title,
                authErrorMessage = null,
            )
        }
    }

    fun dismissUnlockSheet() {
        _uiState.update {
            it.copy(
                showUnlockSheet = false,
                unlockSheetExamTitle = null,
                authErrorMessage = null,
                pendingOpenExamIdAfterAuth = null,
            )
        }
    }

    fun showEditProfileSheet() {
        _uiState.update { it.copy(showEditProfileSheet = true, authErrorMessage = null) }
    }

    fun dismissEditProfileSheet() {
        _uiState.update { it.copy(showEditProfileSheet = false, authErrorMessage = null) }
    }

    fun setAuthError(message: String) {
        _uiState.update { it.copy(authErrorMessage = message) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun getExamPart(examId: String): ExamPart? = _uiState.value.allExamParts.firstOrNull { it.id == examId }

    fun getNextExamAfter(examId: String): ExamPart? {
        val exam = getExamPart(examId) ?: return null
        val parts = when (exam.subjectId) {
            "geography" -> _uiState.value.geographyExamParts
            "economics" -> _uiState.value.economicsExamParts
            "history" -> _uiState.value.historyExamParts
            "biology" -> _uiState.value.biologyExamParts
            "chemistry" -> _uiState.value.chemistryExamParts
            else -> _uiState.value.examParts
        }
        val idx = parts.indexOfFirst { it.id == examId }
        return if (idx in 0 until parts.lastIndex) parts[idx + 1] else null
    }

    override fun onCleared() {
        stopTimer()
        profileJob?.cancel()
        attemptsJob?.cancel()
        progressJob?.cancel()
        bookmarksJob?.cancel()
        releaseJob?.cancel()
        pendingSyncJob?.cancel()
        super.onCleared()
    }
}
