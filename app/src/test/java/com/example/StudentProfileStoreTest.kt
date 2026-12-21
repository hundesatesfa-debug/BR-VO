package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalAttemptResult
import com.example.data.StreamType
import com.example.data.StudentProfile
import com.example.data.StudentProfileStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudentProfileStoreTest {

    private lateinit var store: StudentProfileStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("apex12_student_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        store = StudentProfileStore(context)
    }

    @Test
    fun `profile save load grade clamping and clear work reliably`() {
        assertNull(store.loadProfile())
        store.saveProfile(
            StudentProfile(
                fullName = "  Abebe Kebede  ",
                phoneNumber = "0911223344",
                stream = StreamType.NATURAL,
                grade = 15,
            ),
        )
        val loaded = store.loadProfile()
        assertNotNull(loaded)
        assertEquals("Abebe Kebede", loaded!!.fullName)
        assertEquals(12, loaded.grade)

        store.saveProfile(loaded.copy(grade = 3, stream = StreamType.SOCIAL))
        assertEquals(9, store.loadProfile()!!.grade)
        assertEquals(StreamType.SOCIAL, store.loadProfile()!!.stream)

        store.clearProfile()
        assertNull(store.loadProfile())
    }

    @Test
    fun `attempt arithmetic is clamped and progress updates monotonically`() {
        store.saveAttemptAndProgress(
            LocalAttemptResult(
                examId = "bio_part_1",
                examTitle = "Biology Part 1",
                totalQuestions = 10,
                scoredQuestions = 10,
                correctCount = 8,
                wrongCount = 99,
                skippedCount = 50,
                durationSeconds = 300,
                selectedAnswers = emptyMap(),
            ),
        )
        val firstAttempt = store.loadAttempts().first()
        assertEquals(8L, firstAttempt.score)
        assertEquals(8L, firstAttempt.correctCount)
        assertEquals(2L, firstAttempt.wrongCount)
        assertEquals(0L, firstAttempt.skippedCount)
        assertEquals("biology", firstAttempt.subjectId)

        val firstProgress = store.loadProgress()["bio_part_1"]!!
        assertEquals(8L, firstProgress.bestScore)
        assertEquals(80L, firstProgress.bestPercent)
        assertEquals(1L, firstProgress.attemptsCount)

        // Lower retry must NOT decrease bestScore or bestPercent, but increments attemptsCount
        store.saveAttemptAndProgress(
            LocalAttemptResult(
                examId = "bio_part_1",
                examTitle = "Biology Part 1",
                totalQuestions = 20,
                scoredQuestions = 20,
                correctCount = 5,
                wrongCount = 15,
                skippedCount = 0,
                durationSeconds = 200,
                selectedAnswers = emptyMap(),
            ),
        )
        val updatedProgress = store.loadProgress()["bio_part_1"]!!
        assertEquals(8L, updatedProgress.bestScore)
        assertEquals(10L, updatedProgress.totalQuestions)
        assertEquals(80L, updatedProgress.bestPercent)
        assertEquals(5L, updatedProgress.lastScore)
        assertEquals(2L, updatedProgress.attemptsCount)
    }

    @Test
    fun `pending sync queue supports enqueue remove and enforces max cap`() {
        val ids = (1..30).map { i ->
            store.enqueuePendingSync(
                LocalAttemptResult(
                    examId = "physics_exam_1",
                    examTitle = "Attempt $i",
                    totalQuestions = 10,
                    scoredQuestions = 10,
                    correctCount = i % 10,
                    wrongCount = 10 - (i % 10),
                    skippedCount = 0,
                    durationSeconds = 60,
                    selectedAnswers = emptyMap(),
                ),
            )
        }
        val queued = store.loadPendingSync()
        assertEquals(StudentProfileStore.MAX_PENDING_SYNC, queued.size)
        assertEquals("Attempt 6", queued.first().result.examTitle)
        assertEquals("Attempt 30", queued.last().result.examTitle)

        store.removePendingSync(ids.last())
        assertEquals(StudentProfileStore.MAX_PENDING_SYNC - 1, store.loadPendingSync().size)
        assertTrue(store.loadPendingSync().none { it.id == ids.last() })
    }
}
