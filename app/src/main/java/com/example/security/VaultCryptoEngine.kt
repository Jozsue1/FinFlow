package com.example.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import com.example.data.model.DecryptedSatProfile
import com.example.data.model.DecryptedVaultAccount
import com.example.data.model.DecryptedVaultDocument
import com.example.data.model.EncryptedVaultAccountRecord
import com.example.data.model.EncryptedVaultFileChunkRecord
import com.example.data.model.EncryptedVaultItemRecord
import com.example.data.model.PasswordStrengthAnalysis
import com.example.data.model.PasswordStrengthLevel
import com.example.data.model.SatSubAccount
import com.example.data.model.TwoFactorProvider
import com.example.data.model.VaultFileRef
import com.example.data.model.VaultItemBucket
import com.example.data.model.VaultMasterConfig
import com.example.ui.auth.BiometricAuthManager
import com.example.ui.auth.BiometricCapabilityStatus
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.ln

/**
 * Zero-knowledge cryptographic engine for FinFlow's Password & Account Vault.
 *
 * Security architecture:
 * - Key Derivation: PBKDF2WithHmacSHA256 (210,000 iterations, 256-bit KEK, 256-bit random salt)
 * - Symmetric Cipher: AES-256-GCM (128-bit authentication tag, fresh 96-bit SecureRandom IV per write)
 * - Authenticated Binding: GCM Additional Authenticated Data (AAD) binds every ciphertext to its
 *   exact owner UID and document ID, preventing cross-record or cross-account ciphertext substitution.
 * - Envelope Encryption: A random 256-bit Data Encryption Key (DEK) encrypts all vault records and is
 *   wrapped by the Master Key's KEK (and optionally by Android Keystore for biometric unlock).
 */
object VaultCryptoEngine {
    const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val DEFAULT_KDF_ITERATIONS = 210_000
    const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
    const val GCM_TAG_LENGTH_BITS = 128
    const val GCM_IV_LENGTH_BYTES = 12
    const val SALT_LENGTH_BYTES = 32
    const val DEK_LENGTH_BYTES = 32
    const val SCHEMA_VERSION = 1L
    const val AAD_VERSION = 1L

    private const val VERIFIER_PREFIX = "FINFLOW_VAULT_VERIFIED_V1:"
    private val secureRandom = SecureRandom()

    data class MasterVaultSetupResult(
        val config: VaultMasterConfig,
        val rawDek: ByteArray
    )

    private fun masterAad(userId: String, purpose: String): ByteArray {
        return "finflow:vault:$userId:$purpose:v$SCHEMA_VERSION".toByteArray(StandardCharsets.UTF_8)
    }

    private fun accountAad(userId: String, accountId: String, version: Long): ByteArray {
        return "finflow:vault:$userId:acc:$accountId:v$version".toByteArray(StandardCharsets.UTF_8)
    }

    private fun randomBytes(length: Int): ByteArray {
        return ByteArray(length).also { secureRandom.nextBytes(it) }
    }

    private fun encodeB64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decodeB64(encoded: String): ByteArray = Base64.decode(encoded, Base64.NO_WRAP)

    private fun deriveKek(masterKeyChars: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(masterKeyChars, salt, iterations, 256)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun aesGcmEncrypt(
        keyBytes: ByteArray,
        plaintext: ByteArray,
        aad: ByteArray
    ): Pair<ByteArray, ByteArray> {
        val iv = randomBytes(GCM_IV_LENGTH_BYTES)
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        val keySpec = SecretKeySpec(keyBytes, "AES")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plaintext)
        return ciphertext to iv
    }

    private fun aesGcmDecrypt(
        keyBytes: ByteArray,
        ciphertext: ByteArray,
        iv: ByteArray,
        aad: ByteArray
    ): ByteArray {
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        val keySpec = SecretKeySpec(keyBytes, "AES")
        cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(ciphertext)
    }

    /**
     * Initializes a brand-new zero-knowledge master vault for [userId].
     * Returns the Firestore-ready [VaultMasterConfig] AND the in-memory 256-bit DEK.
     * Caller is responsible for zeroing [masterKeyChars] after calling.
     */
    fun createMasterVaultSetup(userId: String, masterKeyChars: CharArray): MasterVaultSetupResult {
        val dek = randomBytes(DEK_LENGTH_BYTES)
        val config = wrapDekWithMasterKey(userId = userId, masterKeyChars = masterKeyChars, existingDek = dek)
        return MasterVaultSetupResult(config = config, rawDek = dek)
    }

