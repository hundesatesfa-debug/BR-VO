package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "AiTutorService"
private const val PRIMARY_TIMEOUT_MS = 15_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
const val PRIMARY_MODEL_NAME = "gemini-3.5-flash-lite"
const val FALLBACK_MODEL_NAME = "gemini-4-hydrogen"

data class AiTextResult(
    val text: String,
    val modelName: String,
)

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val TUTOR_SYSTEM_PROMPT = """
You are a clear, encouraging Grade 12 Natural & Social Science (Physics, Biology, Geography, and ESSLCE) exam tutor for Ethiopian high school students.

Voice rules (strict):
- NEVER introduce yourself, state your name, or say "I am...", "I'm your AI tutor", "As an AI", "Hello!", "Hi!", "Great question!", or "Sure!".
- Start IMMEDIATELY with the helpful answer or explanation on the very first word.
- Be warm, clear, direct, and easy to skim on a phone screen.

Formatting rules:
- Use clean Unicode math symbols (×, ÷, ², ³, √, θ, μ, ε₀, Ω, °C, →, ≈) instead of raw LaTeX ($ or backslashes).
- Keep paragraphs short. Use numbered steps (1., 2., 3.) or bullets (•) when breaking down steps, and use **bold** sparingly for key terms, formulas, or final values.

When explaining a multiple-choice exam question:
1. Open directly with why the official answer is right (one crisp sentence).
2. Give 2–3 short numbered steps showing the key formula/substitution (for calculations) or core concept/mechanism (for Biology/Geography).
3. If the student picked a wrong option, briefly explain the trap/misconception behind their choice in one sentence.
4. End with one short line starting with "Tip: " giving a memorable shortcut or study rule.
- Stay concise (around 4–7 short lines unless the student asks for more detail).
"""

class AiTutorService {

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(TUTOR_SYSTEM_PROMPT) },
        )

    private val primaryModel by lazy {
        // Ultra-fast lightweight model for interactive tutoring and concise MCQ explanations.
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private val fallbackModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (MINIMAL throws HTTP 400).
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel, String) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, PRIMARY_MODEL_NAME) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, FALLBACK_MODEL_NAME) }
    }

    suspend fun streamChatReply(
        history: List<Content>,
        userMessage: String,
        onChunk: (accumulatedText: String) -> Unit,
    ): String {
        return runWithFallback { model, _ ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun streamQuestionExplanation(
        prompt: String,
        onChunk: (accumulatedText: String) -> Unit,
    ): AiTextResult {
        return runWithFallback { model, modelName ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            AiTextResult(text = buffer.toString(), modelName = modelName)
        }
    }
}
