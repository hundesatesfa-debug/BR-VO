package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedStudyPdf(
    val id: String,
    val examId: String,
    val examTitle: String,
    val subjectName: String,
    val fileName: String,
    val wrongCount: Int,
    val skippedCount: Int,
    val scorePercent: Int,
    val createdAtMillis: Long,
    val fileSizeBytes: Long,
)

/**
 * Tracks wrong-answer review PDFs generated inside app-internal storage.
 * Files persist indefinitely until the student explicitly deletes them.
 */
class StudyPdfStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val pdfDir: File
        get() = File(appContext.filesDir, "study_pdfs").apply { mkdirs() }

    /**
     * Resolves a PDF filename strictly inside [pdfDir], rejecting directory separators,
     * traversal sequences, or symlinks escaping the study_pdfs directory.
     */
    fun resolveSafeFile(fileName: String): File? {
        val trimmed = fileName.trim()
        if (trimmed.isEmpty() || trimmed.length > 160) return null
        if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains("..") || trimmed.contains('\u0000')) {
            return null
        }
        return try {
            val baseDir = pdfDir.canonicalFile
            val candidate = File(baseDir, trimmed).canonicalFile
            val basePrefix = baseDir.path.trimEnd(File.separatorChar) + File.separator
            if (candidate.path.startsWith(basePrefix)) candidate else null
        } catch (_: Exception) {
            null
        }
    }

    fun loadSavedPdfs(): List<SavedStudyPdf> {
        val raw = prefs.getString(KEY_SAVED_PDFS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val valid = mutableListOf<SavedStudyPdf>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val fileName = o.optString("fileName")
                val file = resolveSafeFile(fileName)
                if (file != null && file.exists() && file.isFile) {
                    valid.add(
                        SavedStudyPdf(
                            id = o.optString("id"),
                            examId = o.optString("examId"),
                            examTitle = o.optString("examTitle"),
                            subjectName = o.optString("subjectName"),
                            fileName = file.name,
                            wrongCount = o.optInt("wrongCount", 0),
                            skippedCount = o.optInt("skippedCount", 0),
                            scorePercent = o.optInt("scorePercent", 0),
                            createdAtMillis = o.optLong("createdAtMillis", 0L),
                            fileSizeBytes = file.length(),
                        ),
                    )
                }
            }
            valid.sortedByDescending { it.createdAtMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRecord(record: SavedStudyPdf): List<SavedStudyPdf> {
        if (resolveSafeFile(record.fileName) == null) return loadSavedPdfs()
        val current = loadSavedPdfs().filterNot { it.id == record.id }.toMutableList()
        current.add(0, record)
        persist(current)
        return current
    }

    fun deletePdf(id: String): List<SavedStudyPdf> {
        val current = loadSavedPdfs().toMutableList()
        val target = current.firstOrNull { it.id == id }
        if (target != null) {
            val file = resolveSafeFile(target.fileName)
            if (file != null && file.exists() && file.isFile) {
                file.delete()
            }
            current.removeAll { it.id == id }
            persist(current)
        }
        return current
    }

    fun resolveFile(record: SavedStudyPdf): File? = resolveSafeFile(record.fileName)

    private fun persist(list: List<SavedStudyPdf>) {
        val arr = JSONArray()
        list.forEach { pdf ->
            arr.put(
                JSONObject().apply {
                    put("id", pdf.id)
                    put("examId", pdf.examId)
                    put("examTitle", pdf.examTitle)
                    put("subjectName", pdf.subjectName)
                    put("fileName", pdf.fileName)
                    put("wrongCount", pdf.wrongCount)
                    put("skippedCount", pdf.skippedCount)
                    put("scorePercent", pdf.scorePercent)
                    put("createdAtMillis", pdf.createdAtMillis)
                    put("fileSizeBytes", pdf.fileSizeBytes)
                },
            )
        }
        prefs.edit().putString(KEY_SAVED_PDFS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "apex12_student_prefs"
        private const val KEY_SAVED_PDFS = "saved_study_pdfs_json"
    }
}
