package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ExamAssetLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExamAssetsIntegrityTest {

    @Test
    fun `all bundled exam packs load cleanly and conform to firestore rules schema`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val physics = ExamAssetLoader.loadPhysicsExams(context)
        val biology = ExamAssetLoader.loadBiologyExams(context)
        val chemistry = ExamAssetLoader.loadChemistryExams(context)
        val geography = ExamAssetLoader.loadGeographyExams(context)
        val economics = ExamAssetLoader.loadEconomicsExams(context)
        val history = ExamAssetLoader.loadHistoryExams(context)

        assertEquals(15, physics.size)
        assertEquals(648, physics.sumOf { it.questions.size })

        assertEquals(14, biology.size)
        assertEquals(1356, biology.sumOf { it.questions.size })

        assertEquals(1, chemistry.size)
        assertEquals("chem_2016_model", chemistry.first().id)
        assertEquals("2016 Model", chemistry.first().title)
        assertEquals(70, chemistry.sumOf { it.questions.size })
        assertTrue(chemistry.first().questions.all { it.correctAnswer in setOf("A", "B", "C", "D") })

        assertEquals(10, geography.size)
        assertEquals(600, geography.sumOf { it.questions.size })

        assertEquals(8, economics.size)
        assertEquals(453, economics.sumOf { it.questions.size })
        assertEquals(
            listOf(111, 40, 54, 96, 32, 35, 36, 49),
            economics.map { it.questions.size },
        )
        assertTrue(economics.flatMap { it.questions }.all { it.correctAnswer in setOf("A", "B", "C", "D", "E") })

        assertEquals(1, history.size)
        assertEquals("hist_2019_model", history.first().id)
        assertEquals(100, history.sumOf { it.questions.size })
        assertTrue(history.first().questions.all { it.correctAnswer in setOf("A", "B", "C", "D") })

        val all = physics + biology + chemistry + geography + economics + history
        assertEquals(49, all.size)
        assertEquals(3227, all.sumOf { it.questions.size })

        val validSubjects = setOf("physics", "biology", "chemistry", "geography", "economics", "history")
        val validAnswers = setOf("A", "B", "C", "D", "E", "F", "G", "H", "-")
        val idPattern = Regex("^[a-zA-Z0-9_-]{1,64}$")

        all.forEach { exam ->
            assertTrue("Invalid examId: ${exam.id}", idPattern.matches(exam.id))
            assertTrue("Invalid subjectId: ${exam.subjectId} on ${exam.id}", exam.subjectId in validSubjects)
            assertTrue("Invalid question count on ${exam.id}: ${exam.questions.size}", exam.questions.size in 1..200)
            exam.questions.forEach { q ->
                assertTrue("Invalid q.number on ${exam.id}: ${q.number}", q.number in 1..200)
                val ans = q.correctAnswer.trim().uppercase()
                assertTrue(
                    "Invalid answer '$ans' on ${exam.id} q${q.number}",
                    ans.isEmpty() || ans in validAnswers,
                )
            }
        }
    }
}
