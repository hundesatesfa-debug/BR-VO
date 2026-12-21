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
        val safeTotal = result.scoredQuestions.coerceIn(1, 200)
        val safeScore = result.correctCount.coerceIn(0, safeTotal)
        val percent = ((safeScore.toDouble() / safeTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)

        // Append attempt to front (max 50)
        val attemptsArr = try {
            JSONArray(prefs.getString(KEY_ATTEMPTS, "[]"))
        } catch (_: Exception) {
            JSONArray()
        }
        val inferredSubjectId = when {
            result.examId.startsWith("bio_") -> "biology"
            result.examId.startsWith("geo_") -> "geography"
            else -> "physics"
        }
        val newAttempt = JSONObject().apply {
            put("id", "local_${System.currentTimeMillis()}")
            put("examId", result.examId)
            put("examTitle", result.examTitle)
            put("subjectId", inferredSubjectId)
            put("score", safeScore)
            put("totalQuestions", safeTotal)
            put("correctCount", safeScore)
            put("wrongCount", result.wrongCount.coerceAtLeast(0))
            put("skippedCount", result.skippedCount.coerceAtLeast(0))
            put("durationSeconds", result.durationSeconds.coerceAtLeast(0))
        }
        val nextArr = JSONArray().apply { put(newAttempt) }
        for (i in 0 until minOf(attemptsArr.length(), 49)) {
            nextArr.put(attemptsArr.getJSONObject(i))
        }

        // Update progress map
        val progObj = try {
            JSONObject(prefs.getString(KEY_PROGRESS, "{}"))
        } catch (_: Exception) {
            JSONObject()
        }
        val prev = progObj.optJSONObject(result.examId)
        val prevBest = prev?.optInt("bestScore", 0) ?: 0
        val prevBestPct = prev?.optInt("bestPercent", 0) ?: 0
        val prevAttempts = prev?.optInt("attemptsCount", 0) ?: 0
        progObj.put(
            result.examId,
            JSONObject().apply {
                put("bestScore", maxOf(prevBest, safeScore).coerceAtMost(safeTotal))
                put("totalQuestions", safeTotal)
                put("bestPercent", maxOf(prevBestPct, percent).coerceIn(0, 100))
                put("attemptsCount", prevAttempts + 1)
                put("lastScore", safeScore)
            },
        )

        prefs.edit()
            .putString(KEY_ATTEMPTS, nextArr.toString())
            .putString(KEY_PROGRESS, progObj.toString())
            .apply()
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

    companion object {
        private const val PREFS_NAME = "apex12_student_prefs"
        private const val KEY_NAME = "profile_full_name"
        private const val KEY_PHONE = "profile_phone_number"
        private const val KEY_STREAM = "profile_stream"
        private const val KEY_GRADE = "profile_grade"
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_ATTEMPTS = "local_attempts_json"
        private const val KEY_PROGRESS = "local_progress_json"
        private const val KEY_BOOKMARKS = "local_bookmarks_json"
    }
}
