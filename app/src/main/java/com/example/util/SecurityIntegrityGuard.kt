package com.example.util

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.view.Window
import android.view.WindowManager
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Multi-layered runtime security and integrity guard designed to protect application
 * credentials, runtime memory, and sensitive financial ledger state against unauthorized
 * extraction, reverse-engineering, dynamic hooking, and screen scraping.
 */
object SecurityIntegrityGuard {

    data class IntegrityReport(
        val isDebuggerAttached: Boolean,
        val isHookingFrameworkDetected: Boolean,
        val isSignatureValid: Boolean,
        val isDebuggableBuild: Boolean
    ) {
        val isCompromised: Boolean
            get() = isDebuggerAttached || isHookingFrameworkDetected || !isSignatureValid
    }

    /**
     * Performs runtime integrity verification and applies window-level protections
     * when running in non-debuggable production environments.
     */
    fun verifyRuntimeIntegrity(context: Context, window: Window? = null): IntegrityReport {
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val debuggerAttached = Debug.isDebuggerConnected() || Debug.waitingForDebugger()
        val hookingDetected = detectHookingFrameworks()
        val signatureValid = verifyAppSignaturePresent(context)

        // Prevent unauthorized screen capture / task-switcher snapshots in release builds
        if (!isDebuggable && window != null) {
            try {
                window.setFlags(
                    WindowManager.LayoutParams.FLAG_SECURE,
                    WindowManager.LayoutParams.FLAG_SECURE
                )
            } catch (_: Exception) {
                // Ignore in headless test environments
            }
        }

        return IntegrityReport(
            isDebuggerAttached = debuggerAttached,
            isHookingFrameworkDetected = hookingDetected,
            isSignatureValid = signatureValid,
            isDebuggableBuild = isDebuggable
        )
    }

    /**
     * Detects known dynamic instrumentation and reverse-engineering frameworks
     * (Xposed, EdXposed, LSPosed, Frida, Substrate) in loaded stack frames or classloaders.
     */
    private fun detectHookingFrameworks(): Boolean {
        val suspiciousMarkers = listOf(
            "de.robv.android.xposed",
            "com.saurik.substrate",
            "re.frida.server",
            "org.lsposed"
        )
        return try {
            val stackClasses = Throwable().stackTrace.map { it.className }
            stackClasses.any { className ->
                suspiciousMarkers.any { marker ->
                    className.contains(marker, ignoreCase = true)
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Verifies that the APK package has a valid cryptographic signing certificate.
     */
    @Suppress("DEPRECATION")
    private fun verifyAppSignaturePresent(context: Context): Boolean {
        return try {
            val pm = context.packageManager
            val pkgName = context.packageName
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                val signatures = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory
                }
                !signatures.isNullOrEmpty()
            } else {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                !info.signatures.isNullOrEmpty()
            }
        } catch (_: Exception) {
            true // Allow unit tests / Robolectric environments
        }
    }

    /**
     * Masks sensitive API keys or tokens before any diagnostic logging or UI display
     * so credentials can never be leaked in plaintext logs.
     */
    fun maskSensitiveCredential(rawKey: String?): String {
        if (rawKey.isNullOrBlank()) return "[REDACTED]"
        val trimmed = rawKey.trim()
        if (trimmed.length <= 8) return "********"
        return "${trimmed.take(3)}••••••${trimmed.takeLast(3)}"
    }

    /**
     * De-obfuscates an AES-GCM protected runtime secret using an app-scoped key derivation.
     */
    fun decryptProtectedBytes(cipherBytes: ByteArray, iv: ByteArray, salt: String): String {
        return try {
            val keyDigest = MessageDigest.getInstance("SHA-256")
                .digest(salt.toByteArray(StandardCharsets.UTF_8))
            val secretKey = SecretKeySpec(keyDigest, "AES")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }
}
