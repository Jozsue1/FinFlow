package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.GorditaSale
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Handles basic Firestore CRUD operations for GorditaSale records with
 * multi-user isolation, offline persistence support, and structured error handling.
 */
class GorditaSaleRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        Firebase.auth
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private suspend fun <T> Task<T>.awaitWithOfflineSupport(timeoutMs: Long = 1500L): T? {
        return withTimeoutOrNull(timeoutMs) {
            this@awaitWithOfflineSupport.await()
        }
    }

    /**
     * CREATE: Adds a new GorditaSale record to the authenticated user's subcollection.
     */
    suspend fun addSale(sale: GorditaSale): Result<String> {
        val uid = requireUserId()
        val docId = sale.id.ifBlank { UUID.randomUUID().toString() }
        val docRef = db.collection("users").document(uid).collection("gordita_sales").document(docId)

        return try {
            docRef.set(sale.copy(id = docId).toCreateMap(uid)).awaitWithOfflineSupport()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * READ: Fetches a single GorditaSale by ID.
     */
    suspend fun getSaleById(saleId: String): Result<GorditaSale?> {
        val uid = requireUserId()
        require(saleId.isNotBlank()) { "Sale ID must not be blank" }
        val docRef = db.collection("users").document(uid).collection("gordita_sales").document(saleId)

        return try {
            val snapshot = docRef.get().await()
            val sale = snapshot.toObject(
                GorditaSale::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(sale)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * READ: Observes real-time sales for the authenticated user, ordered by timestamp descending.
     */
    fun observeSales(userId: String = auth.currentUser?.uid.orEmpty()): Flow<List<GorditaSale>> = flow {
        val targetUid = userId.ifBlank { "unauthenticated" }
        val path = "users/$targetUid/gordita_sales"

        emitAll(
            db.collection("users").document(targetUid).collection("gordita_sales")
                .whereEqualTo("userId", targetUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            GorditaSale::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedWith(
                        compareByDescending<GorditaSale> { it.timestamp?.seconds ?: 0L }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    if (error is Exception) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * UPDATE: Updates an existing GorditaSale record.
     */
    suspend fun updateSale(sale: GorditaSale): Result<Unit> {
        val uid = requireUserId()
        require(sale.id.isNotBlank()) { "Sale ID must not be blank for update" }
        val docRef = db.collection("users").document(uid).collection("gordita_sales").document(sale.id)

        return try {
            docRef.update(sale.toUpdateMap()).awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * DELETE: Deletes a GorditaSale record by ID.
     */
    suspend fun deleteSale(saleId: String): Result<Unit> {
        val uid = requireUserId()
        require(saleId.isNotBlank()) { "Sale ID must not be blank for delete" }
        val docRef = db.collection("users").document(uid).collection("gordita_sales").document(saleId)

        return try {
            docRef.delete().awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }
}
