package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Sections accessible inside the Vault Gallery Menu.
 */
enum class VaultSection(
    val title: String,
    val subtitle: String
) {
    GALLERY("Bóveda Segura", "Elige una categoría cifrada"),
    ACCOUNTS("Cuentas", "Accesos, contraseñas y 2FA"),
    SAT("SAT", "e.firma (.cer/.key) y Sellos Digitales"),
    IDENTITY("Documentos de Identidad", "INE, pasaporte, CURP, actas y licencias"),
    PROPERTY("Propiedades y Contratos", "Escrituras, contratos, facturas y pólizas")
}

/**
 * Dedicated SAT sub-accounts (empty encrypted profile containers — zero credentials in source code).
 */
enum class SatSubAccount(
    val docId: String,
    val displayName: String,
    val subtitle: String
) {
    MARLEN(
        docId = "sat_marlen",
        displayName = "Marlen",
        subtitle = "e.firma (FIEL) y Certificados de Sellos Digitales"
    ),
    JOSUE(
        docId = "sat_josue",
        displayName = "Josué",
        subtitle = "e.firma (FIEL) y Certificados de Sellos Digitales"
    );

    companion object {
        fun fromDocId(id: String): SatSubAccount? = entries.find { it.docId == id }
    }
}

/**
 * Non-sensitive bucket enum for Firestore `vault_items` documents.
 */
enum class VaultItemBucket(val id: String) {
    SAT("SAT"),
    IDENTITY("IDENTITY"),
    PROPERTY("PROPERTY");

    companion object {
        fun fromId(raw: String?): VaultItemBucket {
            return entries.find { it.id.equals(raw, ignoreCase = true) } ?: IDENTITY
        }
    }
}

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
 * Encrypted vault item document stored at /users/{userId}/vault_items/{itemId}.
 * Holds AES-256-GCM encrypted metadata & credentials for SAT profiles, Identity Docs,
 * and Property/Contract documents.
 */
@Keep
@IgnoreExtraProperties
data class EncryptedVaultItemRecord(
    @DocumentId
    val id: String = "",
    val userId: String = "",
    val section: String = VaultItemBucket.IDENTITY.id,
    val encryptedPayloadBase64: String = "",
    val ivBase64: String = "",
    val aadVersion: Long = 1L,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
)

/**
 * Encrypted binary file chunk stored at /users/{userId}/vault_files/{fileId}_{chunkIndex}.
 * Allows storing encrypted .cer, .key, PDF, and image files up to 5 MB with per-chunk AES-256-GCM.
 */
@Keep
@IgnoreExtraProperties
data class EncryptedVaultFileChunkRecord(
    @DocumentId
    val id: String = "",
    val userId: String = "",
    val fileId: String = "",
    val chunkIndex: Long = 0L,
    val totalChunks: Long = 1L,
    val encryptedChunkBase64: String = "",
    val ivBase64: String = "",
    val aadVersion: Long = 1L,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
)

/**
 * Reference to an encrypted binary file stored across chunks in `vault_files`.
 * Lives ONLY inside encrypted JSON payloads — never stored in plaintext in Firestore.
 */
data class VaultFileRef(
    val fileId: String = "",
    val fileName: String = "",
    val mimeType: String = "application/octet-stream",
    val sizeBytes: Long = 0L,
    val totalChunks: Int = 1,
    val uploadedAtMillis: Long = 0L
)

/**
 * Decrypted in-memory representation of a single vault account.
 * Password is redacted in [toString] so it can never leak into logs.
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
 * Decrypted in-memory SAT sub-account profile (Marlen or Josué).
 * Holds encrypted references to e.firma (.cer/.key) & CSD (.cer/.key) plus private passwords.
 * All secrets are redacted in [toString].
 */
data class DecryptedSatProfile(
    val profileId: String,
    val ownerName: String,
    val rfc: String = "",
    val portalPassword: String = "",
    val fielCerFile: VaultFileRef? = null,
    val fielKeyFile: VaultFileRef? = null,
    val fielPassword: String = "",
    val csdCerFile: VaultFileRef? = null,
    val csdKeyFile: VaultFileRef? = null,
    val csdPassword: String = "",
    val extraFiles: List<VaultFileRef> = emptyList(),
    val notes: String = "",
    val updatedAtMillis: Long = 0L
) {
    val hasFielComplete: Boolean
        get() = fielCerFile != null && fielKeyFile != null && fielPassword.isNotBlank()

    val hasCsdComplete: Boolean
        get() = csdCerFile != null && csdKeyFile != null && csdPassword.isNotBlank()

    val totalStoredFiles: Int
        get() = listOfNotNull(fielCerFile, fielKeyFile, csdCerFile, csdKeyFile).size + extraFiles.size

    override fun toString(): String {
        return "DecryptedSatProfile(profileId='$profileId', ownerName='$ownerName', files=$totalStoredFiles, passwords='***')"
    }
}

/**
 * Decrypted in-memory Identity Document or Property/Contract Document.
 * Exists ONLY in volatile RAM while the vault is unlocked.
 */
data class DecryptedVaultDocument(
    val id: String = "",
    val bucket: VaultItemBucket = VaultItemBucket.IDENTITY,
    val title: String = "",
    val category: String = "",
    val holderOrSubject: String = "",
    val documentNumber: String = "",
    val expirationDate: String = "",
    val notes: String = "",
    val attachedFile: VaultFileRef? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    override fun toString(): String {
        return "DecryptedVaultDocument(id='$id', bucket=$bucket, title='$title', number='***')"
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