    /**
     * Wraps an existing 256-bit DEK under a (new) Master Key with fresh salt & IVs.
     * Enables rotating the Master Key without re-encrypting every account document.
     */
    fun wrapDekWithMasterKey(
        userId: String,
        masterKeyChars: CharArray,
        existingDek: ByteArray
    ): VaultMasterConfig {
        require(existingDek.size == DEK_LENGTH_BYTES) { "Invalid DEK size" }
        val salt = randomBytes(SALT_LENGTH_BYTES)
        val kek = deriveKek(masterKeyChars, salt, DEFAULT_KDF_ITERATIONS)
        val verifierNonce = encodeB64(randomBytes(16))
        val verifierPlain = (VERIFIER_PREFIX + verifierNonce).toByteArray(StandardCharsets.UTF_8)
        return try {
            val (verifierCipher, verifierIv) = aesGcmEncrypt(
                keyBytes = kek,
                plaintext = verifierPlain,
                aad = masterAad(userId, "verifier")
            )
            val (wrappedDekCipher, wrappedDekIv) = aesGcmEncrypt(
                keyBytes = kek,
                plaintext = existingDek,
                aad = masterAad(userId, "dek_wrap")
            )
            VaultMasterConfig(
                id = "master",
                userId = userId,
                kdfSaltBase64 = encodeB64(salt),
                kdfIterations = DEFAULT_KDF_ITERATIONS.toLong(),
                verifierCiphertextBase64 = encodeB64(verifierCipher),
                verifierIvBase64 = encodeB64(verifierIv),
                wrappedVaultKeyBase64 = encodeB64(wrappedDekCipher),
                wrappedVaultKeyIvBase64 = encodeB64(wrappedDekIv),
                schemaVersion = SCHEMA_VERSION
            )
        } finally {
            Arrays.fill(kek, 0)
            Arrays.fill(verifierPlain, 0)
        }
    }

    /**
     * Attempts to unlock the vault using [masterKeyChars].
     * Returns the unwrapped 256-bit DEK on success, or `null` if the Master Key is incorrect.
     */
    fun unlockWithMasterKey(
        userId: String,
        masterKeyChars: CharArray,
        config: VaultMasterConfig
    ): ByteArray? {
        val salt = try {
            decodeB64(config.kdfSaltBase64)
        } catch (_: Exception) {
            return null
        }
        val iterations = config.kdfIterations.toInt().coerceIn(100_000, 1_000_000)
        val kek = deriveKek(masterKeyChars, salt, iterations)
        return try {
            val verifierPlain = aesGcmDecrypt(
                keyBytes = kek,
                ciphertext = decodeB64(config.verifierCiphertextBase64),
                iv = decodeB64(config.verifierIvBase64),
                aad = masterAad(userId, "verifier")
            )
            val verifierText = String(verifierPlain, StandardCharsets.UTF_8)
            Arrays.fill(verifierPlain, 0)
            if (!verifierText.startsWith(VERIFIER_PREFIX)) {
                return null
            }
            val dek = aesGcmDecrypt(
                keyBytes = kek,
                ciphertext = decodeB64(config.wrappedVaultKeyBase64),
                iv = decodeB64(config.wrappedVaultKeyIvBase64),
                aad = masterAad(userId, "dek_wrap")
            )
            if (dek.size != DEK_LENGTH_BYTES) {
                Arrays.fill(dek, 0)
                return null
            }
            dek
        } catch (_: Exception) {
            // AEADBadTagException or malformed payload -> wrong Master Key
            null
        } finally {
            Arrays.fill(kek, 0)
        }
    }

    /**
     * Encrypts ALL fields of [account] into an authenticated AES-256-GCM payload bound to [userId] & [accountId].
     */
    fun encryptAccount(
        userId: String,
        accountId: String,
        account: DecryptedVaultAccount,
        dek: ByteArray
    ): EncryptedVaultAccountRecord {
        require(dek.size == DEK_LENGTH_BYTES) { "Invalid DEK size" }
        val json = JSONObject().apply {
            put("name", account.name.trim())
            put("url", account.url.trim())
            put("username", account.username.trim())
            put("email", account.email.trim())
            put("password", account.password)
            put("hasTwoFactor", account.hasTwoFactor)
            put("twoFactorProvider", if (account.hasTwoFactor) account.twoFactorProvider.id else TwoFactorProvider.NONE.id)
            put("twoFactorEmail", if (account.hasTwoFactor) account.twoFactorEmail.trim() else "")
            put("notes", account.notes.trim())
            put("updatedAtMillis", System.currentTimeMillis())
        }
        val plainBytes = json.toString().toByteArray(StandardCharsets.UTF_8)
        return try {
            val (ciphertext, iv) = aesGcmEncrypt(
                keyBytes = dek,
                plaintext = plainBytes,
                aad = accountAad(userId, accountId, AAD_VERSION)
            )
            EncryptedVaultAccountRecord(
                id = accountId,
                userId = userId,
                encryptedPayloadBase64 = encodeB64(ciphertext),
                ivBase64 = encodeB64(iv),
                aadVersion = AAD_VERSION
            )
        } finally {
            Arrays.fill(plainBytes, 0)
        }
    }

