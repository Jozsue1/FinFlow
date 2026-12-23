package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.EncryptedVaultAccountRecord
import com.example.data.model.VaultMasterConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

sealed interface VaultConfigSnapshot {
    data object Loading : VaultConfigSnapshot
    data object NotConfigured : VaultConfigSnapshot
    data class Configured(val config: VaultMasterConfig) : VaultConfigSnapshot
    data class Error(val message: String) : VaultConfigSnapshot
}

/**
 * Firestore data layer for the zero-knowledge Password & Account Vault.
 * Reads and writes ONLY encrypted ciphertexts and KDF metadata under /users/{uid}/.
 */
class VaultRepository(
    context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val tag = "VaultRepository"

    private fun currentUserId(): String? = auth.currentUser?.uid

    private fun userDoc(uid: String) = firestore.collection("users").document(uid)

    private fun masterConfigDoc(uid: String) =
        userDoc(uid).collection("vault_config").document("master")

    private fun vaultAccountsCollection(uid: String) =
        userDoc(uid).collection("vault_accounts")

    private fun handleFirestoreError(operation: String, path: String, error: Throwable): Exception {
        val uid = currentUserId() ?: "null"
        Log.e(tag, "Firestore error [$operation] on $path (uid=$uid): ${error.message}")
        val friendly = when ((error as? FirebaseFirestoreException)?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Sin permisos para acceder a la bóveda. Verifica tu sesión."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Sin conexión con el servidor seguro. Intenta de nuevo."
            else ->
                "No se pudo completar la operación segura ($operation)."
        }
        return IllegalStateException(friendly, error)
    }

    fun observeMasterConfig(uid: String): Flow<VaultConfigSnapshot> = callbackFlow {
        if (uid.isBlank()) {
            trySend(VaultConfigSnapshot.Error("Sesión no iniciada."))
            close()
            return@callbackFlow
        }
        trySend(VaultConfigSnapshot.Loading)
        val listener = masterConfigDoc(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                val handled = handleFirestoreError("observeMasterConfig", "users/$uid/vault_config/master", error)
                trySend(VaultConfigSnapshot.Error(handled.message ?: "Error al cargar configuración de bóveda."))
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                trySend(VaultConfigSnapshot.NotConfigured)
            } else {
                val parsed = snapshot.toObject(
                    VaultMasterConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (parsed != null && parsed.kdfSaltBase64.isNotBlank() && parsed.wrappedVaultKeyBase64.isNotBlank()) {
                    trySend(VaultConfigSnapshot.Configured(parsed))
                } else {
                    trySend(VaultConfigSnapshot.NotConfigured)
                }
            }
        }
        awaitClose { listener.remove() }
    }

    fun observeEncryptedAccounts(uid: String): Flow<List<EncryptedVaultAccountRecord>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = vaultAccountsCollection(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError("observeEncryptedAccounts", "users/$uid/vault_accounts", error)
                return@addSnapshotListener
            }
            val records = snapshot?.documents?.mapNotNull { doc ->
                doc.toObject(
                    EncryptedVaultAccountRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } ?: emptyList()
            trySend(records)
        }
        awaitClose { listener.remove() }
    }

    suspend fun saveMasterConfig(
        config: VaultMasterConfig,
        isUpdate: Boolean
    ): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Debes iniciar sesión primero."))
        val path = "users/$uid/vault_config/master"
        return try {
            val docRef = masterConfigDoc(uid)
            if (isUpdate) {
                val updatePayload = hashMapOf<String, Any>(
                    "kdfSaltBase64" to config.kdfSaltBase64,
                    "kdfIterations" to config.kdfIterations,
                    "verifierCiphertextBase64" to config.verifierCiphertextBase64,
                    "verifierIvBase64" to config.verifierIvBase64,
                    "wrappedVaultKeyBase64" to config.wrappedVaultKeyBase64,
                    "wrappedVaultKeyIvBase64" to config.wrappedVaultKeyIvBase64,
                    "schemaVersion" to config.schemaVersion,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = hashMapOf<String, Any>(
                    "userId" to uid,
                    "kdfSaltBase64" to config.kdfSaltBase64,
                    "kdfIterations" to config.kdfIterations,
                    "verifierCiphertextBase64" to config.verifierCiphertextBase64,
                    "verifierIvBase64" to config.verifierIvBase64,
                    "wrappedVaultKeyBase64" to config.wrappedVaultKeyBase64,
                    "wrappedVaultKeyIvBase64" to config.wrappedVaultKeyIvBase64,
                    "schemaVersion" to config.schemaVersion,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.cause is CancellationException) throw e.cause as CancellationException
            Result.failure(handleFirestoreError("saveMasterConfig", path, e))
        }
    }

    fun allocateAccountId(): String {
        val uid = currentUserId() ?: return java.util.UUID.randomUUID().toString()
        return vaultAccountsCollection(uid).document().id
    }

    suspend fun saveEncryptedAccount(
        record: EncryptedVaultAccountRecord,
        isUpdate: Boolean
    ): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Debes iniciar sesión primero."))
        val accountId = record.id.ifBlank { allocateAccountId() }
        val path = "users/$uid/vault_accounts/$accountId"
        return try {
            val docRef = vaultAccountsCollection(uid).document(accountId)
            if (isUpdate) {
                val updatePayload = hashMapOf<String, Any>(
                    "encryptedPayloadBase64" to record.encryptedPayloadBase64,
                    "ivBase64" to record.ivBase64,
                    "aadVersion" to record.aadVersion,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = hashMapOf<String, Any>(
                    "userId" to uid,
                    "encryptedPayloadBase64" to record.encryptedPayloadBase64,
                    "ivBase64" to record.ivBase64,
                    "aadVersion" to record.aadVersion,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.cause is CancellationException) throw e.cause as CancellationException
            Result.failure(handleFirestoreError("saveEncryptedAccount", path, e))
        }
    }

    suspend fun deleteEncryptedAccount(accountId: String): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Debes iniciar sesión primero."))
        val path = "users/$uid/vault_accounts/$accountId"
        return try {
            vaultAccountsCollection(uid).document(accountId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.cause is CancellationException) throw e.cause as CancellationException
            Result.failure(handleFirestoreError("deleteEncryptedAccount", path, e))
        }
    }
}
