package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.PosRouteSale
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Firestore repository for Josué's fast street POS sales with GPS coordinates.
 * Always targets the named Firestore database configured in R.string.firestore_database_id.
 */
class PosRouteSaleRepository(
    context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val tag = "PosRouteSaleRepository"

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "Debes iniciar sesión para registrar ventas." }
        return uid
    }

    private fun salesCollection(uid: String) =
        firestore.collection("users").document(uid).collection("pos_route_sales")

    private fun handleFirestoreError(operation: String, path: String, error: Throwable): Exception {
        val uid = auth.currentUser?.uid ?: "null"
        Log.e(tag, "Firestore error [$operation] on $path (uid=$uid): ${error.message}")
        val friendly = when ((error as? FirebaseFirestoreException)?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Sin permisos para guardar ventas del punto de venta."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Sin conexión con el servidor. Intenta de nuevo."
            else ->
                "No se pudo completar la operación ($operation)."
        }
        return IllegalStateException(friendly, error)
    }

    fun observeAllRouteSales(uid: String): Flow<List<PosRouteSale>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "users/$uid/pos_route_sales"
        val listener = salesCollection(uid)
            .orderBy("soldAtMillis", Query.Direction.DESCENDING)
            .limit(500L)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError("LIST", path, error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(PosRouteSale::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.getOrNull()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun recordSale(sale: PosRouteSale): Result<PosRouteSale> {
        return try {
            val uid = requireUserId()
            val saleId = sale.id.ifBlank { "pos_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}" }
            val path = "users/$uid/pos_route_sales/$saleId"
            val payload = sale.toCreateMap(uid)
            salesCollection(uid).document(saleId).set(payload).await()
            Result.success(sale.copy(id = saleId, userId = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("CREATE", "pos_route_sales", e))
        }
    }

    suspend fun deleteSale(saleId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (saleId.isBlank()) return Result.success(Unit)
            val path = "users/$uid/pos_route_sales/$saleId"
            salesCollection(uid).document(saleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("DELETE", "pos_route_sales/$saleId", e))
        }
    }
}
