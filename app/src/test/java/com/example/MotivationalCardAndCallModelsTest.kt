package com.example

import com.example.calls.CallMode
import com.example.calls.CallSubject
import com.example.calls.RoomCodeGenerator
import com.example.calls.StudyRoomRecord
import com.example.data.ExamAttemptRecord
import com.example.data.LocalAttemptResult
import com.example.share.MotivationTier
import com.example.share.MotivationalCardData
import com.example.share.MotivationalCardTheme
import com.example.share.formatCardDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotivationalCardAndCallModelsTest {

    @Test
    fun `motivation tier thresholds match expected bands`() {
        assertEquals(MotivationTier.CHAMPION, MotivationTier.forPercent(100))
        assertEquals(MotivationTier.CHAMPION, MotivationTier.forPercent(85))
        assertEquals(MotivationTier.MOMENTUM, MotivationTier.forPercent(84))
        assertEquals(MotivationTier.MOMENTUM, MotivationTier.forPercent(70))
        assertEquals(MotivationTier.GROWING, MotivationTier.forPercent(69))
        assertEquals(MotivationTier.GROWING, MotivationTier.forPercent(50))
        assertEquals(MotivationTier.RESILIENCE, MotivationTier.forPercent(49))
        assertEquals(MotivationTier.RESILIENCE, MotivationTier.forPercent(0))

        MotivationTier.entries.forEach { tier ->
            assertTrue("Tier $tier should have badge text", tier.badgeText.isNotBlank())
            assertTrue("Tier $tier should have non-empty quotes", tier.quotes.size >= 3)
            assertTrue("Tier $tier quotes must not be blank", tier.quotes.all { it.isNotBlank() })
        }
        assertTrue(MotivationalCardTheme.entries.size >= 4)
    }

    @Test
    fun `formatCardDuration handles seconds, minutes, and hours`() {
        assertEquals("0s", formatCardDuration(-5))
        assertEquals("42s", formatCardDuration(42))
        assertEquals("1m 05s", formatCardDuration(65))
        assertEquals("25m 00s", formatCardDuration(1500))
        assertEquals("1h 05m", formatCardDuration(3900))
        assertEquals("2h 30m", formatCardDuration(9000))
    }

    @Test
    fun `fromLocalResult computes marks, percent, pace, and caption`() {
        val result = LocalAttemptResult(
            examId = "chem_2016_model",
            examTitle = "Chemistry 2016 Model",
            correctCount = 63,
            wrongCount = 5,
            skippedCount = 2,
            totalQuestions = 70,
            scoredQuestions = 70,
            durationSeconds = 2100, // 35m -> 30s/question
            selectedAnswers = emptyMap(),
        )

        val card = MotivationalCardData.fromLocalResult(
            result = result,
            subjectLabel = "Chemistry",
            studentName = "   ",
        )

        assertEquals("BR@VO Scholar", card.studentName)
        assertEquals("Chemistry", card.subjectLabel)
        assertEquals(63, card.marksEarned)
        assertEquals(70, card.totalQuestions)
        assertEquals(90, card.percent)
        assertEquals("63 / 70", card.marksSummary)
        assertEquals("35m 00s", card.formattedDuration)
        assertEquals("30s / question", card.paceLabel)
        assertEquals(MotivationTier.CHAMPION, card.tier)

        val quote = card.tier.quotes.first()
        val caption = card.shareCaption(quote)
        assertTrue(caption.contains("Chemistry 2016 Model"))
        assertTrue(caption.contains("Questions: 70"))
        assertTrue(caption.contains("35m 00s"))
        assertTrue(caption.contains("63 / 70 (90%)"))
        assertTrue(caption.contains(quote))
    }

    @Test
    fun `fromAttemptRecord maps subject and handles zero-question safety`() {
        val attempt = ExamAttemptRecord(
            id = "att_1",
            examId = "bio_2015",
            examTitle = "Biology 2015 ESSLCE",
            subjectId = "biology",
            score = 0L,
            totalQuestions = 0L,
            correctCount = 0L,
            wrongCount = 0L,
            skippedCount = 0L,
            durationSeconds = 0L,
        )

        val card = MotivationalCardData.fromAttemptRecord(attempt, studentName = "Hundesa")
        assertEquals("Hundesa", card.studentName)
        assertEquals("Biology", card.subjectLabel)
        assertEquals(0, card.percent)
        assertEquals("Timed mock", card.paceLabel)
        assertEquals(MotivationTier.RESILIENCE, card.tier)
    }

    @Test
    fun `fromAttemptRecord formats slow pace in minutes and seconds`() {
        val attempt = ExamAttemptRecord(
            id = "att_2",
            examId = "phy_2015",
            examTitle = "Physics 2015",
            subjectId = "physics",
            score = 35L,
            totalQuestions = 50L,
            correctCount = 35L,
            wrongCount = 15L,
            skippedCount = 0L,
            durationSeconds = 4500L, // 90s/q
        )

        val card = MotivationalCardData.fromAttemptRecord(attempt, studentName = "Abel")
        assertEquals(70, card.percent)
        assertEquals(MotivationTier.MOMENTUM, card.tier)
        assertEquals("1m 30s / q", card.paceLabel)
        assertEquals("1h 15m", card.formattedDuration)
    }

    @Test
    fun `RoomCodeGenerator produces clean unambiguous codes and deterministic IDs`() {
        val allowed = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toSet()
        repeat(25) {
            val code = RoomCodeGenerator.generateCode()
            assertEquals(6, code.length)
            assertTrue("Unexpected char in $code", code.all { it in allowed })
        }

        assertEquals("AB23CD", RoomCodeGenerator.normalizeCode(" ab-23 cd! "))
        assertEquals(12, RoomCodeGenerator.normalizeCode("abcdefghijklmno").length)
        assertEquals("room_ab23cd", RoomCodeGenerator.roomIdFromCode("ab-23 cd"))
    }

    @Test
    fun `shouldInitiateOffer is strictly asymmetric to avoid SDP glare`() {
        val a = "uid_alpha"
        val b = "uid_beta"
        assertTrue(RoomCodeGenerator.shouldInitiateOffer(a, b))
        assertFalse(RoomCodeGenerator.shouldInitiateOffer(b, a))
        assertNotEquals(
            RoomCodeGenerator.shouldInitiateOffer(a, b),
            RoomCodeGenerator.shouldInitiateOffer(b, a),
        )
        assertFalse(RoomCodeGenerator.shouldInitiateOffer(a, a))
    }

    @Test
    fun `formatCallDuration formats mmss and hmmss`() {
        assertEquals("00:00", RoomCodeGenerator.formatCallDuration(-3))
        assertEquals("00:09", RoomCodeGenerator.formatCallDuration(9))
        assertEquals("12:34", RoomCodeGenerator.formatCallDuration(754))
        assertEquals("1:02:05", RoomCodeGenerator.formatCallDuration(3725))
    }

    @Test
    fun `StudyRoomRecord clamps maxCount, checks isFull, and parses mode and subject`() {
        val directRoom = StudyRoomRecord(
            id = "room_abc123",
            roomCode = "ABC123",
            title = "Wave Optics Revision",
            subjectId = "physics",
            mode = "direct",
            maxParticipants = 2L,
            participantCount = 2L,
        )
        assertEquals(CallMode.DIRECT, directRoom.callMode)
        assertEquals(CallSubject.PHYSICS, directRoom.callSubject)
        assertEquals(2, directRoom.maxCount)
        assertTrue(directRoom.isFull)

        val groupRoom = StudyRoomRecord(
            id = "room_xyz789",
            roomCode = "XYZ789",
            title = "Electrochemistry Squad",
            subjectId = "unknown",
            mode = "invalid",
            maxParticipants = 20L, // clamped to 6
            participantCount = 3L,
        )
        assertEquals(CallMode.GROUP, groupRoom.callMode)
        assertEquals(CallSubject.GENERAL, groupRoom.callSubject)
        assertEquals(6, groupRoom.maxCount)
        assertFalse(groupRoom.isFull)
    }
}
