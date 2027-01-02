package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import kotlin.math.roundToInt

object AgentCodeGenerator {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generate(): String {
        val sb = StringBuilder("BRV-")
        repeat(6) {
            sb.append(ALPHABET[random.nextInt(ALPHABET.length)])
        }
        return sb.toString()
    }

    fun isValidCode(code: String): Boolean =
        code.matches(Regex("^[A-Z0-9\\-]{4,16}$"))
}

class ProgressRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google to sync exam progress.")
        }
        return uid
    }

    fun observeAttempts(expectedUid: String): Flow<List<ExamAttemptRecord>> = flow {
        val uid = expectedUid.takeIf { it.isNotBlank() && auth.currentUser?.uid == it } ?: return@flow
        val path = "users/$uid/attempts"
        emitAll(
            db.collection("users").document(uid).collection("attempts")
                .orderBy("completedAt", Query.Direction.DESCENDING)
                .limit(200)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExamAttemptRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProgress(expectedUid: String): Flow<List<ExamProgressRecord>> = flow {
        val uid = expectedUid.takeIf { it.isNotBlank() && auth.currentUser?.uid == it } ?: return@flow
        val path = "users/$uid/progress"
        emitAll(
            db.collection("users").document(uid).collection("progress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExamProgressRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBookmarks(expectedUid: String): Flow<List<BookmarkRecord>> = flow {
        val uid = expectedUid.takeIf { it.isNotBlank() && auth.currentUser?.uid == it } ?: return@flow
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BookmarkRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveAttemptAndProgress(result: LocalAttemptResult): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/attempts"
        return try {
            val uid = requireUserId()
            val safeTotal = result.scoredQuestions.coerceIn(1, 200)
            val safeScore = result.correctCount.coerceIn(0, safeTotal)
            val remaining = (safeTotal - safeScore).coerceAtLeast(0)
            val safeWrong = result.wrongCount.coerceIn(0, remaining)
            val safeSkipped = result.skippedCount.coerceIn(0, (remaining - safeWrong).coerceAtLeast(0))
            val safeDuration = result.durationSeconds.coerceIn(0, 86400)
            val safeExamId = result.examId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64).ifBlank { "unknown_exam" }
            val safeTitle = result.examTitle.trim().take(120).ifBlank { safeExamId }

            val userRef = db.collection("users").document(uid)
            val attemptRef = userRef.collection("attempts").document()
            val progressRef = userRef.collection("progress").document(safeExamId)
            docPath = progressRef.path

            val inferredSubjectId = when {
                safeExamId.startsWith("bio_") -> "biology"
                safeExamId.startsWith("chem_") -> "chemistry"
                safeExamId.startsWith("geo_") -> "geography"
                safeExamId.startsWith("econ_") -> "economics"
                safeExamId.startsWith("hist_") -> "history"
                else -> "physics"
            }

            db.runTransaction { tx ->
                // Firestore transactions require all reads before any writes.
                val existing = tx.get(progressRef)

                val attemptPayload = mapOf(
                    "userId" to uid,
                    "examId" to safeExamId,
                    "examTitle" to safeTitle,
                    "subjectId" to inferredSubjectId,
                    "score" to safeScore,
                    "totalQuestions" to safeTotal,
                    "correctCount" to safeScore,
                    "wrongCount" to safeWrong,
                    "skippedCount" to safeSkipped,
                    "durationSeconds" to safeDuration,
                    "completedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                tx.set(attemptRef, attemptPayload)

                if (!existing.exists()) {
                    val percent = ((safeScore.toDouble() / safeTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
                    val createProgress = mapOf(
                        "userId" to uid,
                        "examId" to safeExamId,
                        "bestScore" to safeScore,
                        "totalQuestions" to safeTotal,
                        "bestPercent" to percent,
                        "attemptsCount" to 1,
                        "lastScore" to safeScore,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    tx.set(progressRef, createProgress)
                } else {
                    val existingTotal = ((existing.get("totalQuestions") as? Number)?.toInt() ?: safeTotal).coerceIn(1, 200)
                    val prevBest = ((existing.get("bestScore") as? Number)?.toInt() ?: 0).coerceIn(0, existingTotal)
                    val prevAttempts = ((existing.get("attemptsCount") as? Number)?.toInt() ?: 0).coerceIn(0, 9999)
                    val clampedLastScore = safeScore.coerceIn(0, existingTotal)
                    val newBest = maxOf(prevBest, clampedLastScore)
                    val newBestPercent = ((newBest.toDouble() / existingTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
                    val updateProgress = mapOf(
                        "bestScore" to newBest,
                        "bestPercent" to newBestPercent,
                        "attemptsCount" to prevAttempts + 1,
                        "lastScore" to clampedLastScore,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    tx.update(progressRef, updateProgress)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(
        examId: String,
        examTitle: String,
        questionNumber: Int,
        questionPreview: String,
        currentlyBookmarked: Boolean,
    ): Result<Unit> {
        val bookmarkId = "${examId.take(48)}_q$questionNumber"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId()
            val bmRef = db.collection("users").document(uid).collection("bookmarks").document(bookmarkId)
            docPath = bmRef.path
            if (currentlyBookmarked) {
                bmRef.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "examId" to examId.take(64),
                    "examTitle" to examTitle.take(120),
                    "questionNumber" to questionNumber.coerceIn(1, 200),
                    "questionPreview" to questionPreview.trim().ifEmpty { "Physics question #$questionNumber" }.take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                bmRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (currentlyBookmarked) OperationType.DELETE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(expectedUid: String): Flow<StudentProfileRecord?> = flow {
        val uid = expectedUid.takeIf { it.isNotBlank() && auth.currentUser?.uid == it } ?: return@flow
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        StudentProfileRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    suspend fun saveUserProfile(profile: StudentProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val safeName = profile.fullName.trim().take(100)
            val safePhone = profile.phoneNumber.trim().take(25)
            val safeStream = if (profile.stream == StreamType.SOCIAL) "social" else "natural"
            val safeGrade = profile.grade.coerceIn(9, 12)
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "phoneNumber" to safePhone,
                    "stream" to safeStream,
                    "grade" to safeGrade,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            } else {
                val updatePayload = mapOf(
                    "fullName" to safeName,
                    "phoneNumber" to safePhone,
                    "stream" to safeStream,
                    "grade" to safeGrade,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setUserAgentRole(
        targetStudent: StudentProfileRecord,
        promote: Boolean,
    ): Result<StudentProfileRecord> {
        val targetUid = targetStudent.userId.ifBlank { targetStudent.id }
        val docPath = "users/$targetUid"
        return try {
            val adminUid = requireUserId()
            if (targetUid.isBlank()) {
                return Result.failure(IllegalArgumentException("Student account ID is missing."))
            }
            val ref = db.collection("users").document(targetUid)
            if (promote) {
                val code = targetStudent.agentCode.trim().uppercase()
                    .takeIf { AgentCodeGenerator.isValidCode(it) }
                    ?: AgentCodeGenerator.generate()
                val update = mapOf<String, Any>(
                    "role" to USER_ROLE_AGENT,
                    "agentCode" to code,
                    "agentPromotedBy" to adminUid,
                    "agentPromotedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(update).await()
                Result.success(
                    targetStudent.copy(
                        role = USER_ROLE_AGENT,
                        agentCode = code,
                        agentPromotedBy = adminUid,
                        agentPromotedAt = com.google.firebase.Timestamp.now(),
                    ),
                )
            } else {
                val update = mapOf<String, Any?>(
                    "role" to USER_ROLE_STUDENT,
                    "agentCode" to "",
                    "agentPromotedBy" to "",
                    "agentPromotedAt" to null,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(update).await()
                Result.success(
                    targetStudent.copy(
                        role = USER_ROLE_STUDENT,
                        agentCode = "",
                        agentPromotedBy = "",
                        agentPromotedAt = null,
                    ),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun getCachedExplanation(cacheKey: String): String? {
        if (auth.currentUser == null) return null
        val path = "explanations/$cacheKey"
        return try {
            val snap = db.collection("explanations").document(cacheKey).get().await()
            if (!snap.exists()) null
            else snap.getString("explanation")?.trim()?.takeIf { it.isNotEmpty() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    suspend fun saveCachedExplanation(
        cacheKey: String,
        examId: String,
        questionNumber: Int,
        subjectId: String,
        correctAnswer: String,
        explanation: String,
        model: String,
    ): Result<Unit> {
        val path = "explanations/$cacheKey"
        return try {
            val uid = requireUserId()
            val safeExamId = examId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)
            val safeQuestionNum = questionNumber.coerceIn(1, 200)
            val canonicalKey = "${safeExamId}_q$safeQuestionNum"
            if (safeExamId.isBlank() || cacheKey != canonicalKey) {
                return Result.failure(IllegalArgumentException("Cache key does not match examId and questionNumber."))
            }
            val safeSubject = subjectId.trim().lowercase().takeIf {
                it == "physics" || it == "biology" || it == "chemistry" || it == "geography" || it == "economics" || it == "history"
            } ?: "physics"
            val normalizedCorrect = correctAnswer.trim().uppercase()
            val safeCorrect = normalizedCorrect.takeIf {
                it in setOf("A", "B", "C", "D", "E", "F", "G", "H", "-")
            } ?: "-"
            val safeExplanation = explanation.trim().take(4000)
            val safeModel = model.trim().ifEmpty { "gemini-3.5-flash-lite" }.take(80)
            if (safeExplanation.isEmpty()) return Result.success(Unit)
            val payload = mapOf(
                "cacheKey" to canonicalKey,
                "examId" to safeExamId,
                "questionNumber" to safeQuestionNum,
                "subjectId" to safeSubject,
                "correctAnswer" to safeCorrect,
                "explanation" to safeExplanation,
                "model" to safeModel,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("explanations").document(canonicalKey).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // If another student cached it concurrently, immutability rejects overwrite cleanly.
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAdminDashboardData(examCatalog: List<ExamPart> = emptyList()): Result<AdminDashboardSnapshot> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val usersSnap = db.collection("users")
                .limit(1000)
                .get()
                .await()
            val students = usersSnap.toObjects(
                StudentProfileRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ).sortedBy { it.fullName.lowercase() }

            currentPath = "explanations"
            val cacheSnap = db.collection("explanations")
                .limit(5000)
                .get()
                .await()
            val cachedBySubject = mutableMapOf<String, Int>()
            cacheSnap.documents.forEach { doc ->
                val subj = doc.getString("subjectId") ?: "physics"
                cachedBySubject[subj] = (cachedBySubject[subj] ?: 0) + 1
            }

            currentPath = "collectionGroup/attempts"
            val attemptsSnap = db.collectionGroup("attempts")
                .limit(5000)
                .get()
                .await()
            val attemptsByUser = attemptsSnap.toObjects(
                ExamAttemptRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
                .filter { it.userId.isNotBlank() }
                .groupBy { it.userId }

            currentPath = "analytics_release/current"
            val releaseSnap = db.collection("analytics_release")
                .document("current")
                .get()
                .await()
            val currentRelease = if (releaseSnap.exists()) {
                releaseSnap.toObject(
                    AnalyticsReleaseRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            } else null

            val cohort = AnalyticsEngine.computeCohortAnalytics(
                students = students,
                attemptsByUser = attemptsByUser,
                examCatalog = examCatalog,
            )

            Result.success(
                AdminDashboardSnapshot(
                    adminUid = uid,
                    students = students,
                    cachedExplanationsCount = cacheSnap.size(),
                    cachedBySubject = cachedBySubject,
                    cohortAnalytics = cohort,
                    currentRelease = currentRelease,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, currentPath)
            Result.failure(e)
        }
    }

    suspend fun releaseAnalyticsToStudents(
        releaseTitle: String,
        cohort: CohortAnalyticsResult,
    ): Result<AnalyticsReleaseRecord> {
        var currentPath = "analytics_release/current"
        return try {
            val uid = requireUserId()
            val ranked = cohort.rankedStudents
            if (ranked.isEmpty()) {
                return Result.failure(IllegalStateException("No completed exam attempts found to release yet."))
            }
            val safeTitle = releaseTitle.trim().ifBlank { "Performance Analysis Release" }.take(120)
            val releaseId = "rel_${System.currentTimeMillis()}"

            // Chunk student report writes safely below Firestore's 500-write batch limit
            val chunks = ranked.chunked(400)
            chunks.forEachIndexed { chunkIdx, chunk ->
                val batch = db.batch()
                chunk.forEach { detail ->
                    val reportRef = db.collection("users")
                        .document(detail.userId)
                        .collection("reports")
                        .document(releaseId)
                    currentPath = reportRef.path
                    val reportJson = AnalyticsEngine.serializeDetailToJson(detail)
                    val payload = mapOf(
                        "userId" to detail.userId,
                        "releaseId" to releaseId,
                        "releaseTitle" to safeTitle,
                        "overallRank" to detail.overallRank.coerceIn(1, ranked.size),
                        "totalRankedStudents" to ranked.size,
                        "overallAveragePercent" to detail.overallAveragePercent.coerceIn(0, 100),
                        "overallImprovementDelta" to detail.overallImprovementDelta.coerceIn(-100, 100),
                        "chronologicalTrendDelta" to detail.chronologicalTrendDelta.coerceIn(-100, 100),
                        "totalAttempts" to detail.totalAttempts.coerceIn(1, 5000),
                        "uniqueExamsCount" to detail.uniqueExamsCount.coerceIn(1, 200),
                        "reportJson" to reportJson,
                        "releasedBy" to uid,
                        "releasedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(reportRef, payload)
                }
                if (chunkIdx == chunks.lastIndex) {
                    val releaseRef = db.collection("analytics_release").document("current")
                    currentPath = releaseRef.path
                    batch.set(
                        releaseRef,
                        mapOf(
                            "releaseId" to releaseId,
                            "releaseTitle" to safeTitle,
                            "totalRankedStudents" to ranked.size,
                            "isReleased" to true,
                            "releasedBy" to uid,
                            "releasedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                batch.commit().await()
            }

            Result.success(
                AnalyticsReleaseRecord(
                    id = "current",
                    releaseId = releaseId,
                    releaseTitle = safeTitle,
                    totalRankedStudents = ranked.size.toLong(),
                    isReleased = true,
                    releasedBy = uid,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun unreleaseAnalytics(current: AnalyticsReleaseRecord): Result<AnalyticsReleaseRecord> {
        val path = "analytics_release/current"
        return try {
            val uid = requireUserId()
            val safeId = current.releaseId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64).ifBlank { "rel_hidden" }
            val safeTitle = current.releaseTitle.trim().ifBlank { "Performance Analysis Release" }.take(120)
            val safeTotal = current.totalRankedStudents.toInt().coerceIn(0, 50000)
            db.collection("analytics_release").document("current")
                .set(
                    mapOf(
                        "releaseId" to safeId,
                        "releaseTitle" to safeTitle,
                        "totalRankedStudents" to safeTotal,
                        "isReleased" to false,
                        "releasedBy" to uid,
                        "releasedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(current.copy(isReleased = false))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAnalyticsRelease(expectedUid: String): Flow<AnalyticsReleaseRecord?> = flow {
        val uid = expectedUid.takeIf { it.isNotBlank() && auth.currentUser?.uid == it } ?: return@flow
        val path = "analytics_release/current"
        emitAll(
            db.collection("analytics_release").document("current")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        AnalyticsReleaseRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    suspend fun fetchStudentReport(expectedUid: String, releaseId: String): Result<StudentReportRecord?> {
        val safeReleaseId = releaseId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)
        val path = "users/$expectedUid/reports/$safeReleaseId"
        return try {
            val uid = requireUserId()
            if (uid != expectedUid || safeReleaseId.isBlank()) {
                return Result.success(null)
            }
            val snap = db.collection("users").document(uid).collection("reports").document(safeReleaseId)
                .get()
                .await()
            val record = if (snap.exists()) {
                snap.toObject(
                    StudentReportRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            } else null
            Result.success(record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }
}

data class AdminDashboardSnapshot(
    val adminUid: String,
    val students: List<StudentProfileRecord>,
    val cachedExplanationsCount: Int,
    val cachedBySubject: Map<String, Int>,
    val cohortAnalytics: CohortAnalyticsResult = CohortAnalyticsResult(emptyList(), 0, 0, 0, 0),
    val currentRelease: AnalyticsReleaseRecord? = null,
)
