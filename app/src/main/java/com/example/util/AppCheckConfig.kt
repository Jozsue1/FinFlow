package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val DEBUG_TOKEN_FROM_INTENT_KEY = "com.example.appcheck.DEBUG_SECRET_FROM_INTENT"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
var activeAppCheckDiagnosticMode: String = "sin inicializar"
    private set

fun persistAppCheckDebugTokenFromIntent(context: Context, intent: Intent?): Boolean {
    if (!BuildConfig.DEBUG) return false
    val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
    if (debugToken.isNullOrEmpty()) return false
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        // CRITICAL: MUST use commit() instead of apply() so the secret is written
        // synchronously before DebugAppCheckProviderFactory reads it.
        prefs.edit()
            .putString(DEBUG_SECRET_KEY, debugToken)
            .putBoolean(DEBUG_TOKEN_FROM_INTENT_KEY, true)
            .commit()
        Log.d(TAG, "App Check debug secret configured successfully from Intent.")
        true
    } catch (e: Exception) {
        Log.e(TAG, "Failed to persist App Check debug secret from Intent", e)
        false
    }
}

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
    if (resId == 0) return null
    return context.getString(resId).takeIf { it.isNotBlank() }
}

private fun hasPersistedIntentDebugToken(context: Context): Boolean {
    return try {
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        val fromIntent = prefs.getBoolean(DEBUG_TOKEN_FROM_INTENT_KEY, false)
        val secret = prefs.getString(DEBUG_SECRET_KEY, null)
        fromIntent && !secret.isNullOrBlank()
    } catch (_: Exception) {
        false
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        // 1. Ensure FirebaseApp is initialized
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            val receivedIntentToken = persistAppCheckDebugTokenFromIntent(context, intent)
            val hasStoredIntentToken = receivedIntentToken || hasPersistedIntentDebugToken(context)

            if (hasStoredIntentToken) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                activeAppCheckDiagnosticMode = if (receivedIntentToken) {
                    "Debug (token por Intent)"
                } else {
                    "Debug (token guardado)"
                }
                Log.d(TAG, "DebugAppCheckProviderFactory installed ($activeAppCheckDiagnosticMode).")
            } else {
                // Physical device running an exported debug APK without an emulator debug token:
                // prefer real reCAPTCHA Enterprise attestation when configured so requests aren't
                // guaranteed to fail with an unregistered random UUID.
                val siteKey = resolveRecaptchaSiteKey(context)
                if (siteKey != null) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    activeAppCheckDiagnosticMode = "Debug sin token -> reCAPTCHA"
                    Log.w(TAG, "No debug token in Intent; installed RecaptchaAppCheckProviderFactory fallback.")
                } else {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    activeAppCheckDiagnosticMode = "Debug (sin token registrado)"
                    Log.w(TAG, "No debug token or recaptcha_site_key found; installed DebugAppCheckProviderFactory.")
                }
            }
        } else {
            // 3. Release: Look up recaptcha_site_key safely without throwing Resources.NotFoundException
            val siteKey = resolveRecaptchaSiteKey(context)
            if (siteKey != null) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                activeAppCheckDiagnosticMode = "Release (reCAPTCHA)"
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                activeAppCheckDiagnosticMode = "Release (sin recaptcha_site_key)"
                Log.e(TAG, "recaptcha_site_key string resource not found or blank.")
            }
        }
    } catch (e: Exception) {
        activeAppCheckDiagnosticMode = "Error init: ${e.javaClass.simpleName}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
