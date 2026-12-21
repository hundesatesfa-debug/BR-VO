package com.example

import com.example.data.StudentProfile
import com.example.data.StreamType
import com.example.ui.ADMIN_EMAIL
import com.example.ui.MAX_CHAT_HISTORY_ENTRIES
import com.example.ui.MAX_USER_MESSAGE_CHARS
import com.example.ui.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamViewModelSecurityTest {

    @Test
    fun `isAdmin requires signed in state verified email and exact admin address`() {
        val unauthenticated = MainUiState(
            userId = null,
            userEmail = ADMIN_EMAIL,
            userEmailVerified = true,
        )
        assertFalse(unauthenticated.isAdmin)

        val unverifiedAdmin = MainUiState(
            userId = "uid_spoof",
            userEmail = ADMIN_EMAIL,
            userEmailVerified = false,
        )
        assertFalse(unverifiedAdmin.isAdmin)

        val nonAdminVerified = MainUiState(
            userId = "uid_student",
            userEmail = "student@example.com",
            userEmailVerified = true,
        )
        assertFalse(nonAdminVerified.isAdmin)

        val verifiedAdmin = MainUiState(
            userId = "uid_admin",
            userEmail = ADMIN_EMAIL.uppercase(),
            userEmailVerified = true,
        )
        assertTrue(verifiedAdmin.isAdmin)
    }

    @Test
    fun `isUnlocked activates for local registration or google sign in only`() {
        assertFalse(MainUiState().isUnlocked)
        assertTrue(
            MainUiState(
                localProfile = StudentProfile("Test Student", "0911223344", StreamType.NATURAL, 12),
            ).isUnlocked,
        )
        assertTrue(MainUiState(userId = "uid_google").isUnlocked)
    }

    @Test
    fun `ai tutor input and history bounds remain safe`() {
        assertEquals(1500, MAX_USER_MESSAGE_CHARS)
        assertEquals(16, MAX_CHAT_HISTORY_ENTRIES)
    }
}
