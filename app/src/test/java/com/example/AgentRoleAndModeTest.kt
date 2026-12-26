package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.AgentCodeGenerator
import com.example.data.AppMode
import com.example.data.StudentProfileRecord
import com.example.data.StudentProfileStore
import com.example.data.USER_ROLE_AGENT
import com.example.data.USER_ROLE_STUDENT
import com.example.ui.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AgentRoleAndModeTest {

    @Test
    fun `AgentCodeGenerator produces valid BRV codes matching Firestore rules`() {
        val codes = (1..40).map { AgentCodeGenerator.generate() }
        codes.forEach { code ->
            assertTrue("Expected BRV- prefix on $code", code.startsWith("BRV-"))
            assertEquals(10, code.length)
            assertTrue("Expected valid Firestore code for $code", AgentCodeGenerator.isValidCode(code))
        }
        assertTrue(codes.toSet().size > 35)

        assertFalse(AgentCodeGenerator.isValidCode(""))
        assertFalse(AgentCodeGenerator.isValidCode("AB"))
        assertFalse(AgentCodeGenerator.isValidCode("brv-123456"))
        assertFalse(AgentCodeGenerator.isValidCode("BRV 123456"))
        assertFalse(AgentCodeGenerator.isValidCode("BRV-123456789012345"))
    }

    @Test
    fun `StudentProfileRecord isAgent defaults false and accepts only agent role`() {
        val defaultStudent = StudentProfileRecord(userId = "u1", fullName = "Abebe")
        assertEquals(USER_ROLE_STUDENT, defaultStudent.role)
        assertFalse(defaultStudent.isAgent)

        val agentUpper = defaultStudent.copy(role = "AGENT", agentCode = "BRV-K7M2P9")
        assertTrue(agentUpper.isAgent)

        val invalidRole = defaultStudent.copy(role = "superuser")
        assertFalse(invalidRole.isAgent)
    }

    @Test
    fun `MainUiState isAgent requires signed in account with agent role`() {
        val signedOutAgent = MainUiState(userId = null, userRole = USER_ROLE_AGENT)
        assertFalse(signedOutAgent.isAgent)

        val signedInStudent = MainUiState(userId = "uid_1", userRole = USER_ROLE_STUDENT)
        assertFalse(signedInStudent.isAgent)

        val signedInAgent = MainUiState(userId = "uid_2", userRole = USER_ROLE_AGENT, agentCode = "BRV-ABC234")
        assertTrue(signedInAgent.isAgent)
    }

    @Test
    fun `AppMode fromId parses agent, student, and defaults safely`() {
        assertEquals(AppMode.AGENT, AppMode.fromId("agent"))
        assertEquals(AppMode.STUDENT, AppMode.fromId("student"))
        assertEquals(AppMode.STUDENT, AppMode.fromId(null))
        assertEquals(AppMode.STUDENT, AppMode.fromId("unknown"))
    }

    @Test
    fun `StudentProfileStore persists preferred mode and per-UID auto-open flag`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = StudentProfileStore(context)

        assertEquals(AppMode.STUDENT, store.loadPreferredMode())
        store.savePreferredMode(AppMode.AGENT)
        assertEquals(AppMode.AGENT, store.loadPreferredMode())
        store.savePreferredMode(AppMode.STUDENT)
        assertEquals(AppMode.STUDENT, store.loadPreferredMode())

        assertFalse(store.hasAutoOpenedAgentForUid("uid_a"))
        assertFalse(store.hasAutoOpenedAgentForUid("uid_b"))
        store.markAutoOpenedAgentForUid("uid_a")
        assertTrue(store.hasAutoOpenedAgentForUid("uid_a"))
        assertFalse(store.hasAutoOpenedAgentForUid("uid_b"))

        store.clearAutoOpenedAgentForUid("uid_a")
        assertFalse(store.hasAutoOpenedAgentForUid("uid_a"))
    }
}
