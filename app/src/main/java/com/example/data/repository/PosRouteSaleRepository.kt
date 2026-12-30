package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.FirestoreOfflineConfig
import com.example.data.local.LocalPosSalesStore
import com.example.data.model.PosEmployeeAccess
import com.example.data.model.PosRouteSale
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * Offline-first Firestore repository for POS daily summaries and the Employee POS email
 * access directory (/pos_employee_access/{email}).
 *
 * Always targets the named Firestore database configured in R.string.firestore_database_id
 * with unlimited persistent disk caching enabled. Individual POS sales are stored locally
 * on-device via [LocalPosSalesStore]; only 1 daily summary document per (posKey, dateKey)
 * is written/updated in Firestore to minimize database storage & network writes.
 */
class PosRouteSaleRepository(
    context: Context,
    private val firestore: FirebaseFirestore = FirestoreOfflineConfig.getConfiguredFirestore(context),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val tag = "PosRouteSaleRepository"
    private val appContext = context.applicationContext
    private val localStore = LocalPosSalesStore(appContext)

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "Debes iniciar sesión para registrar ventas." }
        return uid
    }

    private fun salesCollection(ownerUid: String) =
        firestore.collection("users").document(ownerUid).collection("pos_route_sales")

    private fun employeeAccessCollection() =
        firestore.collection("pos_employee_access")

    private suspend fun <T> Task<T>.awaitWithOfflineSupport(timeoutMs: Long = 1500L): T? {
        val effectiveTimeout = if (FirestoreOfflineConfig.isCurrentlyOnline(appContext)) timeoutMs else 60L
        return withTimeoutOrNull(effectiveTimeout) {
            this@awaitWithOfflineSupport.await()
        }
    }

    private suspend fun documentExistsOfflineFirst(docRef: DocumentReference): Boolean {
        val cachedExists = try {
            docRef.get(Source.CACHE).await().exists()
        } catch (_: Exception) {
            false
        }
        if (cachedExists) return true
        if (!FirestoreOfflineConfig.isCurrentlyOnline(appContext)) return false
        return try {
            withTimeoutOrNull(1500L) { docRef.get(Source.SERVER).await() }?.exists() == true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun ensureNetworkEnabled() {
        try {
            withTimeoutOrNull(2000L) { firestore.enableNetwork().await() }
        } catch (_: Exception) {
        }
    }

    private fun handleFirestoreError(operation: String, path: String, error: Throwable): Exception {
        val uid = auth.currentUser?.uid ?: "null"
        Log.e(tag, "Firestore error [$operation] on $path (uid=$uid): ${error.message}")
        val friendly = when ((error as? FirebaseFirestoreException)?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Sin permisos para acceder o guardar ventas del punto de venta."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Sin conexión con el servidor. Los cambios se guardarán localmente."
            else ->
                "No se pudo completar la operación ($operation)."
        }
        return IllegalStateException(friendly, error)
    }

    /**
     * Admin observer: listens in real time (and from local cache when offline) to all POS
     * daily summary documents (plus any legacy individual documents).
     */
    fun observeAllRouteSales(ownerUid: String): Flow<List<PosRouteSale>> = callbackFlow {
        if (ownerUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "users/$ownerUid/pos_route_sales"
        val query = salesCollection(ownerUid)
            .orderBy("soldAtMillis", Query.Direction.DESCENDING)
            .limit(800L)

        // Emit local cache snapshot first when available so offline startup is instantaneous
        try {
            val cached = query.get(Source.CACHE).await()
            val cachedList = cached.documents.mapNotNull { doc ->
                runCatching {
                    doc.toObject(PosRouteSale::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.getOrNull()
            }
            if (cachedList.isNotEmpty()) {
                trySend(cachedList)
            }
        } catch (_: Exception) {
        }

        val listener = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                Log.w(tag, "Snapshot error on $path: ${error.message}")
                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    close(handleFirestoreError("LIST", path, error))
                }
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
        val query = salesCollection(ownerUid)
            .whereEqualTo("posKey", posKey)
            .limit(500L)

        try {
            val cached = query.get(Source.CACHE).await()
            val cachedList = cached.documents.mapNotNull { doc ->
                runCatching {
                    doc.toObject(PosRouteSale::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.getOrNull()
            }.sortedByDescending { it.soldAtMillis }
            if (cachedList.isNotEmpty()) {
                trySend(cachedList)
            }
        } catch (_: Exception) {
        }

        val listener = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                Log.w(tag, "Snapshot error on $path: ${error.message}")
                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    close(handleFirestoreError("LIST_POS", path, error))
                }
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

    /**
     * Upserts ONLY the single daily summary document (/users/{ownerUid}/pos_route_sales/summary_{posKey}_{dateKey})
     * for a Point of Sale. Works seamlessly offline (queued in Firestore persistent cache) and
     * automatically synchronizes in the background once connectivity returns.
     */
    suspend fun upsertDailySummaryForOwner(
        ownerUid: String,
        summarySale: PosRouteSale
    ): Result<PosRouteSale> {
        return try {
            requireUserId()
            require(ownerUid.isNotBlank()) { "Cuenta principal no válida." }
            val normalizedSummary = summarySale.copy(
                id = summarySale.id.ifBlank {
                    PosRouteSale.dailySummaryDocumentId(summarySale.posKey, summarySale.dateKey)
                },
                userId = ownerUid,
                dailySummaryEntry = true,
                lunchEntry = false,
                dayClosedEntry = false
            )
            val docRef = salesCollection(ownerUid).document(normalizedSummary.id)
            val existsAlready = documentExistsOfflineFirst(docRef)
            if (existsAlready) {
                try {
                    docRef.update(normalizedSummary.toDailySummaryUpdateMap()).awaitWithOfflineSupport()
                } catch (updateErr: FirebaseFirestoreException) {
                    if (updateErr.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(normalizedSummary.toCreateMap(ownerUid)).awaitWithOfflineSupport()
                    } else {
                        throw updateErr
                    }
                }
            } else {
                docRef.set(normalizedSummary.toCreateMap(ownerUid)).awaitWithOfflineSupport()
            }
            Result.success(normalizedSummary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("UPSERT_SUMMARY", "users/$ownerUid/pos_route_sales/${summarySale.id}", e))
        }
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
            val payload = sale.toCreateMap(ownerUid)
            salesCollection(ownerUid).document(saleId).set(payload).awaitWithOfflineSupport()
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
            salesCollection(ownerUid).document(saleId).delete().awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("DELETE", "users/$ownerUid/pos_route_sales/$saleId", e))
        }
    }

    /**
     * Atomically consolidates any legacy individual POS sales (> 7 days) into a single daily summary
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
                upsertDailySummaryForOwner(ownerUid, summarySale).getOrThrow()
            }

            cleanDeletes.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { docId ->
                    batch.delete(colRef.document(docId))
                }
                batch.commit().awaitWithOfflineSupport()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("CONSOLIDATE", "users/$ownerUid/pos_route_sales", e))
        }
    }

    /**
     * Offline-first real-time listener for a signed-in user checking whether their Google email
     * is registered as an active POS employee.
     * Emits the locally cached PosEmployeeAccess immediately when offline so employees can
     * launch and operate their POS terminal with zero internet once the day's quota was loaded.
     */
    fun observeMyEmployeeAccess(email: String?): Flow<PosEmployeeAccess?> = callbackFlow {
        val cleanEmail = PosEmployeeAccess.normalizeEmail(email)
        if (!PosEmployeeAccess.isValidEmail(cleanEmail)) {
            trySend(null)
            close()
            return@callbackFlow
        }

        val cachedLocal = localStore.loadCachedEmployeeAccess(cleanEmail)
        val isOnlineNow = FirestoreOfflineConfig.isCurrentlyOnline(appContext)
        if (cachedLocal != null) {
            trySend(cachedLocal)
        } else if (!isOnlineNow) {
            // Also check Firestore local cache before assuming Admin offline
            val firestoreCached = runCatching {
                employeeAccessCollection().document(cleanEmail).get(Source.CACHE).await()
            }.getOrNull()
            val parsedCached = if (firestoreCached != null && firestoreCached.exists()) {
                runCatching {
                    firestoreCached.toObject(PosEmployeeAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = firestoreCached.id)
                }.getOrNull()
            } else {
                null
            }
            trySend(parsedCached)
        }

        val listener = employeeAccessCollection()
            .document(cleanEmail)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "Employee access lookup for $cleanEmail returned: ${error.message}")
                    if (cachedLocal != null) {
                        trySend(cachedLocal)
                    } else {
                        trySend(null)
                    }
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    // Only clear cached access if snapshot is authoritative from server
                    val isFromCache = snapshot?.metadata?.isFromCache == true
                    if (!isFromCache) {
                        localStore.saveCachedEmployeeAccess(cleanEmail, null)
                        trySend(null)
                    } else if (cachedLocal == null) {
                        trySend(null)
                    }
                    return@addSnapshotListener
                }
                val parsed = runCatching {
                    snapshot.toObject(PosEmployeeAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = snapshot.id)
                }.getOrNull()
                if (parsed != null) {
                    localStore.saveCachedEmployeeAccess(cleanEmail, parsed)
                }
                trySend(parsed)
            }
        awaitClose { listener.remove() }
    }

    suspend fun listOwnerEmployeeAccess(ownerUid: String): Result<List<PosEmployeeAccess>> {
        return try {
            if (ownerUid.isBlank()) return Result.success(emptyList())
            val query = employeeAccessCollection().whereEqualTo("ownerUserId", ownerUid)
            val snap = if (FirestoreOfflineConfig.isCurrentlyOnline(appContext)) {
                withTimeoutOrNull(3000L) { query.get().await() }
                    ?: runCatching { query.get(Source.CACHE).await() }.getOrNull()
            } else {
                runCatching { query.get(Source.CACHE).await() }.getOrNull()
            }
            val list = snap?.documents?.mapNotNull { doc ->
                runCatching {
                    doc.toObject(PosEmployeeAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.getOrNull()
            }.orEmpty()
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("LIST_ACCESS", "pos_employee_access", e))
        }
    }

    /**
     * Upserts a PosEmployeeAccess document obeying strict create vs update security rules
     * (preserving immutable createdAt on updates) with full offline cache support.
     */
    suspend fun upsertEmployeeAccess(ownerUid: String, access: PosEmployeeAccess): Result<Unit> {
        return try {
            val cleanEmail = PosEmployeeAccess.normalizeEmail(access.employeeEmail)
            if (!PosEmployeeAccess.isValidEmail(cleanEmail)) {
                return Result.failure(IllegalArgumentException("Correo electrónico no válido."))
            }
            val docRef = employeeAccessCollection().document(cleanEmail)
            val cachedSnap = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
            val serverSnap = if (cachedSnap == null || !cachedSnap.exists()) {
                if (FirestoreOfflineConfig.isCurrentlyOnline(appContext)) {
                    withTimeoutOrNull(1500L) { docRef.get().await() }
                } else {
                    null
                }
            } else {
                cachedSnap
            }
            if (serverSnap != null && serverSnap.exists()) {
                val existingOwner = serverSnap.getString("ownerUserId").orEmpty()
                if (existingOwner == ownerUid) {
                    docRef.update(access.toUpdateMap()).awaitWithOfflineSupport()
                }
            } else {
                docRef.set(access.toCreateMap(ownerUid)).awaitWithOfflineSupport()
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
            employeeAccessCollection().document(cleanEmail).delete().awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError("DELETE_ACCESS", "pos_employee_access/$email", e))
        }
    }
}
