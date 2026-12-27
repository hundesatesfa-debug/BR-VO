package com.example

import com.example.ai.AppCheckProviderStrategy
import com.example.ai.resolveAppCheckStrategy
import org.junit.Assert.assertEquals
import org.junit.Test

class AppCheckStrategyTest {

    @Test
    fun `release builds always use recaptcha provider`() {
        assertEquals(
            AppCheckProviderStrategy.RECAPTCHA_PROVIDER,
            resolveAppCheckStrategy(
                isDebugBuild = false,
                intentDebugToken = "token-should-be-ignored",
                savedDebugToken = "saved-should-be-ignored",
                hasRecaptchaSiteKey = true,
            ),
        )
    }

    @Test
    fun `debug builds use debug provider when intent or persisted token exists`() {
        assertEquals(
            AppCheckProviderStrategy.DEBUG_PROVIDER,
            resolveAppCheckStrategy(
                isDebugBuild = true,
                intentDebugToken = "ai-studio-token",
                savedDebugToken = null,
                hasRecaptchaSiteKey = true,
            ),
        )
        assertEquals(
            AppCheckProviderStrategy.DEBUG_PROVIDER,
            resolveAppCheckStrategy(
                isDebugBuild = true,
                intentDebugToken = null,
                savedDebugToken = "persisted-ai-studio-token",
                hasRecaptchaSiteKey = true,
            ),
        )
    }

    @Test
    fun `shared debug build without debug token falls back to recaptcha when site key exists`() {
        assertEquals(
            AppCheckProviderStrategy.RECAPTCHA_PROVIDER,
            resolveAppCheckStrategy(
                isDebugBuild = true,
                intentDebugToken = null,
                savedDebugToken = null,
                hasRecaptchaSiteKey = true,
            ),
        )
        assertEquals(
            AppCheckProviderStrategy.RECAPTCHA_PROVIDER,
            resolveAppCheckStrategy(
                isDebugBuild = true,
                intentDebugToken = "",
                savedDebugToken = "",
                hasRecaptchaSiteKey = true,
            ),
        )
    }

    @Test
    fun `debug build without token and without site key falls back to debug provider`() {
        assertEquals(
            AppCheckProviderStrategy.DEBUG_PROVIDER,
            resolveAppCheckStrategy(
                isDebugBuild = true,
                intentDebugToken = null,
                savedDebugToken = null,
                hasRecaptchaSiteKey = false,
            ),
        )
    }
}