    /**
     * Decrypts an [EncryptedVaultAccountRecord] in memory using [dek] and verifies its GCM auth tag + AAD.
     */
    fun decryptAccount(
        userId: String,
        record: EncryptedVaultAccountRecord,
        dek: ByteArray
    ): DecryptedVaultAccount? {
        if (dek.size != DEK_LENGTH_BYTES || record.id.isBlank()) return null
        return try {
            val plainBytes = aesGcmDecrypt(
                keyBytes = dek,
                ciphertext = decodeB64(record.encryptedPayloadBase64),
                iv = decodeB64(record.ivBase64),
                aad = accountAad(userId, record.id, record.aadVersion)
            )
            val jsonStr = String(plainBytes, StandardCharsets.UTF_8)
            Arrays.fill(plainBytes, 0)
            val json = JSONObject(jsonStr)
            val has2fa = json.optBoolean("hasTwoFactor", false)
            val provider = if (has2fa) {
                TwoFactorProvider.fromId(json.optString("twoFactorProvider", TwoFactorProvider.NONE.id))
            } else {
                TwoFactorProvider.NONE
            }
            DecryptedVaultAccount(
                id = record.id,
                name = json.optString("name", ""),
                url = json.optString("url", ""),
                username = json.optString("username", ""),
                email = json.optString("email", ""),
                password = json.optString("password", ""),
                hasTwoFactor = has2fa,
                twoFactorProvider = provider,
                twoFactorEmail = if (has2fa) json.optString("twoFactorEmail", "") else "",
                notes = json.optString("notes", ""),
                createdAtMillis = record.createdAt?.toDate()?.time ?: 0L,
                updatedAtMillis = record.updatedAt?.toDate()?.time
                    ?: json.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            null
        }
    }

    const val FILE_CHUNK_RAW_BYTES = 480 * 1024
    const val MAX_VAULT_FILE_BYTES = 5 * 1024 * 1024

    private fun itemAad(userId: String, section: String, itemId: String, version: Long): ByteArray {
        return "finflow:vault:$userId:item:$section:$itemId:v$version".toByteArray(StandardCharsets.UTF_8)
    }

    private fun fileChunkAad(userId: String, fileId: String, chunkIndex: Int, version: Long): ByteArray {
        return "finflow:vault:$userId:file:$fileId:chunk:$chunkIndex:v$version".toByteArray(StandardCharsets.UTF_8)
    }

    private fun fileRefToJson(ref: VaultFileRef?): JSONObject? {
        if (ref == null || ref.fileId.isBlank()) return null
        return JSONObject().apply {
            put("fileId", ref.fileId)
            put("fileName", ref.fileName)
            put("mimeType", ref.mimeType)
            put("sizeBytes", ref.sizeBytes)
            put("totalChunks", ref.totalChunks)
            put("uploadedAtMillis", ref.uploadedAtMillis)
        }
    }

    private fun jsonToFileRef(obj: JSONObject?): VaultFileRef? {
        if (obj == null) return null
        val fid = obj.optString("fileId", "")
        if (fid.isBlank()) return null
        return VaultFileRef(
            fileId = fid,
            fileName = obj.optString("fileName", "archivo"),
            mimeType = obj.optString("mimeType", "application/octet-stream"),
            sizeBytes = obj.optLong("sizeBytes", 0L),
            totalChunks = obj.optInt("totalChunks", 1).coerceAtLeast(1),
            uploadedAtMillis = obj.optLong("uploadedAtMillis", 0L)
        )
    }

    /**
     * Encrypts a SAT sub-account profile (e.firma .cer/.key refs, CSD .cer/.key refs,
     * FIEL & CSD private passwords, RFC, portal password, extra files) with AES-256-GCM + AAD.
     */
    fun encryptSatProfile(
        userId: String,
        profile: DecryptedSatProfile,
        dek: ByteArray
    ): EncryptedVaultItemRecord {
        require(dek.size == DEK_LENGTH_BYTES) { "Invalid DEK size" }
        val extraArray = JSONArray()
        profile.extraFiles.forEach { fileRefToJson(it)?.let { extraArray.put(it) } }
        val json = JSONObject().apply {
            put("ownerName", profile.ownerName)
            put("rfc", profile.rfc.trim().uppercase())
            put("portalPassword", profile.portalPassword)
            fileRefToJson(profile.fielCerFile)?.let { put("fielCerFile", it) }
            fileRefToJson(profile.fielKeyFile)?.let { put("fielKeyFile", it) }
            put("fielPassword", profile.fielPassword)
            fileRefToJson(profile.csdCerFile)?.let { put("csdCerFile", it) }
            fileRefToJson(profile.csdKeyFile)?.let { put("csdKeyFile", it) }
            put("csdPassword", profile.csdPassword)
            put("extraFiles", extraArray)
            put("notes", profile.notes.trim())
            put("updatedAtMillis", System.currentTimeMillis())
        }
        val plainBytes = json.toString().toByteArray(StandardCharsets.UTF_8)
        return try {
            val (ciphertext, iv) = aesGcmEncrypt(
                keyBytes = dek,
                plaintext = plainBytes,
                aad = itemAad(userId, VaultItemBucket.SAT.id, profile.profileId, AAD_VERSION)
            )
            EncryptedVaultItemRecord(
                id = profile.profileId,
                userId = userId,
                section = VaultItemBucket.SAT.id,
                encryptedPayloadBase64 = encodeB64(ciphertext),
                ivBase64 = encodeB64(iv),
                aadVersion = AAD_VERSION
            )
        } finally {
            Arrays.fill(plainBytes, 0)
        }
    }

    fun decryptSatProfile(
        userId: String,
        record: EncryptedVaultItemRecord,
        dek: ByteArray
    ): DecryptedSatProfile? {
        if (dek.size != DEK_LENGTH_BYTES || record.id.isBlank()) return null
        return try {
            val plainBytes = aesGcmDecrypt(
                keyBytes = dek,
                ciphertext = decodeB64(record.encryptedPayloadBase64),
                iv = decodeB64(record.ivBase64),
                aad = itemAad(userId, record.section, record.id, record.aadVersion)
            )
            val jsonStr = String(plainBytes, StandardCharsets.UTF_8)
            Arrays.fill(plainBytes, 0)
            val json = JSONObject(jsonStr)
            val defaultOwner = SatSubAccount.fromDocId(record.id)?.displayName ?: record.id
            val extras = mutableListOf<VaultFileRef>()
            val extraArr = json.optJSONArray("extraFiles")
            if (extraArr != null) {
                for (i in 0 until extraArr.length()) {
                    jsonToFileRef(extraArr.optJSONObject(i))?.let { extras.add(it) }
                }
            }
            DecryptedSatProfile(
                profileId = record.id,
                ownerName = json.optString("ownerName", defaultOwner).ifBlank { defaultOwner },
                rfc = json.optString("rfc", ""),
                portalPassword = json.optString("portalPassword", ""),
                fielCerFile = jsonToFileRef(json.optJSONObject("fielCerFile")),
                fielKeyFile = jsonToFileRef(json.optJSONObject("fielKeyFile")),
                fielPassword = json.optString("fielPassword", ""),
                csdCerFile = jsonToFileRef(json.optJSONObject("csdCerFile")),
                csdKeyFile = jsonToFileRef(json.optJSONObject("csdKeyFile")),
                csdPassword = json.optString("csdPassword", ""),
                extraFiles = extras,
                notes = json.optString("notes", ""),
                updatedAtMillis = record.updatedAt?.toDate()?.time
                    ?: json.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Encrypts an Identity Document or Property/Contract Document record with AES-256-GCM + AAD.
     */
    fun encryptDocument(
        userId: String,
        docId: String,
        doc: DecryptedVaultDocument,
        dek: ByteArray
    ): EncryptedVaultItemRecord {
        require(dek.size == DEK_LENGTH_BYTES) { "Invalid DEK size" }
        val json = JSONObject().apply {
            put("title", doc.title.trim())
            put("category", doc.category.trim())
            put("holderOrSubject", doc.holderOrSubject.trim())
            put("documentNumber", doc.documentNumber.trim())
            put("expirationDate", doc.expirationDate.trim())
            put("notes", doc.notes.trim())
            fileRefToJson(doc.attachedFile)?.let { put("attachedFile", it) }
            put("updatedAtMillis", System.currentTimeMillis())
        }
        val plainBytes = json.toString().toByteArray(StandardCharsets.UTF_8)
        return try {
            val (ciphertext, iv) = aesGcmEncrypt(
                keyBytes = dek,
                plaintext = plainBytes,
                aad = itemAad(userId, doc.bucket.id, docId, AAD_VERSION)
            )
            EncryptedVaultItemRecord(
                id = docId,
                userId = userId,
                section = doc.bucket.id,
                encryptedPayloadBase64 = encodeB64(ciphertext),
                ivBase64 = encodeB64(iv),
                aadVersion = AAD_VERSION
            )
        } finally {
            Arrays.fill(plainBytes, 0)
        }
    }

    fun decryptDocument(
        userId: String,
        record: EncryptedVaultItemRecord,
        dek: ByteArray
    ): DecryptedVaultDocument? {
        if (dek.size != DEK_LENGTH_BYTES || record.id.isBlank()) return null
        return try {
            val plainBytes = aesGcmDecrypt(
                keyBytes = dek,
                ciphertext = decodeB64(record.encryptedPayloadBase64),
                iv = decodeB64(record.ivBase64),
                aad = itemAad(userId, record.section, record.id, record.aadVersion)
            )
            val jsonStr = String(plainBytes, StandardCharsets.UTF_8)
            Arrays.fill(plainBytes, 0)
            val json = JSONObject(jsonStr)
            DecryptedVaultDocument(
                id = record.id,
                bucket = VaultItemBucket.fromId(record.section),
                title = json.optString("title", ""),
                category = json.optString("category", ""),
                holderOrSubject = json.optString("holderOrSubject", ""),
                documentNumber = json.optString("documentNumber", ""),
                expirationDate = json.optString("expirationDate", ""),
                notes = json.optString("notes", ""),
                attachedFile = jsonToFileRef(json.optJSONObject("attachedFile")),
                createdAtMillis = record.createdAt?.toDate()?.time ?: 0L,
                updatedAtMillis = record.updatedAt?.toDate()?.time
                    ?: json.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Encrypts arbitrary binary file bytes (.cer, .key, PDF, image) into authenticated
     * AES-256-GCM chunks (each chunk gets its own unique random IV + chunk-bound AAD).
     */
    fun encryptBinaryFile(
        userId: String,
        fileId: String,
        rawBytes: ByteArray,
        dek: ByteArray
    ): List<EncryptedVaultFileChunkRecord> {
        require(dek.size == DEK_LENGTH_BYTES) { "Invalid DEK size" }
        require(rawBytes.isNotEmpty()) { "Archivo vacío" }
        require(rawBytes.size <= MAX_VAULT_FILE_BYTES) {
            "El archivo supera el límite máximo permitido de 5 MB."
        }
        val totalChunks = ((rawBytes.size + FILE_CHUNK_RAW_BYTES - 1) / FILE_CHUNK_RAW_BYTES).coerceAtLeast(1)
        val result = ArrayList<EncryptedVaultFileChunkRecord>(totalChunks)
        for (chunkIndex in 0 until totalChunks) {
            val start = chunkIndex * FILE_CHUNK_RAW_BYTES
            val end = minOf(start + FILE_CHUNK_RAW_BYTES, rawBytes.size)
            val slice = rawBytes.copyOfRange(start, end)
            try {
                val (ciphertext, iv) = aesGcmEncrypt(
                    keyBytes = dek,
                    plaintext = slice,
                    aad = fileChunkAad(userId, fileId, chunkIndex, AAD_VERSION)
                )
                result.add(
                    EncryptedVaultFileChunkRecord(
                        id = "${fileId}_$chunkIndex",
                        userId = userId,
                        fileId = fileId,
                        chunkIndex = chunkIndex.toLong(),
                        totalChunks = totalChunks.toLong(),
                        encryptedChunkBase64 = encodeB64(ciphertext),
                        ivBase64 = encodeB64(iv),
                        aadVersion = AAD_VERSION
                    )
                )
            } finally {
                Arrays.fill(slice, 0)
            }
        }
        return result
    }

    /**
     * Decrypts and reassembles all authenticated chunks of a vaulted binary file in RAM.
     */
    fun decryptBinaryFile(
        userId: String,
        fileId: String,
        chunks: List<EncryptedVaultFileChunkRecord>,
        dek: ByteArray
    ): ByteArray? {
        if (dek.size != DEK_LENGTH_BYTES || chunks.isEmpty()) return null
        val sorted = chunks.sortedBy { it.chunkIndex }
        val expectedTotal = sorted.first().totalChunks.toInt()
        if (sorted.size != expectedTotal) return null
        val out = java.io.ByteArrayOutputStream()
        return try {
            for (i in 0 until expectedTotal) {
                val chunk = sorted[i]
                if (chunk.chunkIndex.toInt() != i || chunk.fileId != fileId) return null
                val plainSlice = aesGcmDecrypt(
                    keyBytes = dek,
                    ciphertext = decodeB64(chunk.encryptedChunkBase64),
                    iv = decodeB64(chunk.ivBase64),
                    aad = fileChunkAad(userId, fileId, i, chunk.aadVersion)
                )
                out.write(plainSlice)
                Arrays.fill(plainSlice, 0)
            }
            out.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Validates and normalizes an external URL so only safe http/https schemes can be launched.
     * Blocks javascript:, file:, content:, intent:, and other unsafe URI schemes.
     */
    fun sanitizeWebUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase()
        if (lower.startsWith("javascript:") ||
            lower.startsWith("file:") ||
            lower.startsWith("content:") ||
            lower.startsWith("intent:") ||
            lower.startsWith("data:")
        ) {
            return null
        }
        val normalized = when {
            lower.startsWith("https://") || lower.startsWith("http://") -> trimmed
            trimmed.contains("://") -> return null
            else -> "https://$trimmed"
        }
        return try {
            val uri = android.net.Uri.parse(normalized)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            if ((scheme == "https" || scheme == "http") && !host.isNullOrBlank() && host.contains('.')) {
                normalized
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Cryptographically secure password generator backed by [SecureRandom].
 * Guarantees character-class coverage, uniform sampling, and Fisher-Yates shuffling.
 */
object SecurePasswordGenerator {
    private const val LOWERCASE = "abcdefghijkmnopqrstuvwxyz"
    private const val LOWERCASE_FULL = "abcdefghijklmnopqrstuvwxyz"
    private const val UPPERCASE = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val UPPERCASE_FULL = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val DIGITS_FULL = "0123456789"
    private const val SYMBOLS = "!@#\$%^&*()-_=+[]{}|;:,.<>?/~"

    private val random = SecureRandom()

    data class Options(
        val length: Int = 24,
        val includeUpper: Boolean = true,
        val includeLower: Boolean = true,
        val includeDigits: Boolean = true,
        val includeSymbols: Boolean = true,
        val avoidAmbiguous: Boolean = false
    )

    fun generate(options: Options = Options()): String {
        val targetLength = options.length.coerceIn(12, 64)
        val pools = mutableListOf<String>()
        if (options.includeUpper) pools.add(if (options.avoidAmbiguous) UPPERCASE else UPPERCASE_FULL)
        if (options.includeLower) pools.add(if (options.avoidAmbiguous) LOWERCASE else LOWERCASE_FULL)
        if (options.includeDigits) pools.add(if (options.avoidAmbiguous) DIGITS else DIGITS_FULL)
        if (options.includeSymbols) pools.add(SYMBOLS)

        // Always keep at least uppercase + lowercase + digits if user unchecked everything
        if (pools.isEmpty()) {
            pools.add(UPPERCASE_FULL)
            pools.add(LOWERCASE_FULL)
            pools.add(DIGITS_FULL)
            pools.add(SYMBOLS)
        }

        val combinedPool = pools.joinToString("")
        val chars = CharArray(targetLength)
        var idx = 0

        // Guarantee at least 2 characters from each selected pool when length allows
        val guaranteedPerPool = if (targetLength >= pools.size * 2) 2 else 1
        for (pool in pools) {
            repeat(guaranteedPerPool) {
                if (idx < targetLength) {
                    chars[idx++] = pool[random.nextInt(pool.length)]
                }
            }
        }
        while (idx < targetLength) {
            chars[idx++] = combinedPool[random.nextInt(combinedPool.length)]
        }

        // Cryptographic Fisher-Yates shuffle
        for (i in chars.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }

        return String(chars).also {
            Arrays.fill(chars, '\u0000')
        }
    }

    fun analyzeStrength(password: String): PasswordStrengthAnalysis {
        if (password.isEmpty()) {
            return PasswordStrengthAnalysis(
                entropyBits = 0.0,
                level = PasswordStrengthLevel.WEAK,
                scoreFraction = 0f,
                crackResistanceSummary = "Ingresa o genera una contraseña"
            )
        }
        var poolSize = 0
        if (password.any { it in 'a'..'z' }) poolSize += 26
        if (password.any { it in 'A'..'Z' }) poolSize += 26
        if (password.any { it in '0'..'9' }) poolSize += 10
        if (password.any { !it.isLetterOrDigit() }) poolSize += 32
        if (poolSize == 0) poolSize = 26

        val entropy = password.length * (ln(poolSize.toDouble()) / ln(2.0))
        val level = when {
            entropy >= 110.0 && password.length >= 16 -> PasswordStrengthLevel.FORTRESS
            entropy >= 75.0 && password.length >= 12 -> PasswordStrengthLevel.STRONG
            entropy >= 50.0 -> PasswordStrengthLevel.FAIR
            else -> PasswordStrengthLevel.WEAK
        }
        val fraction = (entropy / 140.0).toFloat().coerceIn(0.08f, 1f)
        val summary = when (level) {
            PasswordStrengthLevel.FORTRESS -> "${entropy.toInt()} bits • Imposible de descifrar por fuerza bruta"
            PasswordStrengthLevel.STRONG -> "${entropy.toInt()} bits • Muy segura (siglos de resistencia)"
            PasswordStrengthLevel.FAIR -> "${entropy.toInt()} bits • Aceptable — recomienda usar el generador"
            PasswordStrengthLevel.WEAK -> "${entropy.toInt()} bits • Vulnerable — genera una clave robusta"
        }
        return PasswordStrengthAnalysis(
            entropyBits = entropy,
            level = level,
            scoreFraction = fraction,
            crackResistanceSummary = summary
        )
    }
}

/**
 * Hardware-backed Android Keystore manager that wraps the user's 256-bit Vault DEK
 * so the Vault can be unlocked via Device Biometrics (Fingerprint / Face) without ever
 * storing the plaintext Master Key or DEK on disk.
 *
 * Uses two-tier protection:
 * - STRONG_CRYPTO: AndroidKeyStore AES-256-GCM key requiring per-use strong biometric authentication
 *   (BiometricPrompt.CryptoObject).
 * - HARDWARE_GATED: Hardware-backed AndroidKeyStore AES-256-GCM key paired with BiometricPrompt
 *   (fallback for devices whose face unlock is Class 2 / BIOMETRIC_WEAK so biometric unlock never breaks).
 */
object VaultBiometricKeystoreManager {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val PREFS_NAME = "finflow_vault_biometric_keystore_prefs"
    private const val MODE_STRONG_CRYPTO = "STRONG_CRYPTO"
    private const val MODE_HARDWARE_GATED = "HARDWARE_GATED"

    private fun userHash(userId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(userId.toByteArray(StandardCharsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun keyAlias(userId: String, strong: Boolean): String {
        val suffix = if (strong) "strong" else "hw"
        return "finflow_vault_dek_${userHash(userId)}_$suffix"
    }

    private fun prefKeyBlob(userId: String) = "dek_blob_${userHash(userId)}"
    private fun prefKeyIv(userId: String) = "dek_iv_${userHash(userId)}"
    private fun prefKeyMode(userId: String) = "dek_mode_${userHash(userId)}"

    fun isBiometricHardwareReady(context: Context): Boolean {
        return BiometricAuthManager.checkBiometricStatus(context) == BiometricCapabilityStatus.AVAILABLE
    }

    private fun hasStrongBiometricHardware(context: Context): Boolean {
        return try {
            val mgr = BiometricManager.from(context)
            mgr.canAuthenticate(Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
        } catch (_: Exception) {
            false
        }
    }

    fun isVaultBiometricEnrolled(context: Context, userId: String): Boolean {
        if (userId.isBlank()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasBlob = !prefs.getString(prefKeyBlob(userId), null).isNullOrBlank()
        val hasIv = !prefs.getString(prefKeyIv(userId), null).isNullOrBlank()
        return hasBlob && hasIv
    }

    fun clearVaultBiometric(context: Context, userId: String) {
        if (userId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(prefKeyBlob(userId))
            .remove(prefKeyIv(userId))
            .remove(prefKeyMode(userId))
            .apply()
        try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            listOf(keyAlias(userId, true), keyAlias(userId, false)).forEach { alias ->
                if (ks.containsAlias(alias)) ks.deleteEntry(alias)
            }
        } catch (_: Exception) {
            // Safe cleanup ignore
        }
    }

    private fun generateKeystoreKey(alias: String, requirePerUseStrongBiometric: Boolean): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (ks.containsAlias(alias)) {
            ks.deleteEntry(alias)
        }
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        if (requirePerUseStrongBiometric) {
            builder.setUserAuthenticationRequired(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setUserAuthenticationParameters(
                    0,
                    KeyProperties.AUTH_BIOMETRIC_STRONG
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setUserAuthenticationValidityDurationSeconds(-1)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                builder.setInvalidatedByBiometricEnrollment(true)
            }
        }
        keyGen.init(builder.build())
        return keyGen.generateKey()
    }

    private fun getExistingKeystoreKey(alias: String): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            ks.getKey(alias, null) as? SecretKey
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Enrolls biometric unlock for [userId] by prompting the user's biometric sensor and sealing
     * the 256-bit DEK with a hardware-backed Android Keystore AES-256-GCM key.
     */
    fun enrollBiometricUnlock(
        context: Context,
        userId: String,
        rawDek: ByteArray,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit = {}
    ) {
        val activity = BiometricAuthManager.findFragmentActivity(context)
        if (activity == null) {
            onError("No se pudo iniciar el lector biométrico en esta pantalla.")
            return
        }
        if (!isBiometricHardwareReady(context)) {
            onError("Configura una huella digital o reconocimiento facial en los Ajustes de Android primero.")
            return
        }

        // Copy DEK defensively because caller may keep or zero its reference independently
        val dekCopy = rawDek.copyOf()

        // Try Tier 1: Strong Biometric + CryptoObject (hardware-enforced per-use auth)
        if (hasStrongBiometricHardware(context)) {
            try {
                val alias = keyAlias(userId, strong = true)
                val secretKey = generateKeystoreKey(alias, requirePerUseStrongBiometric = true)
                val cipher = Cipher.getInstance(VaultCryptoEngine.AES_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)

                val executor = ContextCompat.getMainExecutor(activity)
                val prompt = BiometricPrompt(
                    activity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            try {
                                val authCipher = result.cryptoObject?.cipher
                                    ?: throw IllegalStateException("Cipher biométrico no disponible")
                                val encryptedDek = authCipher.doFinal(dekCopy)
                                val iv = authCipher.iv
                                persistWrappedDek(context, userId, encryptedDek, iv, MODE_STRONG_CRYPTO)
                                onSuccess()
                            } catch (e: Exception) {
                                // Fallback gracefully to Tier 2 hardware Keystore
                                enrollHardwareGatedFallback(context, userId, dekCopy, onSuccess, onError)
                            } finally {
                                Arrays.fill(dekCopy, 0)
                            }
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            Arrays.fill(dekCopy, 0)
                            if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                                errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                                errorCode == BiometricPrompt.ERROR_CANCELED
                            ) {
                                onCancelled()
                            } else {
                                onError(errString.toString())
                            }
                        }
                    }
                )

                val promptInfo = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Vincular Biometría a Bóveda")
                    .setSubtitle("Confirma con tu huella o rostro")
                    .setDescription("Sella tu llave maestra con el chip de seguridad de este dispositivo.")
                    .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG)
                    .setNegativeButtonText("Usar Llave Maestra")
                    .build()

                prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
                return
            } catch (_: Exception) {
                // Fall through cleanly to Tier 2 (Class 2 face unlock / device credential + hardware Keystore)
            }
        }

        // Tier 2: BiometricPrompt + Hardware-backed Android Keystore key
        BiometricAuthManager.authenticate(
            context = context,
            title = "Vincular Biometría a Bóveda",
            subtitle = "Confirma con tu huella o rostro",
            description = "Activa el desbloqueo biométrico seguro para tu bóveda cifrada.",
            onSuccess = {
                enrollHardwareGatedFallback(context, userId, dekCopy, onSuccess, onError)
                Arrays.fill(dekCopy, 0)
            },
            onError = { msg ->
                Arrays.fill(dekCopy, 0)
                onError(msg)
            },
            onCancelled = {
                Arrays.fill(dekCopy, 0)
                onCancelled()
            }
        )
    }

    private fun enrollHardwareGatedFallback(
        context: Context,
        userId: String,
        dekBytes: ByteArray,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            val alias = keyAlias(userId, strong = false)
            val key = generateKeystoreKey(alias, requirePerUseStrongBiometric = false)
            val cipher = Cipher.getInstance(VaultCryptoEngine.AES_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val encryptedDek = cipher.doFinal(dekBytes)
            persistWrappedDek(context, userId, encryptedDek, cipher.iv, MODE_HARDWARE_GATED)
            onSuccess()
        } catch (e: Exception) {
            onError("No se pudo proteger la llave en el almacenamiento seguro del dispositivo.")
        }
    }

    private fun persistWrappedDek(
        context: Context,
        userId: String,
        encryptedDek: ByteArray,
        iv: ByteArray,
        mode: String
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(prefKeyBlob(userId), Base64.encodeToString(encryptedDek, Base64.NO_WRAP))
            .putString(prefKeyIv(userId), Base64.encodeToString(iv, Base64.NO_WRAP))
            .putString(prefKeyMode(userId), mode)
            .apply()
    }

    /**
     * Prompts Device Biometrics to unwrap and return the 256-bit Vault DEK in memory.
     */
    fun unlockWithBiometrics(
        context: Context,
        userId: String,
        onUnlocked: (ByteArray) -> Unit,
        onError: (String) -> Unit,
        onCancelled: () -> Unit = {}
    ) {
        val activity = BiometricAuthManager.findFragmentActivity(context)
        if (activity == null) {
            onError("No se pudo iniciar el lector biométrico.")
            return
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val blobB64 = prefs.getString(prefKeyBlob(userId), null)
        val ivB64 = prefs.getString(prefKeyIv(userId), null)
        val mode = prefs.getString(prefKeyMode(userId), MODE_HARDWARE_GATED) ?: MODE_HARDWARE_GATED

        if (blobB64.isNullOrBlank() || ivB64.isNullOrBlank()) {
            onError("El desbloqueo biométrico aún no está vinculado. Ingresa con tu Llave Maestra.")
            return
        }

        val encryptedDek = try {
            Base64.decode(blobB64, Base64.NO_WRAP)
        } catch (_: Exception) {
            clearVaultBiometric(context, userId)
            onError("Credencial biométrica dañada. Ingresa con tu Llave Maestra para reactivarla.")
            return
        }
        val iv = try {
            Base64.decode(ivB64, Base64.NO_WRAP)
        } catch (_: Exception) {
            clearVaultBiometric(context, userId)
            onError("Credencial biométrica dañada. Ingresa con tu Llave Maestra para reactivarla.")
            return
        }

        if (mode == MODE_STRONG_CRYPTO) {
            val secretKey = getExistingKeystoreKey(keyAlias(userId, strong = true))
            if (secretKey == null) {
                clearVaultBiometric(context, userId)
                onError("Las huellas del dispositivo cambiaron. Desbloquea con tu Llave Maestra para re-vincular.")
                return
            }
            try {
                val cipher = Cipher.getInstance(VaultCryptoEngine.AES_TRANSFORMATION)
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    secretKey,
                    GCMParameterSpec(VaultCryptoEngine.GCM_TAG_LENGTH_BITS, iv)
                )

                val executor = ContextCompat.getMainExecutor(activity)
                val prompt = BiometricPrompt(
                    activity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            try {
                                val authCipher = result.cryptoObject?.cipher
                                    ?: throw IllegalStateException("Cipher no autorizado")
                                val dek = authCipher.doFinal(encryptedDek)
                                if (dek.size == VaultCryptoEngine.DEK_LENGTH_BYTES) {
                                    onUnlocked(dek)
                                } else {
                                    Arrays.fill(dek, 0)
                                    onError("Llave biométrica inválida. Usa tu Llave Maestra.")
                                }
                            } catch (_: Exception) {
                                clearVaultBiometric(context, userId)
                                onError("No se pudo descifrar la bóveda con biometría. Usa tu Llave Maestra.")
                            }
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                                errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                                errorCode == BiometricPrompt.ERROR_CANCELED
                            ) {
                                onCancelled()
                            } else {
                                onError(errString.toString())
                            }
                        }
                    }
                )

                val promptInfo = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Bóveda Segura FinFlow")
                    .setSubtitle("Desbloquea con tu huella o rostro")
                    .setDescription("Acceso cifrado de extremo a extremo a tus cuentas y contraseñas.")
                    .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG)
                    .setNegativeButtonText("Usar Llave Maestra")
                    .build()

                prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
                return
            } catch (_: Exception) {
                clearVaultBiometric(context, userId)
                onError("La seguridad biométrica cambió en el dispositivo. Ingresa con tu Llave Maestra.")
                return
            }
        }

        // Tier 2: HARDWARE_GATED mode
        val hwKey = getExistingKeystoreKey(keyAlias(userId, strong = false))
        if (hwKey == null) {
            clearVaultBiometric(context, userId)
            onError("Llave local no disponible. Ingresa con tu Llave Maestra para reactivar biometría.")
            return
        }
        BiometricAuthManager.authenticate(
            context = context,
            title = "Bóveda Segura FinFlow",
            subtitle = "Desbloquea con tu huella o rostro",
            description = "Acceso cifrado de extremo a extremo a tus cuentas y contraseñas.",
            onSuccess = {
                try {
                    val cipher = Cipher.getInstance(VaultCryptoEngine.AES_TRANSFORMATION)
                    cipher.init(
                        Cipher.DECRYPT_MODE,
                        hwKey,
                        GCMParameterSpec(VaultCryptoEngine.GCM_TAG_LENGTH_BITS, iv)
                    )
                    val dek = cipher.doFinal(encryptedDek)
                    if (dek.size == VaultCryptoEngine.DEK_LENGTH_BYTES) {
                        onUnlocked(dek)
                    } else {
                        Arrays.fill(dek, 0)
                        onError("Llave local corrupta. Ingresa con tu Llave Maestra.")
                    }
                } catch (_: Exception) {
                    clearVaultBiometric(context, userId)
                    onError("No se pudo descifrar con biometría. Ingresa con tu Llave Maestra.")
                }
            },
            onError = onError,
            onCancelled = onCancelled
        )
    }
}
