package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiTutorService
import com.example.data.ExamQuestion
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val TAG = "AiTutorViewModel"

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
    data class Success(val text: String) : ExplanationUiState
    data class Error(val message: String) : ExplanationUiState
}

data class AiTutorUiState(
    val messages: List<TutorChatMessage> = emptyList(),
    val isSending: Boolean = false,
    val errorMessage: String? = null,
    val explanations: Map<String, ExplanationUiState> = emptyMap(),
)

class AiTutorViewModel : ViewModel() {

    private val aiService = AiTutorService()
    private val chatHistory = mutableListOf<Content>()
    private val explanationSemaphore = Semaphore(2)

    private val _uiState = MutableStateFlow(AiTutorUiState())
    val uiState: StateFlow<AiTutorUiState> = _uiState.asStateFlow()

    fun sendMessage(rawText: String) {
        val userText = rawText.trim()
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

    fun explanationKey(examId: String, questionNumber: Int): String = "${examId}_q$questionNumber"

    /**
     * Generates an AI explanation for a completed exam question.
     * Results are cached in memory per (examId, questionNumber) so scrolling never re-requests.
     */
    fun requestExplanation(
        examId: String,
        question: ExamQuestion,
        userPick: String?,
        forceRetry: Boolean = false,
        subjectName: String = "ESSLCE",
    ) {
        val key = explanationKey(examId, question.number)
        val current = _uiState.value.explanations[key]
        if (!forceRetry && (current is ExplanationUiState.Loading || current is ExplanationUiState.Streaming || current is ExplanationUiState.Success)) {
            return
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
            Explain this Grade 12 $subjectName exam question clearly for the student after finishing their exam:
            
            Question ${question.number}: ${question.prompt}
            Options:
            $optionsBlock
            
            Official Correct Answer: ${question.correctAnswer}
            $studentStatus
        """.trimIndent()

        viewModelScope.launch {
            explanationSemaphore.withPermit {
                try {
                    val result = aiService.streamQuestionExplanation(
                        prompt = prompt,
                        onChunk = { accumulated ->
                            _uiState.update { st ->
                                st.copy(explanations = st.explanations + (key to ExplanationUiState.Streaming(accumulated)))
                            }
                        },
                    )
                    if (result.isNotBlank()) {
                        _uiState.update { st ->
                            st.copy(explanations = st.explanations + (key to ExplanationUiState.Success(result)))
                        }
                    } else {
                        _uiState.update { st ->
                            st.copy(explanations = st.explanations + (key to ExplanationUiState.Error("No explanation returned.")))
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
                }
            }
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
