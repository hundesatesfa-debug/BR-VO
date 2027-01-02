package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class StudentProfile(
    val fullName: String,
    val phoneNumber: String,
    val stream: StreamType,
    val grade: Int,
) {
    val gradeLabel: String get() = "Grade $grade"
}

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class AppMode(val id: String, val label: String) {
    STUDENT("student", "User Mode"),
    AGENT("agent", "Agent Mode");

    companion object {
        fun fromId(id: String?): AppMode = entries.firstOrNull { it.id == id } ?: STUDENT
    }
}

class StudentProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadProfile(): StudentProfile? {
        val name = prefs.getString(KEY_NAME, null)?.trim().orEmpty()
        val phone = prefs.getString(KEY_PHONE, null)?.trim().orEmpty()
        if (name.isEmpty() || phone.isEmpty()) return null
        val streamId = prefs.getString(KEY_STREAM, StreamType.NATURAL.id)
        val stream = if (streamId == StreamType.SOCIAL.id) StreamType.SOCIAL else StreamType.NATURAL
        val grade = prefs.getInt(KEY_GRADE, 12).coerceIn(9, 12)
        return StudentProfile(fullName = name, phoneNumber = phone, stream = stream, grade = grade)
    }

    fun saveProfile(profile: StudentProfile) {
        prefs.edit()
            .putString(KEY_NAME, profile.fullName.trim().take(100))
            .putString(KEY_PHONE, profile.phoneNumber.trim().take(25))
            .putString(KEY_STREAM, profile.stream.id)
            .putInt(KEY_GRADE, profile.grade.coerceIn(9, 12))
            .apply()
    }

    fun clearProfile() {
        prefs.edit()
            .remove(KEY_NAME)
            .remove(KEY_PHONE)
            .remove(KEY_STREAM)
            .remove(KEY_GRADE)
            .apply()
    }

    fun loadAttempts(): List<ExamAttemptRecord> {
        val raw = prefs.getString(KEY_ATTEMPTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ExamAttemptRecord(
                            id = o.optString("id"),
                            userId = "local",
                            examId = o.optString("examId"),
                            examTitle = o.optString("examTitle"),
                            subjectId = o.optString("subjectId", "physics"),
                            score = o.optLong("score"),
                            totalQuestions = o.optLong("totalQuestions"),
                            correctCount = o.optLong("correctCount"),
                            wrongCount = o.optLong("wrongCount"),
                            skippedCount = o.optLong("skippedCount"),
                            durationSeconds = o.optLong("durationSeconds"),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadProgress(): Map<String, ExamProgressRecord> {
        val raw = prefs.getString(KEY_PROGRESS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, ExamProgressRecord>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val examId = keys.next()
                val o = obj.getJSONObject(examId)
                map[examId] = ExamProgressRecord(
                    id = examId,
                    userId = "local",
                    examId = examId,
                    bestScore = o.optLong("bestScore"),
                    totalQuestions = o.optLong("totalQuestions"),
                    bestPercent = o.optLong("bestPercent"),
                    attemptsCount = o.optLong("attemptsCount"),
                    lastScore = o.optLong("lastScore"),
                )
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveAttemptAndProgress(result: LocalAttemptResult) {
        val safeExamId = result.examId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64).ifBlank { "unknown_exam" }
        val safeTotal = result.scoredQuestions.coerceIn(1, 200)
        val safeScore = result.correctCount.coerceIn(0, safeTotal)
        val remaining = (safeTotal - safeScore).coerceAtLeast(0)
        val safeWrong = result.wrongCount.coerceIn(0, remaining)
        val safeSkipped = result.skippedCount.coerceIn(0, (remaining - safeWrong).coerceAtLeast(0))
        val percent = ((safeScore.toDouble() / safeTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)

        // Append attempt to front (max 200)
        val attemptsArr = try {
            JSONArray(prefs.getString(KEY_ATTEMPTS, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
        val inferredSubjectId = when {
            safeExamId.startsWith("bio_") -> "biology"
            safeExamId.startsWith("chem_") -> "chemistry"
            safeExamId.startsWith("geo_") -> "geography"
            safeExamId.startsWith("econ_") -> "economics"
            safeExamId.startsWith("hist_") -> "history"
            else -> "physics"
        }
        val newAttempt = JSONObject().apply {
            put("id", "local_${System.currentTimeMillis()}_${safeExamId}")
            put("examId", safeExamId)
            put("examTitle", result.examTitle.trim().take(120))
            put("subjectId", inferredSubjectId)
            put("score", safeScore)
            put("totalQuestions", safeTotal)
            put("correctCount", safeScore)
            put("wrongCount", safeWrong)
            put("skippedCount", safeSkipped)
            put("durationSeconds", result.durationSeconds.coerceIn(0, 86400))
        }
        val nextArr = JSONArray().apply { put(newAttempt) }
        for (i in 0 until minOf(attemptsArr.length(), 199)) {
            nextArr.put(attemptsArr.getJSONObject(i))
        }

        // Update progress map monotonically
        val progObj = try {
            JSONObject(prefs.getString(KEY_PROGRESS, "{}") ?: "{}")
        } catch (_: Exception) {
            JSONObject()
        }
        val prev = progObj.optJSONObject(safeExamId)
        val prevTotal = (prev?.optInt("totalQuestions", safeTotal) ?: safeTotal).coerceIn(1, 200)
        val prevBest = (prev?.optInt("bestScore", 0) ?: 0).coerceIn(0, prevTotal)
        val prevAttempts = (prev?.optInt("attemptsCount", 0) ?: 0).coerceIn(0, 9999)
        val effectiveTotal = if (prev != null) prevTotal else safeTotal
        val clampedLast = safeScore.coerceIn(0, effectiveTotal)
        val newBest = maxOf(prevBest, clampedLast)
        val newBestPct = ((newBest.toDouble() / effectiveTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        progObj.put(
            safeExamId,
            JSONObject().apply {
                put("bestScore", newBest)
                put("totalQuestions", effectiveTotal)
                put("bestPercent", newBestPct)
                put("attemptsCount", prevAttempts + 1)
                put("lastScore", clampedLast)
            },
        )

        prefs.edit()
            .putString(KEY_ATTEMPTS, nextArr.toString())
            .putString(KEY_PROGRESS, progObj.toString())
            .apply()
    }

    data class PendingSyncAttempt(
        val id: String,
        val result: LocalAttemptResult,
    )

    fun enqueuePendingSync(result: LocalAttemptResult): String {
        val id = "pend_${System.currentTimeMillis()}_${result.examId.take(24)}"
        val existing = loadPendingSync().toMutableList()
        existing.add(PendingSyncAttempt(id = id, result = result))
        val trimmed = if (existing.size > MAX_PENDING_SYNC) existing.takeLast(MAX_PENDING_SYNC) else existing
        persistPendingSync(trimmed)
        return id
    }

    fun loadPendingSync(): List<PendingSyncAttempt> {
        val raw = prefs.getString(KEY_PENDING_SYNC, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id")
                    val examId = o.optString("examId")
                    if (id.isNotBlank() && examId.isNotBlank()) {
                        add(
                            PendingSyncAttempt(
                                id = id,
                                result = LocalAttemptResult(
                                    examId = examId,
                                    examTitle = o.optString("examTitle", examId),
                                    totalQuestions = o.optInt("totalQuestions", 1).coerceIn(1, 200),
                                    scoredQuestions = o.optInt("scoredQuestions", 1).coerceIn(1, 200),
                                    correctCount = o.optInt("correctCount", 0).coerceIn(0, 200),
                                    wrongCount = o.optInt("wrongCount", 0).coerceIn(0, 200),
                                    skippedCount = o.optInt("skippedCount", 0).coerceIn(0, 200),
                                    durationSeconds = o.optInt("durationSeconds", 0).coerceIn(0, 86400),
                                    selectedAnswers = emptyMap(),
                                ),
                            ),
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun removePendingSync(id: String) {
        val remaining = loadPendingSync().filterNot { it.id == id }
        persistPendingSync(remaining)
    }

    private fun persistPendingSync(items: List<PendingSyncAttempt>) {
        val arr = JSONArray()
        items.forEach { item ->
            val r = item.result
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("examId", r.examId.take(64))
                    put("examTitle", r.examTitle.take(120))
                    put("totalQuestions", r.totalQuestions.coerceIn(1, 200))
                    put("scoredQuestions", r.scoredQuestions.coerceIn(1, 200))
                    put("correctCount", r.correctCount.coerceIn(0, 200))
                    put("wrongCount", r.wrongCount.coerceIn(0, 200))
                    put("skippedCount", r.skippedCount.coerceIn(0, 200))
                    put("durationSeconds", r.durationSeconds.coerceIn(0, 86400))
                },
            )
        }
        prefs.edit().putString(KEY_PENDING_SYNC, arr.toString()).apply()
    }

    fun loadBookmarks(): List<BookmarkRecord> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        BookmarkRecord(
                            id = o.optString("id"),
                            userId = "local",
                            examId = o.optString("examId"),
                            examTitle = o.optString("examTitle"),
                            questionNumber = o.optLong("questionNumber"),
                            questionPreview = o.optString("questionPreview"),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun toggleBookmark(
        examId: String,
        examTitle: String,
        questionNumber: Int,
        questionPreview: String,
    ): List<BookmarkRecord> {
        val id = "${examId.take(48)}_q$questionNumber"
        val current = loadBookmarks().toMutableList()
        val existingIdx = current.indexOfFirst { it.id == id }
        if (existingIdx >= 0) {
            current.removeAt(existingIdx)
        } else {
            current.add(
                0,
                BookmarkRecord(
                    id = id,
                    userId = "local",
                    examId = examId.take(64),
                    examTitle = examTitle.take(120),
                    questionNumber = questionNumber.toLong(),
                    questionPreview = questionPreview.trim().ifEmpty { "Physics question #$questionNumber" }.take(240),
                ),
            )
        }
        val arr = JSONArray()
        current.forEach { bm ->
            arr.put(
                JSONObject().apply {
                    put("id", bm.id)
                    put("examId", bm.examId)
                    put("examTitle", bm.examTitle)
                    put("questionNumber", bm.questionNumber)
                    put("questionPreview", bm.questionPreview)
                },
            )
        }
        prefs.edit().putString(KEY_BOOKMARKS, arr.toString()).apply()
        return current
    }

    fun loadThemeMode(): ThemeMode =
        ThemeMode.fromId(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.id))

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.id).apply()
    }

    fun loadPreferredMode(): AppMode =
        AppMode.fromId(prefs.getString(KEY_PREFERRED_MODE, AppMode.STUDENT.id))

    fun savePreferredMode(mode: AppMode) {
        prefs.edit().putString(KEY_PREFERRED_MODE, mode.id).apply()
    }

    fun hasAutoOpenedAgentForUid(uid: String): Boolean =
        uid.isNotBlank() && prefs.getBoolean("$KEY_AGENT_AUTO_OPEN_PREFIX$uid", false)

    fun markAutoOpenedAgentForUid(uid: String) {
        if (uid.isBlank()) return
        prefs.edit().putBoolean("$KEY_AGENT_AUTO_OPEN_PREFIX$uid", true).apply()
    }

    fun clearAutoOpenedAgentForUid(uid: String) {
        if (uid.isBlank()) return
        prefs.edit().remove("$KEY_AGENT_AUTO_OPEN_PREFIX$uid").apply()
    }

    companion object {
        private const val PREFS_NAME = "apex12_student_prefs"
        private const val KEY_NAME = "profile_full_name"
        private const val KEY_PHONE = "profile_phone_number"
        private const val KEY_STREAM = "profile_stream"
        private const val KEY_GRADE = "profile_grade"
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_PREFERRED_MODE = "app_preferred_mode"
        private const val KEY_AGENT_AUTO_OPEN_PREFIX = "agent_auto_opened_"
        private const val KEY_ATTEMPTS = "local_attempts_json"
        private const val KEY_PROGRESS = "local_progress_json"
        private const val KEY_BOOKMARKS = "local_bookmarks_json"
        private const val KEY_PENDING_SYNC = "pending_sync_attempts_json"
        const val MAX_PENDING_SYNC = 25
    }
}
