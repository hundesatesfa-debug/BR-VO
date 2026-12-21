package com.example

import com.example.data.AnalyticsEngine
import com.example.data.ExamAttemptRecord
import com.example.data.ExamPart
import com.example.data.StudentProfileRecord
import com.example.data.StudentReportRecord
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnalyticsEngineTest {

    private fun part(id: String, title: String, subjectId: String, partNum: Int, subtitle: String) = ExamPart(
        id = id,
        partNumber = partNum,
        title = title,
        topicSubtitle = subtitle,
        durationMinutes = 60,
        pageRange = "p. 1–10",
        isFree = partNum == 1,
        hasOfficialKey = true,
        questions = emptyList(),
        subjectId = subjectId,
    )

    private fun attempt(
        id: String,
        uid: String,
        examId: String,
        subjectId: String,
        score: Long,
        total: Long,
        epochSeconds: Long,
        durationSeconds: Long = 1200L,
    ) = ExamAttemptRecord(
        id = id,
        userId = uid,
        examId = examId,
        examTitle = examId,
        subjectId = subjectId,
        score = score,
        totalQuestions = total,
        correctCount = score,
        wrongCount = total - score,
        skippedCount = 0L,
        durationSeconds = durationSeconds,
        completedAt = Timestamp(Date(epochSeconds * 1000L)),
        updatedAt = Timestamp(Date(epochSeconds * 1000L)),
    )

    private fun student(uid: String, name: String, grade: Long = 12L, stream: String = "natural") =
        StudentProfileRecord(
            id = uid,
            userId = uid,
            fullName = name,
            phoneNumber = "0911000000",
            stream = stream,
            grade = grade,
        )

    @Test
    fun emptyCohortReturnsZeroedSummary() {
        val result = AnalyticsEngine.computeCohortAnalytics(
            students = listOf(student("u1", "Abebe")),
            attemptsByUser = emptyMap(),
            examCatalog = emptyList(),
        )
        assertTrue(result.rankedStudents.isEmpty())
        assertEquals(0, result.cohortAveragePercent)
        assertEquals(0, result.cohortAverageImprovement)
        assertEquals(0, result.totalAttempts)
        assertEquals(0, result.totalRetakes)
    }

    @Test
    fun multiAttemptOrderingAndImprovementDeltaAreCalculatedCorrectly() {
        val catalog = listOf(
            part("physics_exam_1", "Physics Part 1", "physics", 1, "Fluid Dynamics, Bernoulli & Buoyancy"),
        )
        // Intentionally supply attempts out of chronological order
        val attempts = listOf(
            attempt("a2", "u1", "physics_exam_1", "physics", 40, 50, epochSeconds = 2000L), // 80%
            attempt("a1", "u1", "physics_exam_1", "physics", 25, 50, epochSeconds = 1000L), // 50%
            attempt("a3", "u1", "physics_exam_1", "physics", 45, 50, epochSeconds = 3000L), // 90%
        )
        val result = AnalyticsEngine.computeCohortAnalytics(
            students = listOf(student("u1", "Selam")),
            attemptsByUser = mapOf("u1" to attempts),
            examCatalog = catalog,
        )
        val detail = result.rankedStudents.single()
        assertEquals(3, detail.totalAttempts)
        assertTrue(detail.hasRetakes)
        assertEquals(40, detail.overallImprovementDelta) // 90 - 50
        assertEquals(73, detail.overallAveragePercent) // avg(50, 80, 90) = 73.33 -> 73
        val timeline = detail.examTimelines.single()
        assertEquals(listOf(50, 80, 90), timeline.attempts.map { it.percent })
        assertEquals(listOf(0, 30, 10), timeline.attempts.map { it.deltaFromPrevious })
        assertEquals(50, timeline.firstPercent)
        assertEquals(90, timeline.latestPercent)
        assertEquals(90, timeline.bestPercent)
        assertEquals(1, result.cohortAverageImprovement.let { if (it == 40) 1 else 0 })
        assertEquals(2, result.totalRetakes)
    }

    @Test
    fun competitionRankingHandlesTiesOverallAndPerSubject() {
        val catalog = listOf(
            part("physics_exam_1", "Physics 1", "physics", 1, "Mechanics"),
            part("bio_part_1", "Biology 1", "biology", 1, "Q1–100 • Cell Biology & Enzymes"),
        )
        val students = listOf(
            student("u1", "Hana"),
            student("u2", "Biniyam"),
            student("u3", "Meron"),
            student("u4", "Dawit"),
        )
        val attemptsByUser = mapOf(
            "u1" to listOf(attempt("p1", "u1", "physics_exam_1", "physics", 90, 100, 100L)), // 90% -> #1
            "u2" to listOf(attempt("p2", "u2", "physics_exam_1", "physics", 80, 100, 100L)), // 80% -> #2
            "u3" to listOf(attempt("p3", "u3", "physics_exam_1", "physics", 80, 100, 100L)), // 80% -> #2
            "u4" to listOf(
                attempt("p4", "u4", "physics_exam_1", "physics", 60, 100, 100L), // Physics 60% -> #4
                attempt("b4", "u4", "bio_part_1", "biology", 70, 100, 200L),     // Bio 70% -> #1 in Bio, overall avg 65% -> #4
            ),
        )
        val result = AnalyticsEngine.computeCohortAnalytics(students, attemptsByUser, catalog)
        val byUid = result.rankedStudents.associateBy { it.userId }
        assertEquals(1, byUid["u1"]?.overallRank)
        assertEquals(2, byUid["u2"]?.overallRank)
        assertEquals(2, byUid["u3"]?.overallRank)
        assertEquals(4, byUid["u4"]?.overallRank)

        // Subject ranks
        val u4Bio = byUid["u4"]?.subjectSummaries?.first { it.subjectId == "biology" }
        val u4Phy = byUid["u4"]?.subjectSummaries?.first { it.subjectId == "physics" }
        assertEquals(1, u4Bio?.subjectRank)
        assertEquals(1, u4Bio?.totalRankedInSubject)
        assertEquals(4, u4Phy?.subjectRank)
        assertEquals(4, u4Phy?.totalRankedInSubject)
    }

    @Test
    fun studyAdviceStripsRangePrefixAndPrioritizesWeakestTopics() {
        val catalog = (1..6).map { idx ->
            part("bio_part_$idx", "Biology Part $idx", "biology", idx, "Q${(idx - 1) * 100 + 1}–${idx * 100} • Topic $idx")
        }
        val scores = listOf(35L, 52L, 68L, 77L, 84L, 95L)
        val attempts = scores.mapIndexed { idx, s ->
            attempt("a_$idx", "u1", "bio_part_${idx + 1}", "biology", s, 100L, (idx + 1) * 100L)
        }
        val detail = AnalyticsEngine.computeCohortAnalytics(
            students = listOf(student("u1", "Tigist")),
            attemptsByUser = mapOf("u1" to attempts),
            examCatalog = catalog,
        ).rankedStudents.single()

        // Top 5 weakest only, ordered ascending by percent
        assertEquals(5, detail.studyAdvice.size)
        assertEquals(listOf(35, 52, 68, 77, 84), detail.studyAdvice.map { it.currentPercent })
        assertEquals("Topic 1", detail.studyAdvice[0].topic)
        assertFalse(detail.studyAdvice[0].topic.contains("Q1"))
        assertEquals("HIGH", detail.studyAdvice[0].priorityLabel)
        assertEquals(70, detail.studyAdvice[0].targetPercent)
        assertEquals("HIGH", detail.studyAdvice[1].priorityLabel)
        assertEquals(80, detail.studyAdvice[1].targetPercent)
        assertEquals("MEDIUM", detail.studyAdvice[2].priorityLabel)
        assertEquals(88, detail.studyAdvice[2].targetPercent)
        assertEquals("MAINTAIN", detail.studyAdvice[4].priorityLabel)
        assertEquals(95, detail.studyAdvice[4].targetPercent)
    }

    @Test
    fun serializationRoundTripPreservesSubjectsTimelinesAndAdvice() {
        val catalog = listOf(
            part("geo_part_1", "Geography Part 1", "geography", 1, "Q1–60 • Ethiopian Drainage & Climate"),
        )
        val attempts = listOf(
            attempt("g1", "u1", "geo_part_1", "geography", 30, 60, 100L), // 50%
            attempt("g2", "u1", "geo_part_1", "geography", 45, 60, 200L), // 75%
        )
        val original = AnalyticsEngine.computeCohortAnalytics(
            students = listOf(student("u1", "Yonas", grade = 11L, stream = "social")),
            attemptsByUser = mapOf("u1" to attempts),
            examCatalog = catalog,
        ).rankedStudents.single()

        val json = AnalyticsEngine.serializeDetailToJson(original)
        val record = StudentReportRecord(
            id = "rel_test",
            userId = original.userId,
            releaseId = "rel_test",
            releaseTitle = "Week 1",
            overallRank = original.overallRank.toLong(),
            totalRankedStudents = original.totalRankedStudents.toLong(),
            overallAveragePercent = original.overallAveragePercent.toLong(),
            overallImprovementDelta = original.overallImprovementDelta.toLong(),
            chronologicalTrendDelta = original.chronologicalTrendDelta.toLong(),
            totalAttempts = original.totalAttempts.toLong(),
            uniqueExamsCount = original.uniqueExamsCount.toLong(),
            reportJson = json,
        )

        val restored = AnalyticsEngine.deserializeReportRecord(record)
        assertEquals(original.overallRank, restored.overallRank)
        assertEquals(original.overallAveragePercent, restored.overallAveragePercent)
        assertEquals(original.overallImprovementDelta, restored.overallImprovementDelta)
        assertEquals(1, restored.subjectSummaries.size)
        assertEquals("Geography", restored.subjectSummaries.first().subjectName)
        assertEquals(2, restored.examTimelines.first().attempts.size)
        assertEquals(listOf(50, 75), restored.examTimelines.first().attempts.map { it.percent })
        assertEquals(1, restored.studyAdvice.size)
        assertEquals("Ethiopian Drainage & Climate", restored.studyAdvice.first().topic)
        assertTrue(restored.hasRetakes)
    }
}
