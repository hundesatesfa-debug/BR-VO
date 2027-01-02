package com.example.share

import androidx.compose.ui.graphics.Color
import com.example.data.ExamAttemptRecord
import com.example.data.LocalAttemptResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class MotivationalCardTheme(
    val id: String,
    val label: String,
    val startArgb: Int,
    val endArgb: Int,
    val accentArgb: Int,
    val glowArgb: Int,
) {
    COBALT(
        id = "cobalt",
        label = "Cobalt",
        startArgb = 0xFF0F1738.toInt(),
        endArgb = 0xFF1D4ED8.toInt(),
        accentArgb = 0xFF93C5FD.toInt(),
        glowArgb = 0x4860A5FA,
    ),
    EMERALD(
        id = "emerald",
        label = "Emerald",
        startArgb = 0xFF063833.toInt(),
        endArgb = 0xFF0D9488.toInt(),
        accentArgb = 0xFF6EE7B7.toInt(),
        glowArgb = 0x482DD4BF,
    ),
    AMBER(
        id = "amber",
        label = "Gold",
        startArgb = 0xFF451A03.toInt(),
        endArgb = 0xFFB45309.toInt(),
        accentArgb = 0xFFFDE047.toInt(),
        glowArgb = 0x4CFBBF24,
    ),
    MIDNIGHT(
        id = "midnight",
        label = "Slate",
        startArgb = 0xFF0B1120.toInt(),
        endArgb = 0xFF312E81.toInt(),
        accentArgb = 0xFFC4B5FD.toInt(),
        glowArgb = 0x46818CF8,
    );

    val startColor: Color get() = Color(startArgb)
    val endColor: Color get() = Color(endArgb)
    val accentColor: Color get() = Color(accentArgb)
}

enum class MotivationTier(val badgeText: String, val quotes: List<String>) {
    CHAMPION(
        badgeText = "EXCELLENCE AWARD",
        quotes = listOf(
            "Consistency turned hard problems into easy points. Keep leading the way!",
            "That score is proof that focused preparation beats exam anxiety every time.",
            "Top-tier discipline today builds your university seat tomorrow.",
        ),
    ),
    MOMENTUM(
        badgeText = "STRONG MOMENTUM",
        quotes = listOf(
            "You are closer to mastery than you think. Review the missed items and soar higher!",
            "Solid speed and accuracy—every mock exam sharpens your edge for ESSLCE.",
            "Strong work! Turn today's few misses into guaranteed marks next time.",
        ),
    ),
    GROWING(
        badgeText = "RISING SCHOLAR",
        quotes = listOf(
            "Progress is built one timed exam at a time. Stay steady and watch your score climb!",
            "Every question you practiced today is one less surprise on exam day.",
            "Great courage finishing the exam. Study the explanations and come back stronger!",
        ),
    ),
    RESILIENCE(
        badgeText = "NEVER GIVE UP",
        quotes = listOf(
            "Champions are made in practice, not perfection. Review your mistakes and try again!",
            "Showing up and timing yourself already puts you ahead. Tomorrow's score starts now.",
            "Every wrong answer today is a free lesson before the real national exam.",
        ),
    );

    companion object {
        fun forPercent(percent: Int): MotivationTier = when {
            percent >= 85 -> CHAMPION
            percent >= 70 -> MOMENTUM
            percent >= 50 -> GROWING
            else -> RESILIENCE
        }
    }
}

data class MotivationalCardData(
    val examTitle: String,
    val subjectLabel: String,
    val studentName: String,
    val marksEarned: Int,
    val totalQuestions: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val skippedCount: Int,
    val durationSeconds: Int,
    val completedAtMillis: Long = System.currentTimeMillis(),
) {
    val percent: Int
        get() = if (totalQuestions > 0) {
            ((marksEarned.toDouble() / totalQuestions.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            0
        }

    val tier: MotivationTier
        get() = MotivationTier.forPercent(percent)

    val formattedDuration: String
        get() = formatCardDuration(durationSeconds)

    val paceLabel: String
        get() {
            if (totalQuestions <= 0 || durationSeconds <= 0) return "Timed mock"
            val secPerQ = (durationSeconds.toDouble() / totalQuestions.toDouble()).roundToInt()
            return if (secPerQ < 60) {
                "${secPerQ}s / question"
            } else {
                val m = secPerQ / 60
                val s = secPerQ % 60
                "${m}m ${s}s / q"
            }
        }

    val formattedDate: String
        get() = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(completedAtMillis))

    val marksSummary: String
        get() = "$marksEarned / $totalQuestions"

    fun shareCaption(quote: String): String = buildString {
        appendLine("My BR@VO Exam Result — $examTitle")
        appendLine("• Questions: $totalQuestions")
        appendLine("• Time: $formattedDuration ($paceLabel)")
        appendLine("• Marks: $marksEarned / $totalQuestions ($percent%)")
        appendLine()
        appendLine("\"$quote\"")
        append("Grade 12 ESSLCE Prep • BR@VO")
    }

    companion object {
        fun fromLocalResult(
            result: LocalAttemptResult,
            subjectLabel: String,
            studentName: String?,
        ): MotivationalCardData = MotivationalCardData(
            examTitle = result.examTitle,
            subjectLabel = subjectLabel,
            studentName = studentName?.trim()?.takeIf { it.isNotBlank() } ?: "BR@VO Scholar",
            marksEarned = result.correctCount.coerceAtLeast(0),
            totalQuestions = result.scoredQuestions.coerceAtLeast(0),
            correctCount = result.correctCount.coerceAtLeast(0),
            wrongCount = result.wrongCount.coerceAtLeast(0),
            skippedCount = result.skippedCount.coerceAtLeast(0),
            durationSeconds = result.durationSeconds.coerceAtLeast(0),
            completedAtMillis = System.currentTimeMillis(),
        )

        fun fromAttemptRecord(
            attempt: ExamAttemptRecord,
            studentName: String?,
        ): MotivationalCardData {
            val subject = when (attempt.subjectId.lowercase()) {
                "physics" -> "Physics"
                "biology" -> "Biology"
                "chemistry" -> "Chemistry"
                "geography" -> "Geography"
                "economics" -> "Economics"
                "history" -> "History"
                else -> "ESSLCE Exam"
            }
            return MotivationalCardData(
                examTitle = attempt.examTitle,
                subjectLabel = subject,
                studentName = studentName?.trim()?.takeIf { it.isNotBlank() } ?: "BR@VO Scholar",
                marksEarned = attempt.score.toInt().coerceAtLeast(0),
                totalQuestions = attempt.totalQuestions.toInt().coerceAtLeast(0),
                correctCount = attempt.correctCount.toInt().coerceAtLeast(0),
                wrongCount = attempt.wrongCount.toInt().coerceAtLeast(0),
                skippedCount = attempt.skippedCount.toInt().coerceAtLeast(0),
                durationSeconds = attempt.durationSeconds.toInt().coerceAtLeast(0),
                completedAtMillis = attempt.completedAt?.toDate()?.time ?: System.currentTimeMillis(),
            )
        }
    }
}

fun formatCardDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return when {
        hours > 0 -> "${hours}h ${mins.toString().padStart(2, '0')}m"
        mins > 0 -> "${mins}m ${secs.toString().padStart(2, '0')}s"
        else -> "${secs}s"
    }
}
