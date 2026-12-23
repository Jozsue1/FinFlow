package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Supported two-factor authentication (2FA) authenticator apps for vault accounts.
 */
enum class TwoFactorProvider(
    val id: String,
    val displayName: String,
    val shortLabel: String
) {
    NONE(id = "NONE", displayName = "Sin 2FA", shortLabel = "Sin 2FA"),
    GOOGLE_AUTHENTICATOR(
        id = "GOOGLE_AUTHENTICATOR",
        displayName = "Google Authenticator",
        shortLabel = "Google Auth"
    ),
    AUTHY(
        id = "AUTHY",
        displayName = "Authy",
        shortLabel = "Authy"
    );

    companion object {
        fun fromId(raw: String?): TwoFactorProvider {
            return entries.find { it.id.equals(raw, ignoreCase = true) } ?: NONE
        }
    }
}

/**
 * Zero-knowledge master configuration stored at /users/{userId}/vault_config/master.
 * Contains ONLY cryptographic parameters and AES-256-GCM wrapped blobs — never plaintext keys.
 */
@Keep
@IgnoreExtraProperties
data class VaultMasterConfig(
    @DocumentId
    val id: String = "master",
    val userId: String = "",
    val kdfSaltBase64: String = "",
    val kdfIterations: Long = 210_000L,
    val verifierCiphertextBase64: String = "",
    val verifierIvBase64: String = "",
    val wrappedVaultKeyBase64: String = "",
    val wrappedVaultKeyIvBase64: String = "",
    val schemaVersion: Long = 1L,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
)

/**
 * Encrypted credential document stored at /users/{userId}/vault_accounts/{accountId}.
 * All fields (name, URL, username, email, password, 2FA provider & email) are encrypted
 * client-side with AES-256-GCM + AAD binding before reaching Firestore.
 */
@Keep
@IgnoreExtraProperties
data class EncryptedVaultAccountRecord(
    @DocumentId
    val id: String = "",
    val userId: String = "",
    val encryptedPayloadBase64: String = "",
    val ivBase64: String = "",
    val aadVersion: Long = 1L,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
)

/**
 * Decrypted in-memory representation of a single vault account.
 * Exists ONLY in volatile RAM while the vault is explicitly unlocked.
 * Password is redacted in [toString] so it can never leak into crash logs or debug output.
 */
data class DecryptedVaultAccount(
    val id: String = "",
    val name: String = "",
    val url: String = "",
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val hasTwoFactor: Boolean = false,
    val twoFactorProvider: TwoFactorProvider = TwoFactorProvider.NONE,
    val twoFactorEmail: String = "",
    val notes: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    override fun toString(): String {
        return "DecryptedVaultAccount(id='$id', name='$name', email='$email', hasTwoFactor=$hasTwoFactor, password='***')"
    }
}

/**
 * Password strength & entropy calculation result.
 */
enum class PasswordStrengthLevel(val label: String) {
    WEAK("Débil"),
    FAIR("Aceptable"),
    STRONG("Fuerte"),
    FORTRESS("Grado Militar")
}

data class PasswordStrengthAnalysis(
    val entropyBits: Double,
    val level: PasswordStrengthLevel,
    val scoreFraction: Float,
    val crackResistanceSummary: String
)
