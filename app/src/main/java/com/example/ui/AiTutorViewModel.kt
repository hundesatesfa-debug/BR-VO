package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiTutorService
import com.example.data.ExamQuestion
import com.example.data.ExplanationCacheStore
import com.example.data.ProgressRepository
import com.example.data.SavedStudyPdf
import com.example.data.StudyPdfStore
import com.example.pdf.ReviewPdfItem
import com.example.pdf.StudyPdfGenerator
import com.google.firebase.Firebase
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private const val TAG = "AiTutorViewModel"
const val MAX_USER_MESSAGE_CHARS = 1500
const val MAX_CHAT_HISTORY_ENTRIES = 16

data class TutorChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
)

sealed interface ExplanationUiState {
    data object Idle : ExplanationUiState
    data object Loading : ExplanationUiState
    data class Streaming(val text: String) : ExplanationUiState
    data class Success(val text: String, val fromCache: Boolean = false) : ExplanationUiState
    data class Error(val message: String) : ExplanationUiState
}

data class AiTutorUiState(
    val messages: List<TutorChatMessage> = emptyList(),
    val isSending: Boolean = false,
    val errorMessage: String? = null,
    val explanations: Map<String, ExplanationUiState> = emptyMap(),
    val savedPdfs: List<SavedStudyPdf> = emptyList(),
    val latestGeneratedPdf: SavedStudyPdf? = null,
    val isGeneratingPdf: Boolean = false,
    val pdfStatusMessage: String? = null,
)

class AiTutorViewModel(application: Application) : AndroidViewModel(application) {

    private val aiService = AiTutorService()
    private val localCache = ExplanationCacheStore(application)
    private val repository = ProgressRepository(application)
    val pdfStore = StudyPdfStore(application)

    private val chatHistory = mutableListOf<Content>()
    private val explanationSemaphore = Semaphore(4)
    private val inFlightKeys = mutableSetOf<String>()

