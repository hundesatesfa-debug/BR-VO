package com.example

import com.example.ui.components.stripAiBoilerplate
import org.junit.Assert.assertEquals
import org.junit.Test

class RichStudyTextTest {

    @Test
    fun stripsGreetingAndSelfIntroduction() {
        val raw = "Hello! I am BR@VO AI Tutor, happy to help. Option B is correct because F = ma."
        assertEquals("Option B is correct because F = ma.", stripAiBoilerplate(raw))
    }

    @Test
    fun stripsGreetingAndHereIsHeader() {
        val raw = "Great question! Here is the explanation: F = ma."
        assertEquals("F = ma.", stripAiBoilerplate(raw))
    }

    @Test
    fun stripsAsAnAiIntroSentence() {
        val raw = "As an AI tutor, I can help you. Mitosis makes identical cells."
        assertEquals("Mitosis makes identical cells.", stripAiBoilerplate(raw))
    }

    @Test
    fun stripsAsAnAiCommaPrefixWithoutDroppingAnswer() {
        assertEquals(
            "Option B is correct.",
            stripAiBoilerplate("As an AI, Option B is correct."),
        )
        assertEquals(
            "Option B is correct. It doubles.",
            stripAiBoilerplate("As an AI, Option B is correct. It doubles."),
        )
    }

    @Test
    fun stripsHiThereAndCurlyApostropheIntro() {
        val raw = "Hi there! I’m your AI assistant. Velocity is displacement over time."
        assertEquals("Velocity is displacement over time.", stripAiBoilerplate(raw))
    }

    @Test
    fun preservesNormalEducationalSentencesStartingWithSimilarPrefixes() {
        val sentences = listOf(
            "Option B is correct because kinetic energy depends on speed squared.",
            "Higher altitude lowers atmospheric pressure.",
            "Surefire way to check units: convert km/h to m/s first.",
            "Surface area increases the reaction rate.",
            "As a result, the net force becomes zero.",
            "I'm going to explain why air resistance slows the feather.",
            "I am analyzing air flow around the wing.",
            "History shows that trade routes shaped early cities.",
        )
        for (sentence in sentences) {
            assertEquals(sentence, stripAiBoilerplate(sentence))
        }
    }

    @Test
    fun preservesStandaloneShortGreetingInsteadOfErasingEverything() {
        assertEquals("Sure.", stripAiBoilerplate("Sure."))
        assertEquals("Hello!", stripAiBoilerplate("Hello!"))
    }

    @Test
    fun stripsBlankLinesBeyondDoubleNewline() {
        val raw = "Step one.\n\n\n\nStep two."
        assertEquals("Step one.\n\nStep two.", stripAiBoilerplate(raw))
    }
}
