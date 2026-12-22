package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.UUID

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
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
            .commit()
        Log.d(TAG, "App Check debug secret configured successfully from Intent.")
        true
    } catch (e: Exception) {
        Log.e(TAG, "Failed to persist App Check debug secret from Intent", e)
        false
    }
}

/**
 * Returns the persistent Debug App Check UUID used by DebugAppCheckProvider on this device
 * (only in BuildConfig.DEBUG builds). Allows registering a physical test device in
 * Firebase Console -> App Check -> Apps -> Manage debug tokens without needing USB Logcat.
 */
fun getLocalDebugAppCheckToken(context: Context): String? {
    if (!BuildConfig.DEBUG) return null
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        val existing = prefs.getString(DEBUG_SECRET_KEY, null)?.trim()
        if (!existing.isNullOrEmpty()) {
            existing
        } else {
            val generated = UUID.randomUUID().toString()
            prefs.edit()
                .putString(DEBUG_SECRET_KEY, generated)
                .commit()
            generated
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to read local App Check debug secret", e)
        null
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        // 1. Ensure FirebaseApp is initialized
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            // 2. Debug: Read debug token from Intent extra (emulator/harness) or preserve/create
            // a stable per-device debug secret for physical test devices.
            val fromIntent = persistAppCheckDebugTokenFromIntent(context, intent)
            if (!fromIntent) {
                val localToken = getLocalDebugAppCheckToken(context)
                Log.w(
                    TAG,
                    "No debug token in Intent extra. Using persistent local Debug App Check token: $localToken"
                )
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            activeAppCheckDiagnosticMode = if (fromIntent) {
                "Debug (token por Intent)"
            } else {
                "Debug (teléfono físico)"
            }
            Log.d(TAG, "DebugAppCheckProviderFactory installed ($activeAppCheckDiagnosticMode).")
        } else {
            // 3. Release: Look up recaptcha_site_key safely without throwing Resources.NotFoundException
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    activeAppCheckDiagnosticMode = "Release (reCAPTCHA)"
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    activeAppCheckDiagnosticMode = "Release (sin recaptcha_site_key)"
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                activeAppCheckDiagnosticMode = "Release (sin recaptcha_site_key)"
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        activeAppCheckDiagnosticMode = "Error init: ${e.javaClass.simpleName}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
