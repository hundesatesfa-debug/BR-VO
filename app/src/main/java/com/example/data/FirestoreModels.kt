package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ExamAttemptRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val subjectId: String = "physics",
    val score: Long = 0L,
    val totalQuestions: Long = 0L,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val skippedCount: Long = 0L,
    val durationSeconds: Long = 0L,
    @ServerTimestamp val completedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ExamProgressRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examId: String = "",
    val bestScore: Long = 0L,
    val totalQuestions: Long = 0L,
    val bestPercent: Long = 0L,
    val attemptsCount: Long = 0L,
    val lastScore: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BookmarkRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val questionNumber: Long = 0L,
    val questionPreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudentProfileRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val phoneNumber: String = "",
    val stream: String = StreamType.NATURAL.id,
    val grade: Long = 12L,
    val role: String = USER_ROLE_STUDENT,
    val agentCode: String = "",
    @ServerTimestamp val agentPromotedAt: Timestamp? = null,
    val agentPromotedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isAgent: Boolean get() = role.equals(USER_ROLE_AGENT, ignoreCase = true)
}

const val USER_ROLE_STUDENT = "student"
const val USER_ROLE_AGENT = "agent"

@Keep
@IgnoreExtraProperties
data class CachedExplanationRecord(
    @DocumentId val id: String = "",
    val cacheKey: String = "",
    val examId: String = "",
    val questionNumber: Long = 0L,
    val subjectId: String = "physics",
    val correctAnswer: String = "",
    val explanation: String = "",
    val model: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AnalyticsReleaseRecord(
    @DocumentId val id: String = "",
    val releaseId: String = "",
    val releaseTitle: String = "",
    val totalRankedStudents: Long = 0L,
    val isReleased: Boolean = false,
    val releasedBy: String = "",
    @ServerTimestamp val releasedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudentReportRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val releaseId: String = "",
    val releaseTitle: String = "",
    val overallRank: Long = 1L,
    val totalRankedStudents: Long = 1L,
    val overallAveragePercent: Long = 0L,
    val overallImprovementDelta: Long = 0L,
    val chronologicalTrendDelta: Long = 0L,
    val totalAttempts: Long = 0L,
    val uniqueExamsCount: Long = 0L,
    val reportJson: String = "{}",
    val releasedBy: String = "",
    @ServerTimestamp val releasedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
