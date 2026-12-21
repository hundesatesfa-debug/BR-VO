package com.example.data

enum class StreamType(val id: String, val label: String) {
    NATURAL("natural", "Natural Science"),
    SOCIAL("social", "Social Science"),
}

data class SubjectItem(
    val id: String,
    val name: String,
    val stream: StreamType,
    val tagline: String,
    val examCount: Int,
    val questionCount: Int,
    val isAvailable: Boolean,
)

data class ExamOption(
    val label: String, // "A", "B", "C", "D", "E"
    val text: String,
)

data class ExamQuestion(
    val number: Int,
    val prompt: String,
    val options: List<ExamOption>,
    val correctAnswer: String, // Empty string when no official key is printed
    val diagramType: String? = null,
    val sectionLabel: String? = null,
    val explanation: String? = null,
)

data class ExamPart(
    val id: String,
    val subjectId: String = "physics",
    val partNumber: Int,
    val title: String,
    val topicSubtitle: String,
    val pageRange: String,
    val durationMinutes: Int,
    val isFree: Boolean,
    val hasOfficialKey: Boolean,
    val isWorksheet: Boolean = false,
    val questions: List<ExamQuestion>,
)

data class PhysicsConstant(
    val name: String,
    val symbol: String,
    val value: String,
)

data class LocalAttemptResult(
    val examId: String,
    val examTitle: String,
    val totalQuestions: Int,
    val scoredQuestions: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val skippedCount: Int,
    val durationSeconds: Int,
    val selectedAnswers: Map<Int, String>,
)
