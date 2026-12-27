package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

internal enum class AppCheckProviderStrategy {
    DEBUG_PROVIDER,
    RECAPTCHA_PROVIDER,
}

internal fun resolveAppCheckStrategy(
    isDebugBuild: Boolean,
    intentDebugToken: String?,
    savedDebugToken: String?,
    hasRecaptchaSiteKey: Boolean,
): AppCheckProviderStrategy {
    if (!isDebugBuild) {
        return AppCheckProviderStrategy.RECAPTCHA_PROVIDER
    }
    if (!intentDebugToken.isNullOrEmpty() || !savedDebugToken.isNullOrEmpty()) {
        return AppCheckProviderStrategy.DEBUG_PROVIDER
    }
    return if (hasRecaptchaSiteKey) {
        AppCheckProviderStrategy.RECAPTCHA_PROVIDER
    } else {
        AppCheckProviderStrategy.DEBUG_PROVIDER
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val siteKey = readRecaptchaSiteKey(context)
        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE,
            )
            val intentToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!intentToken.isNullOrEmpty()) {
                // Must use synchronous commit() so the debug token is persisted before
                // DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, intentToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            val savedToken = prefs.getString(DEBUG_SECRET_KEY, null)
            val strategy = resolveAppCheckStrategy(
                isDebugBuild = true,
                intentDebugToken = intentToken,
                savedDebugToken = savedToken,
                hasRecaptchaSiteKey = !siteKey.isNullOrBlank(),
            )
            if (strategy == AppCheckProviderStrategy.RECAPTCHA_PROVIDER && siteKey != null) {
                val installed = installRecaptchaAppCheck(siteKey)
                if (!installed) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance(),
                    )
                    Log.d(TAG, "Fallback DebugAppCheckProviderFactory installed.")
                }
            } else {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance(),
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }
        } else {
            if (!siteKey.isNullOrBlank()) {
                installRecaptchaAppCheck(siteKey)
            } else {
                Log.e(TAG, "recaptcha_site_key string resource missing or blank.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun readRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName,
    )
    if (resId == 0) return null
    return context.getString(resId).trim().takeIf { it.isNotEmpty() }
}

private fun installRecaptchaAppCheck(siteKey: String): Boolean {
    return try {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            RecaptchaAppCheckProviderFactory.getInstance(siteKey),
        )
        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
        true
    } catch (e: Exception) {
        Log.e(TAG, "Failed to install RecaptchaAppCheckProviderFactory", e)
        false
    }
}