    private val _uiState = MutableStateFlow(AiTutorUiState())
    val uiState: StateFlow<AiTutorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = pdfStore.loadSavedPdfs()
            _uiState.update { it.copy(savedPdfs = saved) }
        }
    }

    fun sendMessage(rawText: String) {
        val userText = rawText.trim().take(MAX_USER_MESSAGE_CHARS)
        if (userText.isEmpty() || _uiState.value.isSending) return

        val userMsg = TutorChatMessage(
            id = "u_${System.nanoTime()}",
            isUser = true,
            text = userText,
        )
        val pendingId = "m_${System.nanoTime()}"
        val placeholder = TutorChatMessage(
            id = pendingId,
            isUser = false,
            text = "",
            isStreaming = true,
        )

        _uiState.update {
            it.copy(
                messages = it.messages + userMsg + placeholder,
                isSending = true,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            try {
                val reply = aiService.streamChatReply(
                    history = chatHistory.toList(),
                    userMessage = userText,
                    onChunk = { accumulated ->
                        _uiState.update { st ->
                            st.copy(
                                messages = st.messages.map { m ->
                                    if (m.id == pendingId) m.copy(text = accumulated, isStreaming = true) else m
                                },
                            )
                        }
                    },
                )
                if (reply.isNotBlank()) {
                    chatHistory.add(content("user") { text(userText) })
                    chatHistory.add(content("model") { text(reply) })
                    while (chatHistory.size > MAX_CHAT_HISTORY_ENTRIES) {
                        chatHistory.removeAt(0)
                    }
                    _uiState.update { st ->
                        st.copy(
                            isSending = false,
                            messages = st.messages.map { m ->
                                if (m.id == pendingId) m.copy(text = reply, isStreaming = false) else m
                            },
                        )
                    }
                } else {
                    val emptyMsg = "AI Tutor returned an empty response. Please try again."
                    _uiState.update { st ->
                        st.copy(
                            isSending = false,
                            errorMessage = emptyMsg,
                            messages = st.messages.map { m ->
                                if (m.id == pendingId) m.copy(text = emptyMsg, isStreaming = false, isError = true) else m
                            },
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out after fallback attempt", e)
                val msg = "Request timed out. Check your internet connection and try again."
                handleChatFailure(pendingId, msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Tutor chat failed", e)
                val msg = friendlyAiError(e)
                handleChatFailure(pendingId, msg)
            }
        }
    }

    private fun handleChatFailure(pendingId: String, message: String) {
        _uiState.update { st ->
            st.copy(
                isSending = false,
                errorMessage = message,
                messages = st.messages.map { m ->
                    if (m.id == pendingId) m.copy(text = message, isStreaming = false, isError = true) else m
                },
            )
        }
    }

    fun clearChat() {
        chatHistory.clear()
        _uiState.update { it.copy(messages = emptyList(), isSending = false, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearPdfStatus() {
        _uiState.update { it.copy(pdfStatusMessage = null) }
    }

    fun clearLatestGeneratedPdf() {
        _uiState.update { it.copy(latestGeneratedPdf = null) }
    }

    fun explanationKey(examId: String, questionNumber: Int): String = "${examId}_q$questionNumber"

    /**
     * Resolves an AI explanation using a 3-tier cache:
     * 1. In-memory state -> instant
     * 2. On-device persistent cache -> instant, works offline for all students
     * 3. Shared Firestore /explanations/{cacheKey} (when signed in) -> generated once across all students
     * 4. Live Gemini 3.5 Flash-Lite call (with Gemini 4 Hydrogen backup) -> saved to both caches
     */
    fun requestExplanation(
        examId: String,
        question: ExamQuestion,
        userPick: String?,
        forceRetry: Boolean = false,
        subjectName: String = "ESSLCE",
        subjectId: String = "physics",
    ) {
        val key = explanationKey(examId, question.number)
        val current = _uiState.value.explanations[key]
        if (!forceRetry && (current is ExplanationUiState.Loading || current is ExplanationUiState.Streaming || current is ExplanationUiState.Success)) {
            return
        }
        synchronized(inFlightKeys) {
            if (!inFlightKeys.add(key)) return
        }

        _uiState.update { st ->
            st.copy(explanations = st.explanations + (key to ExplanationUiState.Loading))
        }

        val optionsBlock = question.options.joinToString("\n") { "${it.label}. ${it.text}" }
        val studentStatus = when {
            userPick.isNullOrBlank() -> "The student skipped this question."
            userPick.equals(question.correctAnswer, ignoreCase = true) ->
                "The student answered correctly ($userPick) and wants a deeper explanation."
            else -> "The student picked option $userPick, which is WRONG."
        }
        val prompt = """
            Grade 12 $subjectName exam review. Skip all greetings and self-introductions—start directly with the explanation.
            
            Question ${question.number}: ${question.prompt}
            Options:
            $optionsBlock
            
            Official Correct Answer: ${question.correctAnswer}
            $studentStatus
        """.trimIndent()

        viewModelScope.launch {
            try {
                // Tier 2: Check on-device cache first on IO (instant & offline-ready)
                if (!forceRetry) {
                    val cachedLocal = withContext(Dispatchers.IO) { localCache.get(key) }
                    if (cachedLocal != null) {
                        _uiState.update { st ->
                            st.copy(explanations = st.explanations + (key to ExplanationUiState.Success(cachedLocal, fromCache = true)))
                        }
                        return@launch
                    }
                }

                explanationSemaphore.withPermit {
                    // Tier 3: Check shared Firestore cache for signed-in students
                    if (!forceRetry && Firebase.auth.currentUser != null) {
                        val sharedText = repository.getCachedExplanation(key)
                        if (!sharedText.isNullOrBlank()) {
                            withContext(Dispatchers.IO) { localCache.put(key, sharedText) }
                            _uiState.update { st ->
                                st.copy(
                                    explanations = st.explanations + (
                                        key to ExplanationUiState.Success(sharedText, fromCache = true)
                                        ),
                                )
                            }
                            return@withPermit
                        }
                    }

                    // Tier 4: Stream fresh explanation from fast primary Gemini model
                    val aiResult = aiService.streamQuestionExplanation(
                        prompt = prompt,
                        onChunk = { accumulated ->
                            _uiState.update { st ->
                                st.copy(explanations = st.explanations + (key to ExplanationUiState.Streaming(accumulated)))
                            }
                        },
                    )
                    if (aiResult.text.isNotBlank()) {
                        withContext(Dispatchers.IO) { localCache.put(key, aiResult.text) }
                        _uiState.update { st ->
                            st.copy(
                                explanations = st.explanations + (
                                    key to ExplanationUiState.Success(aiResult.text, fromCache = false)
                                    ),
                            )
                        }
                        // Persist to shared Firestore cache so every other student reuses it
                        if (Firebase.auth.currentUser != null) {
                            launch {
                                repository.saveCachedExplanation(
                                    cacheKey = key,
                                    examId = examId,
                                    questionNumber = question.number,
                                    subjectId = subjectId,
                                    correctAnswer = question.correctAnswer,
                                    explanation = aiResult.text,
                                    model = aiResult.modelName,
                                )
                            }
                        }
                    } else {
                        _uiState.update { st ->
                            st.copy(explanations = st.explanations + (key to ExplanationUiState.Error("No explanation returned.")))
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Explanation timed out for $key", e)
                _uiState.update { st ->
                    st.copy(
                        explanations = st.explanations + (
                            key to ExplanationUiState.Error("Explanation timed out. Tap retry.")
                            ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Explanation failed for $key", e)
                _uiState.update { st ->
                    st.copy(
                        explanations = st.explanations + (
                            key to ExplanationUiState.Error(friendlyAiError(e))
                            ),
                    )
                }
            } finally {
                synchronized(inFlightKeys) { inFlightKeys.remove(key) }
            }
        }
    }

    fun generateReviewPdf(
        examId: String,
        examTitle: String,
        subjectName: String,
        scoreCorrect: Int,
        totalScored: Int,
        wrongCount: Int,
        skippedCount: Int,
        missedQuestions: List<Pair<ExamQuestion, String?>>,
    ) {
        if (_uiState.value.isGeneratingPdf || missedQuestions.isEmpty()) return
        _uiState.update { it.copy(isGeneratingPdf = true, pdfStatusMessage = null) }

        val inMemorySnapshot = _uiState.value.explanations
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val items = missedQuestions.map { (q, pick) ->
                    val key = explanationKey(examId, q.number)
                    val expText = when (val st = inMemorySnapshot[key]) {
                        is ExplanationUiState.Success -> st.text
                        is ExplanationUiState.Streaming -> st.text
                        else -> localCache.get(key).orEmpty()
                    }
                    ReviewPdfItem(
                        question = q,
                        userPick = pick,
                        isSkipped = pick.isNullOrBlank(),
                        explanation = expText,
                    )
                }
                StudyPdfGenerator.generateReviewPdf(
                    context = getApplication(),
                    store = pdfStore,
                    examId = examId,
                    examTitle = examTitle,
                    subjectName = subjectName,
                    scoreCorrect = scoreCorrect,
                    totalScored = totalScored,
                    wrongCount = wrongCount,
                    skippedCount = skippedCount,
                    items = items,
                )
            }
            res.onSuccess { record ->
                val updated = withContext(Dispatchers.IO) { pdfStore.loadSavedPdfs() }
                _uiState.update {
                    it.copy(
                        isGeneratingPdf = false,
                        savedPdfs = updated,
                        latestGeneratedPdf = record,
                        pdfStatusMessage = "Review PDF saved in your library.",
                    )
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to generate review PDF", err)
                _uiState.update {
                    it.copy(
                        isGeneratingPdf = false,
                        pdfStatusMessage = "Could not create PDF: ${err.localizedMessage ?: "unknown error"}",
                    )
                }
            }
        }
    }

    fun deleteSavedPdf(id: String) {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) { pdfStore.deletePdf(id) }
            _uiState.update {
                it.copy(
                    savedPdfs = updated,
                    latestGeneratedPdf = if (it.latestGeneratedPdf?.id == id) null else it.latestGeneratedPdf,
                    pdfStatusMessage = "Review PDF deleted.",
                )
            }
        }
    }

    fun refreshSavedPdfs() {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) { pdfStore.loadSavedPdfs() }
            _uiState.update { it.copy(savedPdfs = updated) }
        }
    }

    fun buildFollowUpPrompt(question: ExamQuestion, userPick: String?): String {
        val status = when {
            userPick.isNullOrBlank() -> "I skipped this question"
            userPick.equals(question.correctAnswer, true) -> "I got this right ($userPick)"
            else -> "I picked $userPick (wrong)"
        }
        return "Can you help me understand Q${question.number} better? $status. Official answer is ${question.correctAnswer}.\n\n\"${question.prompt}\""
    }

    private fun friendlyAiError(e: Exception): String {
        val raw = e.localizedMessage?.trim().orEmpty()
        return if (raw.isNotEmpty()) raw else "Could not reach AI Tutor. Check your connection and try again."
    }
}
