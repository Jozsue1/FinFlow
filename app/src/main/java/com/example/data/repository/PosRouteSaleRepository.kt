package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.PosEmployeeAccess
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
 * Firestore repository for POS sales (Josué GPS + Employee POS live Monitor sync)
 * and the Employee POS email access directory (/pos_employee_access/{email}).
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

    private fun salesCollection(ownerUid: String) =
        firestore.collection("users").document(ownerUid).collection("pos_route_sales")

    private fun employeeAccessCollection() =
        firestore.collection("pos_employee_access")

    private fun handleFirestoreError(operation: String, path: String, error: Throwable): Exception {
        val uid = auth.currentUser?.uid ?: "null"
        Log.e(tag, "Firestore error [$operation] on $path (uid=$uid): ${error.message}")
        val friendly = when ((error as? FirebaseFirestoreException)?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Sin permisos para acceder o guardar ventas del punto de venta."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Sin conexión con el servidor. Intenta de nuevo."
            else ->
                "No se pudo completar la operación ($operation)."
        }
        return IllegalStateException(friendly, error)
    }

    /**
     * Admin observer: listens in real time to ALL POS sales (Josué + all employee POS points).
     */
    fun observeAllRouteSales(ownerUid: String): Flow<List<PosRouteSale>> = callbackFlow {
        if (ownerUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "users/$ownerUid/pos_route_sales"
        val listener = salesCollection(ownerUid)
            .orderBy("soldAtMillis", Query.Direction.DESCENDING)
            .limit(800L)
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

    /**
     * Employee observer: strictly filters by posKey so Firestore security rules authorize the query
     * without requiring any composite index (sorts by soldAtMillis descending in memory).
     */
    fun observeSalesForPos(ownerUid: String, posKey: String): Flow<List<PosRouteSale>> = callbackFlow {
        if (ownerUid.isBlank() || posKey.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "users/$ownerUid/pos_route_sales?posKey=$posKey"
        val listener = salesCollection(ownerUid)
            .whereEqualTo("posKey", posKey)
            .limit(500L)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError("LIST_POS", path, error))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(PosRouteSale::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.getOrNull()
                }
                    .orEmpty()
                    .sortedByDescending { it.soldAtMillis }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun recordSale(sale: PosRouteSale): Result<PosRouteSale> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return recordSaleForOwner(ownerUid = uid, sale = sale)
    }

    suspend fun recordSaleForOwner(ownerUid: String, sale: PosRouteSale): Result<PosRouteSale> {
        return try {
            requireUserId()
            require(ownerUid.isNotBlank()) { "Cuenta principal no válida." }
            val saleId = sale.id.ifBlank { "pos_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}" }
            val path = "users/$ownerUid/pos_route_sales/$saleId"
            val payload = sale.toCreateMap(ownerUid)
            salesCollection(ownerUid).document(saleId).set(payload).await()
            Result.success(sale.copy(id = saleId, userId = ownerUid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("CREATE", "users/$ownerUid/pos_route_sales", e))
        }
    }

    suspend fun deleteSale(saleId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return deleteSaleForOwner(ownerUid = uid, saleId = saleId)
    }

    suspend fun deleteSaleForOwner(ownerUid: String, saleId: String): Result<Unit> {
        return try {
            requireUserId()
            if (ownerUid.isBlank() || saleId.isBlank()) return Result.success(Unit)
            salesCollection(ownerUid).document(saleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("DELETE", "users/$ownerUid/pos_route_sales/$saleId", e))
        }
    }

    /**
     * Atomically consolidates old individual POS sales (> 7 days) into a single daily summary
     * document (or removes stale zero-sale metadata entries) using Firestore WriteBatches.
     */
    suspend fun consolidateDaySales(
        ownerUid: String,
        summarySale: PosRouteSale?,
        docIdsToDelete: List<String>
    ): Result<Unit> {
        return try {
            val currentUid = requireUserId()
            require(currentUid == ownerUid && ownerUid.isNotBlank()) {
                "Solo el administrador puede consolidar ventas históricas."
            }
            val colRef = salesCollection(ownerUid)
            val cleanDeletes = docIdsToDelete
                .map { it.trim() }
                .filter { it.isNotBlank() && it != summarySale?.id }
                .distinct()

            if (summarySale != null && summarySale.id.isNotBlank()) {
                colRef.document(summarySale.id).set(summarySale.toCreateMap(ownerUid)).await()
            }

            cleanDeletes.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { docId ->
                    batch.delete(colRef.document(docId))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("CONSOLIDATE", "users/$ownerUid/pos_route_sales", e))
        }
    }

    /**
     * Real-time document listener for a signed-in user checking whether their Google email
     * is registered as an active POS employee.
     * Emits null if no employee access document exists or cannot be read.
     */
    fun observeMyEmployeeAccess(email: String?): Flow<PosEmployeeAccess?> = callbackFlow {
        val cleanEmail = PosEmployeeAccess.normalizeEmail(email)
        if (!PosEmployeeAccess.isValidEmail(cleanEmail)) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = employeeAccessCollection()
            .document(cleanEmail)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "Employee access lookup for $cleanEmail returned: ${error.message}")
                    trySend(null)
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    trySend(null)
                    return@addSnapshotListener
                }
                val parsed = runCatching {
                    snapshot.toObject(PosEmployeeAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = snapshot.id)
                }.getOrNull()
                trySend(parsed)
            }
        awaitClose { listener.remove() }
    }

    suspend fun listOwnerEmployeeAccess(ownerUid: String): Result<List<PosEmployeeAccess>> {
        return try {
            if (ownerUid.isBlank()) return Result.success(emptyList())
            val snap = employeeAccessCollection()
                .whereEqualTo("ownerUserId", ownerUid)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                runCatching {
                    doc.toObject(PosEmployeeAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.getOrNull()
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("LIST_ACCESS", "pos_employee_access", e))
        }
    }

    /**
     * Upserts a PosEmployeeAccess document obeying strict create vs update security rules
     * (preserving immutable createdAt on updates).
     */
    suspend fun upsertEmployeeAccess(ownerUid: String, access: PosEmployeeAccess): Result<Unit> {
        return try {
            val cleanEmail = PosEmployeeAccess.normalizeEmail(access.employeeEmail)
            if (!PosEmployeeAccess.isValidEmail(cleanEmail)) {
                return Result.failure(IllegalArgumentException("Correo electrónico no válido."))
            }
            val docRef = employeeAccessCollection().document(cleanEmail)
            val existingSnap = runCatching { docRef.get().await() }.getOrNull()
            if (existingSnap != null && existingSnap.exists()) {
                val existingOwner = existingSnap.getString("ownerUserId").orEmpty()
                if (existingOwner == ownerUid) {
                    docRef.update(access.toUpdateMap()).await()
                }
            } else {
                docRef.set(access.toCreateMap(ownerUid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("UPSERT_ACCESS", "pos_employee_access/${access.employeeEmail}", e))
        }
    }

    suspend fun deleteEmployeeAccess(email: String): Result<Unit> {
        return try {
            val cleanEmail = PosEmployeeAccess.normalizeEmail(email)
            if (!PosEmployeeAccess.isValidEmail(cleanEmail)) return Result.success(Unit)
            employeeAccessCollection().document(cleanEmail).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("DELETE_ACCESS", "pos_employee_access/$email", e))
        }
    }
}
