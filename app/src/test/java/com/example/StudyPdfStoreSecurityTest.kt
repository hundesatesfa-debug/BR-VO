package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.SavedStudyPdf
import com.example.data.StudyPdfStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudyPdfStoreSecurityTest {

    private lateinit var store: StudyPdfStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("apex12_student_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        store = StudyPdfStore(context)
        store.pdfDir.listFiles()?.forEach { it.delete() }
    }

    @Test
    fun `resolveSafeFile rejects traversal separators null bytes and oversized names`() {
        val maliciousNames = listOf(
            "",
            "   ",
            "../apex12_student_prefs.xml",
            "../../secrets.xml",
            "/etc/passwd",
            "sub/review.pdf",
            "sub\\review.pdf",
            "review..pdf",
            "review\u0000.pdf",
            "a".repeat(161) + ".pdf",
        )
        maliciousNames.forEach { bad ->
            assertNull("Expected null for unsafe filename: $bad", store.resolveSafeFile(bad))
        }
    }

    @Test
    fun `save load resolve and delete valid pdf stays strictly inside pdfDir`() {
        val validName = "physics_exam_1_review.pdf"
        val file = store.resolveSafeFile(validName)
        assertNotNull(file)
        file!!.writeBytes(byteArrayOf(0x25, 0x50, 0x44, 0x46))
        assertTrue(file.canonicalPath.startsWith(store.pdfDir.canonicalPath + File.separator))

        val record = SavedStudyPdf(
            id = "pdf_1",
            examId = "physics_exam_1",
            examTitle = "Physics Exam 1",
            subjectName = "Physics",
            fileName = validName,
            wrongCount = 4,
            skippedCount = 1,
            scorePercent = 82,
            createdAtMillis = 1700000000000L,
            fileSizeBytes = 4L,
        )

        val saved = store.saveRecord(record)
        assertEquals(1, saved.size)
        assertEquals(validName, saved.first().fileName)
        assertEquals(file.canonicalPath, store.resolveFile(record)?.canonicalPath)

        val afterDelete = store.deletePdf("pdf_1")
        assertTrue(afterDelete.isEmpty())
        assertFalse(file.exists())
    }

    @Test
    fun `saveRecord ignores path traversal filename`() {
        val record = SavedStudyPdf(
            id = "bad_pdf",
            examId = "physics_exam_1",
            examTitle = "Evil",
            subjectName = "Physics",
            fileName = "../escape.pdf",
            wrongCount = 1,
            skippedCount = 0,
            scorePercent = 50,
            createdAtMillis = 1700000000000L,
            fileSizeBytes = 10L,
        )
        val result = store.saveRecord(record)
        assertTrue(result.isEmpty())
    }
}
