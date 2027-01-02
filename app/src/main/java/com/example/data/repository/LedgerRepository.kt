package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AccountTransfer
import com.example.data.model.CategoryType
import com.example.data.model.FinancialAccount
import com.example.data.model.FlexiblePaymentFrequency
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerTransaction
import com.example.data.model.ContributionStatus
import com.example.data.model.PaymentContribution
import com.example.data.model.PaymentNonWorkingDay
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentPlanReceipt
import com.example.data.model.PaymentPlanStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.PointOfSale
import com.example.data.model.ProductionPreset
import com.example.data.model.AguinaldoContribution
import com.example.data.model.EmployeeRecord
import com.example.data.model.TransactionType
import com.example.data.model.VehicleRecord
import com.example.data.local.FirestoreOfflineConfig
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

class LedgerRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirestoreOfflineConfig.getConfiguredFirestore(context)
    )

    companion object {
        fun enableOfflinePersistenceSafely(firestore: FirebaseFirestore) {
            FirestoreOfflineConfig.applyUnlimitedPersistentCache(firestore)
        }
    }

    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    /**
     * Awaits a Firestore write task when online, or resolves almost immediately once queued in
     * Firestore's persistent local SQLite cache when offline. Firestore automatically synchronizes
     * all queued writes in the background as soon as connectivity returns without blocking the UI.
     */
    private suspend fun <T> Task<T>.awaitWithOfflineSupport(timeoutMs: Long = 1500L): T? {
        val effectiveTimeout = if (FirestoreOfflineConfig.isCurrentlyOnline()) timeoutMs else 60L
        return withTimeoutOrNull(effectiveTimeout) {
            this@awaitWithOfflineSupport.await()
        }
    }

    /**
     * Cache-first existence check that NEVER stalls or falsely returns false when offline.
     * Prevents offline upserts on existing documents from falling through to set(toCreateMap)
     * and failing immutable createdAt rules on reconnect.
     */
    private suspend fun documentExistsOfflineFirst(
        docRef: DocumentReference,
        knownExists: Boolean = false
    ): Boolean {
        if (knownExists) return true
        val cachedExists = try {
            docRef.get(Source.CACHE).await().exists()
        } catch (_: Exception) {
            false
        }
        if (cachedExists) return true
        if (!FirestoreOfflineConfig.isCurrentlyOnline()) return false
        return try {
            withTimeoutOrNull(1500L) { docRef.get(Source.SERVER).await() }?.exists() == true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Non-blocking trigger called when connectivity is restored so Firestore immediately
     * flushes any queued offline writes in the background.
     */
    suspend fun ensureNetworkEnabled() {
        try {
            withTimeoutOrNull(2000L) { db.enableNetwork().await() }
        } catch (_: Exception) {
        }
    }

    data class CloudSyncSnapshot(
        val transactions: List<LedgerTransaction> = emptyList(),
        val categories: List<LedgerCategory> = emptyList(),
        val pointsOfSale: List<PointOfSale> = emptyList(),
        val investmentProducts: List<InvestmentProduct> = emptyList(),
        val paymentPlans: List<PaymentPlan> = emptyList(),
        val paymentContributions: List<PaymentContribution> = emptyList(),
        val financialAccounts: List<FinancialAccount> = emptyList(),
        val accountTransfers: List<AccountTransfer> = emptyList()
    )

    private fun parseTransactionDocument(doc: DocumentSnapshot, fallbackUserId: String): LedgerTransaction? {
        if (!doc.exists()) return null
        return try {
            val raw = doc.toObject(
                LedgerTransaction::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            if (raw != null) {
                val effectiveDate = if (raw.dateMillis > 0L) {
                    raw.dateMillis
                } else {
                    raw.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                }
                val (computedYear, computedWeek) = LedgerTransaction.computeYearAndWeek(effectiveDate)
                raw.copy(
                    id = doc.id,
                    userId = raw.userId.ifBlank { fallbackUserId },
                    dateMillis = effectiveDate,
                    year = if (raw.year in 1970L..2100L) raw.year else computedYear,
                    weekOfYear = if (raw.weekOfYear in 1L..53L) raw.weekOfYear else computedWeek
                )
            } else {
                null
            }
        } catch (_: Exception) {
            try {
                val data = doc.data ?: return null
                val dateMillis = (data["dateMillis"] as? Number)?.toLong()
                    ?: doc.getTimestamp("createdAt")?.toDate()?.time
                    ?: System.currentTimeMillis()
                val (computedYear, computedWeek) = LedgerTransaction.computeYearAndWeek(dateMillis)
                LedgerTransaction(
                    id = doc.id,
                    userId = (data["userId"] as? String)?.ifBlank { fallbackUserId } ?: fallbackUserId,
                    type = (data["type"] as? String) ?: TransactionType.INCOME.name,
                    dateMillis = dateMillis,
                    year = (data["year"] as? Number)?.toLong()?.takeIf { it in 1970L..2100L } ?: computedYear,
                    weekOfYear = (data["weekOfYear"] as? Number)?.toLong()?.takeIf { it in 1L..53L } ?: computedWeek,
                    category = (data["category"] as? String) ?: "General",
                    categoryType = (data["categoryType"] as? String) ?: CategoryType.CUSTOM.name,
                    amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
                    grossAmount = (data["grossAmount"] as? Number)?.toDouble() ?: 0.0,
                    deductedExpenseAmount = (data["deductedExpenseAmount"] as? Number)?.toDouble() ?: 0.0,
                    gorditasSold = (data["gorditasSold"] as? Number)?.toLong() ?: 0L,
                    posId = (data["posId"] as? String).orEmpty(),
                    posName = (data["posName"] as? String).orEmpty(),
                    posUnitPrice = (data["posUnitPrice"] as? Number)?.toDouble() ?: 0.0,
                    linkedExpenseReason = (data["linkedExpenseReason"] as? String).orEmpty(),
                    linkedExpenseId = (data["linkedExpenseId"] as? String).orEmpty(),
                    productId = (data["productId"] as? String).orEmpty(),
                    productName = (data["productName"] as? String).orEmpty(),
                    productUnit = (data["productUnit"] as? String).orEmpty(),
                    productQuantity = (data["productQuantity"] as? Number)?.toDouble() ?: 0.0,
                    productUnitPrice = (data["productUnitPrice"] as? Number)?.toDouble() ?: 0.0,
                    paymentStatus = (data["paymentStatus"] as? String) ?: PaymentStatus.PAID.name,
                    reason = (data["reason"] as? String).orEmpty(),
                    details = (data["details"] as? String).orEmpty(),
                    vehicleId = (data["vehicleId"] as? String).orEmpty(),
                    vehicleName = (data["vehicleName"] as? String).orEmpty(),
                    createdAt = doc.getTimestamp("createdAt"),
                    updatedAt = doc.getTimestamp("updatedAt")
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun parseCategoryDocument(doc: DocumentSnapshot, fallbackUserId: String): LedgerCategory? {
        if (!doc.exists()) return null
        return try {
            doc.toObject(
                LedgerCategory::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(id = doc.id, userId = fallbackUserId)
        } catch (_: Exception) {
            null
        }
    }

    private fun parsePosDocument(doc: DocumentSnapshot, fallbackUserId: String): PointOfSale? {
        if (!doc.exists()) return null
        return try {
            val data = doc.data
            val parsedActive = (data?.get("isActive") as? Boolean)
                ?: (data?.get("active") as? Boolean)
                ?: true
            doc.toObject(
                PointOfSale::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(id = doc.id, userId = fallbackUserId, isActive = parsedActive)
        } catch (_: Exception) {
            try {
                val data = doc.data ?: return null
                PointOfSale(
                    id = doc.id,
                    userId = fallbackUserId,
                    name = (data["name"] as? String).orEmpty(),
                    sellingPrice = (data["sellingPrice"] as? Number)?.toDouble() ?: 0.0,
                    isActive = (data["isActive"] as? Boolean) ?: (data["active"] as? Boolean) ?: true,
                    createdAt = doc.getTimestamp("createdAt"),
                    updatedAt = doc.getTimestamp("updatedAt")
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun parseEmployeeDocument(doc: DocumentSnapshot, fallbackUserId: String): EmployeeRecord? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        val rawJson = (data["attendanceJson"] as? String).orEmpty()
        val parsedActive = (data["isActive"] as? Boolean)
            ?: (data["active"] as? Boolean)
            ?: EmployeeRecord.parseBooleanMeta(rawJson, "__ACTIVE", defaultValue = true)
        return try {
            val obj = doc.toObject(
                EmployeeRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            obj?.copy(
                id = doc.id,
                userId = obj.userId.ifBlank { fallbackUserId },
                isActive = parsedActive
            )?.normalized()
        } catch (_: Exception) {
            try {
                val posName = (data["assignedPosName"] as? String).orEmpty()
                EmployeeRecord(
                    id = doc.id,
                    userId = (data["userId"] as? String)?.ifBlank { fallbackUserId } ?: fallbackUserId,
                    name = (data["name"] as? String).orEmpty(),
                    role = (data["role"] as? String)?.ifBlank { "Operativo" } ?: "Operativo",
                    phone = (data["phone"] as? String).orEmpty(),
                    baseSalary = (data["baseSalary"] as? Number)?.toDouble() ?: 0.0,
                    dailySalary = (data["dailySalary"] as? Number)?.toDouble() ?: 0.0,
                    paymentFrequency = (data["paymentFrequency"] as? String)?.ifBlank { "WEEKLY" } ?: "WEEKLY",
                    assignedPosName = posName,
                    attendanceJson = rawJson,
                    isActive = parsedActive,
                    assignedPointOfSale = posName,
                    createdAt = doc.getTimestamp("createdAt"),
                    updatedAt = doc.getTimestamp("updatedAt")
                ).normalized()
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun parseProductDocument(doc: DocumentSnapshot, fallbackUserId: String): InvestmentProduct? {
        if (!doc.exists()) return null
        return try {
            val prod = doc.toObject(
                InvestmentProduct::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            prod?.copy(
                id = doc.id,
                userId = prod.userId.ifBlank { fallbackUserId },
                category = prod.category.trim().ifBlank { "Inversión" }
            )
        } catch (_: Exception) {
            try {
                val data = doc.data ?: return null
                InvestmentProduct(
                    id = doc.id,
                    userId = fallbackUserId,
                    name = (data["name"] as? String).orEmpty(),
                    unit = (data["unit"] as? String)?.ifBlank { "kg" } ?: "kg",
                    pricePerUnit = (data["pricePerUnit"] as? Number)?.toDouble() ?: 0.0,
                    category = (data["category"] as? String)?.trim()?.ifBlank { "Inversión" } ?: "Inversión",
                    createdAt = doc.getTimestamp("createdAt"),
                    updatedAt = doc.getTimestamp("updatedAt")
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun parsePaymentPlanDocument(doc: DocumentSnapshot, fallbackUserId: String): PaymentPlan? {
        if (!doc.exists()) return null
        return try {
            doc.toObject(
                PaymentPlan::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.let { plan ->
                plan.copy(
                    id = doc.id,
                    userId = plan.userId.ifBlank { fallbackUserId },
                    displayLabel = plan.displayLabel
                        .ifBlank {
                            if (plan.isRecurring && plan.totalInstallments > 1L) {
                                PaymentPlan.formatInstallmentLabel(
                                    plan.name,
                                    plan.installmentNumber.toInt(),
                                    plan.totalInstallments.toInt()
                                )
                            } else {
                                plan.name.trim()
                            }
                        }
                        .replace(" & [", " [")
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseContributionDocument(doc: DocumentSnapshot, fallbackUserId: String): PaymentContribution? {
        if (!doc.exists()) return null
        return try {
            doc.toObject(
                PaymentContribution::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(id = doc.id, userId = fallbackUserId)
        } catch (_: Exception) {
            null
        }
    }

    private fun parseAccountDocument(doc: DocumentSnapshot, fallbackUserId: String): FinancialAccount? {
        if (!doc.exists()) return null
        return try {
            doc.toObject(
                FinancialAccount::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(id = doc.id, userId = fallbackUserId)
        } catch (_: Exception) {
            null
        }
    }

    private fun parseTransferDocument(doc: DocumentSnapshot, fallbackUserId: String): AccountTransfer? {
        if (!doc.exists()) return null
        return try {
            doc.toObject(
                AccountTransfer::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(id = doc.id, userId = fallbackUserId)
        } catch (_: Exception) {
            null
        }
    }

    // --- REALTIME STREAMS ---

    fun observeHasPendingWrites(userId: String = auth.currentUser?.uid.orEmpty()): Flow<Boolean> = flow {
        val targetUid = userId.ifBlank { "unauthenticated" }
        val userDoc = db.collection("users").document(targetUid)
        fun pendingFlow(col: String): Flow<Boolean> = userDoc.collection(col)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snap -> snap.metadata.hasPendingWrites() }
            .catch { emit(false) }

        emitAll(
            combine(
                pendingFlow("transactions"),
                pendingFlow("payment_plans"),
                pendingFlow("payment_contributions"),
                pendingFlow("accounts"),
                pendingFlow("account_transfers")
            ) { txPending, plansPending, contribsPending, accPending, trfPending ->
                txPending || plansPending || contribsPending || accPending || trfPending
            }.distinctUntilChanged()
        )
    }.flowOn(Dispatchers.IO)

    fun observeTransactions(userId: String = auth.currentUser?.uid.orEmpty()): Flow<List<LedgerTransaction>> = flow {
        val targetUid = userId.ifBlank { "unauthenticated" }
        val path = "users/$targetUid/transactions"
        val colRef = db.collection("users").document(targetUid).collection("transactions")
        emitAll(
            colRef
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        parseTransactionDocument(doc, targetUid)
                    }.sortedWith(
                        compareByDescending<LedgerTransaction> { it.dateMillis }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    val cached = try {
                        colRef.get(Source.CACHE).await().documents.mapNotNull { doc ->
                            parseTransactionDocument(doc, targetUid)
                        }.sortedWith(
                            compareByDescending<LedgerTransaction> { it.dateMillis }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                    } catch (_: Exception) {
                        emptyList()
                    }
                    if (cached.isNotEmpty()) {
                        emit(cached)
                    } else {
                        throw error
                    }
                }
        )
    }.flowOn(Dispatchers.IO)

    fun observeCategories(userId: String = auth.currentUser?.uid.orEmpty()): Flow<List<LedgerCategory>> = flow {
        val targetUid = userId.ifBlank { "unauthenticated" }
        val path = "users/$targetUid/categories"
        val colRef = db.collection("users").document(targetUid).collection("categories")
        emitAll(
            colRef
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        parseCategoryDocument(doc, targetUid)
                    }.sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    val cached = try {
                        colRef.get(Source.CACHE).await().documents.mapNotNull { doc ->
                            parseCategoryDocument(doc, targetUid)
                        }.sortedBy { it.name.lowercase() }
                    } catch (_: Exception) {
                        emptyList()
                    }
                    if (cached.isNotEmpty()) emit(cached) else throw error
                }
        )
    }.flowOn(Dispatchers.IO)

    fun observePointsOfSale(userId: String = auth.currentUser?.uid.orEmpty()): Flow<List<PointOfSale>> = flow {
        val targetUid = userId.ifBlank { "unauthenticated" }
        val path = "users/$targetUid/points_of_sale"
        val colRef = db.collection("users").document(targetUid).collection("points_of_sale")
        emitAll(
            colRef
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        parsePosDocument(doc, targetUid)
                    }.sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    val cached = try {
                        colRef.get(Source.CACHE).await().documents.mapNotNull { doc ->
                            parsePosDocument(doc, targetUid)
                        }.sortedBy { it.name.lowercase() }
                    } catch (_: Exception) {
                        emptyList()
                    }
                    if (cached.isNotEmpty()) emit(cached) else throw error
                }
        )
    }.flowOn(Dispatchers.IO)

    fun observeInvestmentProducts(userId: String = auth.currentUser?.uid.orEmpty()): Flow<List<InvestmentProduct>> = flow {
        val targetUid = userId.ifBlank { "unauthenticated" }
        val path = "users/$targetUid/investment_products"
        val colRef = db.collection("users").document(targetUid).collection("investment_products")
        emitAll(
            colRef
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        parseProductDocument(doc, targetUid)
                    }.sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    val cached = try {
                        colRef.get(Source.CACHE).await().documents.mapNotNull { doc ->
                            parseProductDocument(doc, targetUid)
                        }.sortedBy { it.name.lowercase() }
                    } catch (_: Exception) {
                        emptyList()
                    }
                    if (cached.isNotEmpty()) emit(cached) else throw error
                }
        )
    }.flowOn(Dispatchers.IO)

    fun observePaymentPlans(userId: String = auth.currentUser?.uid.orEmpty()): Flow<List<PaymentPlan>> = flow {
        val targetUid = userId.ifBlank { "unauthenticated" }
        val path = "users/$targetUid/payment_plans"
        val colRef = db.collection("users").document(targetUid).collection("payment_plans")
        emitAll(
            colRef
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        parsePaymentPlanDocument(doc, targetUid)
                    }.sortedWith(
                        compareBy<PaymentPlan> { it.dueDateMillis }
                            .thenBy { it.installmentNumber }
                    )
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    val cached = try {
                        colRef.get(Source.CACHE).await().documents.mapNotNull { doc ->
                            parsePaymentPlanDocument(doc, targetUid)
                        }.sortedWith(
                            compareBy<PaymentPlan> { it.dueDateMillis }
                                .thenBy { it.installmentNumber }
                        )
                    } catch (_: Exception) {
                        emptyList()
                    }
                    if (cached.isNotEmpty()) emit(cached) else throw error
                }
        )
    }.flowOn(Dispatchers.IO)

    fun observePaymentContributions(userId: String = auth.currentUser?.uid.orEmpty()): Flow<List<PaymentContribution>> = flow {
        val targetUid = userId.ifBlank { "unauthenticated" }
        val path = "users/$targetUid/payment_contributions"
        val colRef = db.collection("users").document(targetUid).collection("payment_contributions")
        emitAll(
            colRef
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        parseContributionDocument(doc, targetUid)
                    }.sortedWith(
                        compareByDescending<PaymentContribution> { it.dateMillis }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    val cached = try {
                        colRef.get(Source.CACHE).await().documents.mapNotNull { doc ->
                            parseContributionDocument(doc, targetUid)
                        }.sortedWith(
                            compareByDescending<PaymentContribution> { it.dateMillis }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                    } catch (_: Exception) {
                        emptyList()
                    }
                    if (cached.isNotEmpty()) emit(cached) else throw error
                }
        )
    }.flowOn(Dispatchers.IO)

    fun observeFinancialAccounts(userId: String = auth.currentUser?.uid.orEmpty()): Flow<List<FinancialAccount>> = flow {
        val targetUid = userId.ifBlank { "unauthenticated" }
        val path = "users/$targetUid/accounts"
        val colRef = db.collection("users").document(targetUid).collection("accounts")
        emitAll(
            colRef
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        parseAccountDocument(doc, targetUid)
                    }.sortedWith(
                        compareBy<FinancialAccount> { it.sortOrder }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    val cached = try {
                        colRef.get(Source.CACHE).await().documents.mapNotNull { doc ->
                            parseAccountDocument(doc, targetUid)
                        }.sortedWith(
                            compareBy<FinancialAccount> { it.sortOrder }
                                .thenBy { it.name.lowercase() }
                        )
                    } catch (_: Exception) {
                        emptyList()
                    }
                    if (cached.isNotEmpty()) emit(cached) else throw error
                }
        )
    }.flowOn(Dispatchers.IO)

    fun observeAccountTransfers(userId: String = auth.currentUser?.uid.orEmpty()): Flow<List<AccountTransfer>> = flow {
        val targetUid = userId.ifBlank { "unauthenticated" }
        val path = "users/$targetUid/account_transfers"
        val colRef = db.collection("users").document(targetUid).collection("account_transfers")
        emitAll(
            colRef
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        parseTransferDocument(doc, targetUid)
                    }.sortedWith(
                        compareByDescending<AccountTransfer> { it.dateMillis }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    val cached = try {
                        colRef.get(Source.CACHE).await().documents.mapNotNull { doc ->
                            parseTransferDocument(doc, targetUid)
                        }.sortedWith(
                            compareByDescending<AccountTransfer> { it.dateMillis }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                    } catch (_: Exception) {
                        emptyList()
                    }
                    if (cached.isNotEmpty()) emit(cached) else throw error
                }
        )
    }.flowOn(Dispatchers.IO)

    /**
     * Actively synchronizes with Firestore cloud + local cache and merges all user collections,
     * ensuring no movement, payment plan, contribution, or account record is ever lost or hidden.
     */
    suspend fun syncAndRecoverAllUserData(userId: String = auth.currentUser?.uid.orEmpty()): Result<CloudSyncSnapshot> {
        val targetUid = userId.ifBlank { auth.currentUser?.uid.orEmpty() }
        if (targetUid.isBlank()) {
            return Result.failure(IllegalStateException("Usuario no autenticado."))
        }
        return try {
            try {
                db.enableNetwork().awaitWithOfflineSupport(2500L)
            } catch (_: Exception) {
            }
            try {
                db.waitForPendingWrites().awaitWithOfflineSupport(2000L)
            } catch (_: Exception) {
            }

            val userDoc = db.collection("users").document(targetUid)

            suspend fun <T> fetchMergedCollection(
                collectionName: String,
                idSelector: (T) -> String,
                parser: (DocumentSnapshot) -> T?
            ): List<T> {
                val colRef = userDoc.collection(collectionName)
                val mergedById = LinkedHashMap<String, T>()

                // 1. Read local cache first so any offline-created movements are preserved
                try {
                    val cacheSnap = withTimeoutOrNull(2500L) { colRef.get(Source.CACHE).await() }
                    cacheSnap?.documents?.forEach { doc ->
                        parser(doc)?.let { item -> mergedById[idSelector(item)] = item }
                    }
                } catch (_: Exception) {
                }

                // 2. Read authoritative server documents (or default if offline)
                try {
                    val serverSnap = withTimeoutOrNull(6000L) { colRef.get(Source.SERVER).await() }
                        ?: withTimeoutOrNull(3000L) { colRef.get(Source.DEFAULT).await() }
                    serverSnap?.documents?.forEach { doc ->
                        parser(doc)?.let { item -> mergedById[idSelector(item)] = item }
                    }
                } catch (_: Exception) {
                    try {
                        val defaultSnap = withTimeoutOrNull(3000L) { colRef.get(Source.DEFAULT).await() }
                        defaultSnap?.documents?.forEach { doc ->
                            parser(doc)?.let { item -> mergedById[idSelector(item)] = item }
                        }
                    } catch (_: Exception) {
                    }
                }

                return mergedById.values.toList()
            }

            val transactions = fetchMergedCollection("transactions", { it.id }) {
                parseTransactionDocument(it, targetUid)
            }.sortedWith(
                compareByDescending<LedgerTransaction> { it.dateMillis }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )

            val categories = fetchMergedCollection("categories", { it.id }) {
                parseCategoryDocument(it, targetUid)
            }.sortedBy { it.name.lowercase() }

            val pointsOfSale = fetchMergedCollection("points_of_sale", { it.id }) {
                parsePosDocument(it, targetUid)
            }.sortedBy { it.name.lowercase() }

            val investmentProducts = fetchMergedCollection("investment_products", { it.id }) {
                parseProductDocument(it, targetUid)
            }.sortedBy { it.name.lowercase() }

            val paymentPlans = fetchMergedCollection("payment_plans", { it.id }) {
                parsePaymentPlanDocument(it, targetUid)
            }.sortedWith(
                compareBy<PaymentPlan> { it.dueDateMillis }
                    .thenBy { it.installmentNumber }
            )

            val paymentContributions = fetchMergedCollection("payment_contributions", { it.id }) {
                parseContributionDocument(it, targetUid)
            }.sortedWith(
                compareByDescending<PaymentContribution> { it.dateMillis }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )

            val financialAccounts = fetchMergedCollection("accounts", { it.id }) {
                parseAccountDocument(it, targetUid)
            }.sortedWith(
                compareBy<FinancialAccount> { it.sortOrder }
                    .thenBy { it.name.lowercase() }
            )

            val accountTransfers = fetchMergedCollection("account_transfers", { it.id }) {
                parseTransferDocument(it, targetUid)
            }.sortedWith(
                compareByDescending<AccountTransfer> { it.dateMillis }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )

            Result.success(
                CloudSyncSnapshot(
                    transactions = transactions,
                    categories = categories,
                    pointsOfSale = pointsOfSale,
                    investmentProducts = investmentProducts,
                    paymentPlans = paymentPlans,
                    paymentContributions = paymentContributions,
                    financialAccounts = financialAccounts,
                    accountTransfers = accountTransfers
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- READ OPERATIONS ---

    suspend fun getTransactionById(ownerUserId: String, transactionId: String): Result<LedgerTransaction?> {
        val docRef = db.collection("users").document(ownerUserId)
            .collection("transactions").document(transactionId)
        return try {
            val snap = docRef.get().await()
            Result.success(
                snap.toObject(
                    LedgerTransaction::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    // --- WRITE OPERATIONS ---

    /**
     * Adds an Income or Expense transaction.
     * If a Point of Sale income has a point expense deduction (> 0.0), this method
     * atomically writes both the INCOME entry and the synchronized EXPENSE entry
     * to the expense log in a single Firestore batch!
     */
    suspend fun addTransactionWithSync(transaction: LedgerTransaction): Result<String> {
        val uid = requireUserId()
        val txCollection = db.collection("users").document(uid).collection("transactions")
        val primaryId = transaction.id.ifBlank { UUID.randomUUID().toString() }
        val primaryRef = txCollection.document(primaryId)

        val (year, week) = LedgerTransaction.computeYearAndWeek(transaction.dateMillis)
        val hasPosExpense = transaction.type == TransactionType.INCOME.name &&
            transaction.categoryType == CategoryType.POS.name &&
            transaction.deductedExpenseAmount > 0.0

        val syncedExpenseId = if (hasPosExpense) {
            transaction.linkedExpenseId.ifBlank { UUID.randomUUID().toString() }
        } else {
            ""
        }
        val normalizedPrimary = transaction.copy(
            id = primaryId,
            userId = uid,
            year = year,
            weekOfYear = week,
            linkedExpenseId = syncedExpenseId
        )

        return try {
            val batch = db.batch()
            batch.set(primaryRef, normalizedPrimary.toCreateMap(uid))

            if (hasPosExpense) {
                val expenseRef = txCollection.document(syncedExpenseId)
                val rawExpenseReason = transaction.linkedExpenseReason.ifBlank {
                    "Point Expense (${transaction.posName})"
                }
                val isTaxiExpense = rawExpenseReason.contains("taxi", ignoreCase = true)
                val expenseCategory = if (isTaxiExpense) "Transporte" else "POS: ${transaction.posName}"
                val expenseCategoryType = if (isTaxiExpense) CategoryType.CUSTOM.name else CategoryType.POS.name
                val expenseReason = if (isTaxiExpense) "Taxi" else rawExpenseReason
                val syncedExpense = LedgerTransaction(
                    id = syncedExpenseId,
                    userId = uid,
                    type = TransactionType.EXPENSE.name,
                    dateMillis = transaction.dateMillis,
                    year = year,
                    weekOfYear = week,
                    category = expenseCategory,
                    categoryType = expenseCategoryType,
                    amount = transaction.deductedExpenseAmount,
                    grossAmount = transaction.deductedExpenseAmount,
                    deductedExpenseAmount = 0.0,
                    gorditasSold = 0L,
                    posId = transaction.posId,
                    posName = transaction.posName,
                    posUnitPrice = transaction.posUnitPrice,
                    linkedExpenseReason = expenseReason,
                    linkedExpenseId = primaryId,
                    paymentStatus = PaymentStatus.PAID.name,
                    reason = expenseReason,
                    details = "Auto-synced deduction from ${transaction.posName} (${transaction.gorditasSold} gorditas sold)"
                )
                batch.set(expenseRef, syncedExpense.toCreateMap(uid))
            }

            batch.commit().awaitWithOfflineSupport()
            Result.success(primaryId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, primaryRef.path)
            Result.failure(e)
        }
    }

    /**
     * Commits multiple transactions atomically in Firestore batches (up to 400 per batch)
     * so bulk sales migrations complete in a single fast operation without sequential delays.
     */
    suspend fun batchUpsertTransactions(transactions: List<LedgerTransaction>): Result<Int> {
        if (transactions.isEmpty()) return Result.success(0)
        val uid = requireUserId()
        val txCollection = db.collection("users").document(uid).collection("transactions")
        return try {
            for (chunk in transactions.chunked(400)) {
                val batch = db.batch()
                for (tx in chunk) {
                    val primaryId = tx.id.ifBlank { UUID.randomUUID().toString() }
                    val primaryRef = txCollection.document(primaryId)
                    val (year, week) = LedgerTransaction.computeYearAndWeek(tx.dateMillis)
                    val normalized = tx.copy(
                        id = primaryId,
                        userId = uid,
                        year = year,
                        weekOfYear = week
                    )
                    batch.set(primaryRef, normalized.toCreateMap(uid))
                }
                batch.commit().awaitWithOfflineSupport()
            }
            Result.success(transactions.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/transactions")
            Result.failure(e)
        }
    }

    /**
     * Updates a Pending investment expense to Paid status.
     */
    suspend fun markInvestmentAsPaid(transactionId: String): Result<Unit> {
        val uid = requireUserId()
        require(transactionId.isNotBlank()) { "Transaction ID must not be blank" }
        val docRef = db.collection("users").document(uid)
            .collection("transactions").document(transactionId)
        return try {
            docRef.update(
                mapOf(
                    "paymentStatus" to PaymentStatus.PAID.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Marks multiple pending expenses/investments as PAID in chunked Firestore WriteBatches.
     */
    suspend fun markInvestmentsAsPaidBatch(transactionIds: List<String>): Result<Unit> {
        val uid = requireUserId()
        val uniqueIds = transactionIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (uniqueIds.isEmpty()) return Result.success(Unit)
        val txCollection = db.collection("users").document(uid).collection("transactions")
        return try {
            val payload = mapOf(
                "paymentStatus" to PaymentStatus.PAID.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            uniqueIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { txId ->
                    batch.update(txCollection.document(txId), payload)
                }
                batch.commit().awaitWithOfflineSupport()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, txCollection.path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(transaction: LedgerTransaction): Result<Unit> {
        val uid = requireUserId()
        require(transaction.id.isNotBlank()) { "Transaction ID must not be blank" }
        val txCollection = db.collection("users").document(uid).collection("transactions")
        val primaryRef = txCollection.document(transaction.id)
        return try {
            // Delete the target transaction
            primaryRef.delete().awaitWithOfflineSupport()

            // If it had an associated auto-synced expense, delete it if present
            if (transaction.linkedExpenseId.isNotBlank() &&
                transaction.type == TransactionType.INCOME.name
            ) {
                try {
                    txCollection.document(transaction.linkedExpenseId).delete().awaitWithOfflineSupport()
                } catch (_: Exception) {
                    // Safe ignore if the linked document was already removed
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, primaryRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransactionsBatch(transactions: List<LedgerTransaction>): Result<Unit> {
        val uid = requireUserId()
        val validTransactions = transactions.filter { it.id.isNotBlank() }.distinctBy { it.id }
        if (validTransactions.isEmpty()) return Result.success(Unit)
        val txCollection = db.collection("users").document(uid).collection("transactions")
        val docIdsToDelete = buildSet {
            validTransactions.forEach { tx ->
                add(tx.id)
                if (tx.linkedExpenseId.isNotBlank() && tx.type == TransactionType.INCOME.name) {
                    add(tx.linkedExpenseId)
                }
            }
        }.toList()
        return try {
            docIdsToDelete.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { docId ->
                    batch.delete(txCollection.document(docId))
                }
                batch.commit().awaitWithOfflineSupport()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, txCollection.path)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(transaction: LedgerTransaction): Result<Unit> {
        val uid = requireUserId()
        require(transaction.id.isNotBlank()) { "Transaction ID must not be blank" }
        val txCollection = db.collection("users").document(uid).collection("transactions")
        val docRef = txCollection.document(transaction.id)
        val (year, week) = LedgerTransaction.computeYearAndWeek(transaction.dateMillis)

        val isPos = transaction.type == TransactionType.INCOME.name &&
            (transaction.categoryType == CategoryType.POS.name || transaction.posName.isNotBlank() || transaction.posId.isNotBlank())

        val resolvedCategoryType = when {
            isPos -> CategoryType.POS.name
            transaction.categoryType == CategoryType.INVESTMENT.name || transaction.productName.isNotBlank() || transaction.productId.isNotBlank() -> CategoryType.INVESTMENT.name
            transaction.categoryType.isNotBlank() -> transaction.categoryType
            else -> CategoryType.CUSTOM.name
        }

        val hasPosExpense = isPos && transaction.deductedExpenseAmount > 0.0

        return try {
            // Retrieve existing transaction from Firestore to check original linkedExpenseId
            val existingIncomeDoc = docRef.get().awaitWithOfflineSupport()
            val existingLinkedExpenseId = if (existingIncomeDoc?.exists() == true) {
                existingIncomeDoc.getString("linkedExpenseId").orEmpty()
            } else ""
            val existingDeductedAmount = if (existingIncomeDoc?.exists() == true) {
                existingIncomeDoc.getDouble("deductedExpenseAmount") ?: 0.0
            } else 0.0

            val targetExpenseId = when {
                existingLinkedExpenseId.isNotBlank() -> existingLinkedExpenseId
                transaction.linkedExpenseId.isNotBlank() -> transaction.linkedExpenseId
                else -> UUID.randomUUID().toString()
            }

            val syncedExpenseId = if (hasPosExpense) targetExpenseId else ""

            val batch = db.batch()
            val updateFields = linkedMapOf<String, Any>(
                "dateMillis" to transaction.dateMillis,
                "year" to year,
                "weekOfYear" to week,
                "category" to transaction.category,
                "categoryType" to resolvedCategoryType,
                "amount" to transaction.amount,
                "grossAmount" to transaction.grossAmount,
                "deductedExpenseAmount" to (if (hasPosExpense) transaction.deductedExpenseAmount else 0.0),
                "gorditasSold" to transaction.gorditasSold,
                "posId" to transaction.posId,
                "posName" to transaction.posName,
                "posUnitPrice" to transaction.posUnitPrice,
                "linkedExpenseReason" to (if (hasPosExpense) transaction.linkedExpenseReason else ""),
                "linkedExpenseId" to syncedExpenseId,
                "productId" to transaction.productId,
                "productName" to transaction.productName,
                "productUnit" to transaction.productUnit,
                "productQuantity" to transaction.productQuantity,
                "productUnitPrice" to transaction.productUnitPrice,
                "paymentStatus" to transaction.paymentStatus,
                "reason" to transaction.reason,
                "details" to transaction.details,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (transaction.vehicleId.isNotBlank() || transaction.vehicleName.isNotBlank()) {
                updateFields["vehicleId"] = transaction.vehicleId.trim().take(128)
                updateFields["vehicleName"] = transaction.vehicleName.trim().take(120)
            }
            batch.update(docRef, updateFields)

            if (hasPosExpense) {
                val expenseRef = txCollection.document(targetExpenseId)
                val rawExpenseReason = transaction.linkedExpenseReason.ifBlank {
                    "Gasto PV (${transaction.posName})"
                }
                val isTaxiExpense = rawExpenseReason.contains("taxi", ignoreCase = true)
                val expenseCategory = if (isTaxiExpense) {
                    "Transporte"
                } else {
                    "POS: ${transaction.posName.ifBlank { transaction.category }}"
                }
                val expenseCategoryType = if (isTaxiExpense) CategoryType.CUSTOM.name else CategoryType.POS.name
                val expenseReason = if (isTaxiExpense) "Taxi" else rawExpenseReason

                val expenseDoc = expenseRef.get().awaitWithOfflineSupport()
                val expenseAlreadyExists = expenseDoc?.exists() == true
                if (!expenseAlreadyExists) {
                    // Create new synced expense in the Gastos section (all 26 keys required by security rules)
                    val syncedExpense = LedgerTransaction(
                        id = targetExpenseId,
                        userId = uid,
                        type = TransactionType.EXPENSE.name,
                        dateMillis = transaction.dateMillis,
                        year = year,
                        weekOfYear = week,
                        category = expenseCategory,
                        categoryType = expenseCategoryType,
                        amount = transaction.deductedExpenseAmount,
                        grossAmount = transaction.deductedExpenseAmount,
                        deductedExpenseAmount = 0.0,
                        gorditasSold = 0L,
                        posId = transaction.posId,
                        posName = transaction.posName,
                        posUnitPrice = transaction.posUnitPrice,
                        linkedExpenseReason = expenseReason,
                        linkedExpenseId = transaction.id,
                        paymentStatus = PaymentStatus.PAID.name,
                        reason = expenseReason,
                        details = "Gasto descontado del punto ${transaction.posName} (${transaction.gorditasSold} piezas vendidas)"
                    )
                    batch.set(expenseRef, syncedExpense.toCreateMap(uid))
                } else {
                    val existingSingleExpAmount = expenseDoc?.getDouble("amount") ?: 0.0
                    val deductedChanged = kotlin.math.abs(existingDeductedAmount - transaction.deductedExpenseAmount) > 0.01
                    val singleExpenseMatchesTotal = kotlin.math.abs(existingSingleExpAmount - existingDeductedAmount) <= 0.01
                    // Only overwrite linked expense amount when a single linked expense tracks the full deduction;
                    // if multiple taxi expenses exist for this day/sale, preserve individual amounts.
                    if (deductedChanged && singleExpenseMatchesTotal) {
                        batch.update(
                            expenseRef,
                            mapOf(
                                "dateMillis" to transaction.dateMillis,
                                "year" to year,
                                "weekOfYear" to week,
                                "category" to expenseCategory,
                                "categoryType" to expenseCategoryType,
                                "amount" to transaction.deductedExpenseAmount,
                                "grossAmount" to transaction.deductedExpenseAmount,
                                "linkedExpenseReason" to expenseReason,
                                "reason" to expenseReason,
                                "paymentStatus" to PaymentStatus.PAID.name,
                                "details" to "Gasto descontado del punto ${transaction.posName} (${transaction.gorditasSold} piezas vendidas)",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            } else if (existingLinkedExpenseId.isNotBlank()) {
                // If POS expense was removed, clean up old synced expense
                val oldExpenseRef = txCollection.document(existingLinkedExpenseId)
                batch.delete(oldExpenseRef)
            }

            batch.commit().awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Atomically creates a new Transporte -> Taxi expense linked to a POS sale and updates the POS income deduction.
     */
    suspend fun recordPosTaxiExpenseWithIncomeUpdate(
        updatedIncomeTx: LedgerTransaction,
        taxiExpenseTx: LedgerTransaction
    ): Result<Unit> {
        val uid = requireUserId()
        require(updatedIncomeTx.id.isNotBlank()) { "Income transaction ID must not be blank" }
        require(taxiExpenseTx.id.isNotBlank()) { "Taxi expense ID must not be blank" }
        val txCollection = db.collection("users").document(uid).collection("transactions")
        val incomeRef = txCollection.document(updatedIncomeTx.id)
        val taxiRef = txCollection.document(taxiExpenseTx.id)
        val (year, week) = LedgerTransaction.computeYearAndWeek(updatedIncomeTx.dateMillis)
        val (expYear, expWeek) = LedgerTransaction.computeYearAndWeek(taxiExpenseTx.dateMillis)
        val normalizedTaxi = taxiExpenseTx.copy(
            userId = uid,
            year = expYear,
            weekOfYear = expWeek
        )
        return try {
            val batch = db.batch()
            batch.set(taxiRef, normalizedTaxi.toCreateMap(uid))
            batch.update(
                incomeRef,
                mapOf(
                    "dateMillis" to updatedIncomeTx.dateMillis,
                    "year" to year,
                    "weekOfYear" to week,
                    "category" to updatedIncomeTx.category,
                    "categoryType" to CategoryType.POS.name,
                    "amount" to updatedIncomeTx.amount.coerceAtLeast(0.0),
                    "grossAmount" to updatedIncomeTx.grossAmount.coerceAtLeast(0.0),
                    "deductedExpenseAmount" to updatedIncomeTx.deductedExpenseAmount.coerceAtLeast(0.0),
                    "gorditasSold" to updatedIncomeTx.gorditasSold.coerceAtLeast(0L),
                    "posId" to updatedIncomeTx.posId,
                    "posName" to updatedIncomeTx.posName,
                    "posUnitPrice" to updatedIncomeTx.posUnitPrice,
                    "linkedExpenseReason" to updatedIncomeTx.linkedExpenseReason.ifBlank { "Taxi" }.take(200),
                    "linkedExpenseId" to updatedIncomeTx.linkedExpenseId.ifBlank { taxiExpenseTx.id }.take(128),
                    "paymentStatus" to updatedIncomeTx.paymentStatus,
                    "reason" to updatedIncomeTx.reason.take(200),
                    "details" to updatedIncomeTx.details.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, incomeRef.path)
            Result.failure(e)
        }
    }

    suspend fun addCategory(
        name: String,
        type: TransactionType,
        categoryId: String = ""
    ): Result<String> {
        val uid = requireUserId()
        val id = categoryId.ifBlank { UUID.randomUUID().toString() }
        val docRef = db.collection("users").document(uid).collection("categories").document(id)
        val category = LedgerCategory(id = id, userId = uid, name = name.trim(), type = type.name)
        return try {
            docRef.set(category.toCreateMap(uid)).awaitWithOfflineSupport()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateCategory(category: LedgerCategory): Result<Unit> {
        val uid = requireUserId()
        require(category.id.isNotBlank()) { "Category ID must not be blank" }
        val docRef = db.collection("users").document(uid).collection("categories").document(category.id)
        return try {
            docRef.update(
                mapOf(
                    "name" to category.name.trim().take(80),
                    "type" to category.type,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("categories").document(categoryId)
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

    suspend fun addPointOfSale(
        name: String,
        sellingPrice: Double,
        isActive: Boolean = true,
        posId: String = "",
        lunchPieces: Long = 0L
    ): Result<String> {
        val uid = requireUserId()
        val id = posId.ifBlank { UUID.randomUUID().toString() }
        val docRef = db.collection("users").document(uid).collection("points_of_sale").document(id)
        val pos = PointOfSale(
            id = id,
            userId = uid,
            name = name.trim(),
            sellingPrice = sellingPrice,
            lunchPieces = lunchPieces.coerceIn(0L, 50L),
            isActive = isActive
        )
        return try {
            docRef.set(pos.toCreateMap(uid)).awaitWithOfflineSupport()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePointOfSale(pos: PointOfSale): Result<Unit> {
        val uid = requireUserId()
        require(pos.id.isNotBlank()) { "POS ID must not be blank" }
        val docRef = db.collection("users").document(uid).collection("points_of_sale").document(pos.id)
        return try {
            val existsAlready = documentExistsOfflineFirst(
                docRef = docRef,
                knownExists = pos.createdAt != null
            )
            if (existsAlready) {
                docRef.update(
                    mapOf(
                        "name" to pos.name.trim().take(100),
                        "sellingPrice" to pos.sellingPrice,
                        "lunchPieces" to pos.lunchPieces.coerceIn(0L, 50L),
                        "isActive" to pos.isActive,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitWithOfflineSupport()
            } else {
                docRef.set(pos.toCreateMap(uid)).awaitWithOfflineSupport()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePointOfSale(posId: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("points_of_sale").document(posId)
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

    suspend fun addInvestmentProduct(
        name: String,
        unit: String,
        pricePerUnit: Double,
        category: String = "Inversión",
        productId: String = ""
    ): Result<String> {
        val uid = requireUserId()
        val id = productId.ifBlank { UUID.randomUUID().toString() }
        val docRef = db.collection("users").document(uid)
            .collection("investment_products").document(id)
        val product = InvestmentProduct(
            id = id,
            userId = uid,
            name = name.trim(),
            unit = unit,
            pricePerUnit = pricePerUnit,
            category = category.trim().ifBlank { "Inversión" }
        )
        return try {
            docRef.set(product.toCreateMap(uid)).awaitWithOfflineSupport()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateInvestmentProduct(product: InvestmentProduct): Result<Unit> {
        val uid = requireUserId()
        require(product.id.isNotBlank()) { "Product ID must not be blank" }
        val docRef = db.collection("users").document(uid)
            .collection("investment_products").document(product.id)
        return try {
            docRef.update(
                mapOf(
                    "name" to product.name.trim().take(100),
                    "unit" to product.unit,
                    "pricePerUnit" to product.pricePerUnit,
                    "category" to product.category.trim().ifBlank { "Inversión" }.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteInvestmentProduct(productId: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
            .collection("investment_products").document(productId)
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

    // --- PAYMENT PLANS & CONTRIBUTIONS ---

    suspend fun createPaymentPlansBatch(plans: List<PaymentPlan>): Result<List<String>> {
        val uid = requireUserId()
        if (plans.isEmpty()) return Result.success(emptyList())
        val plansCollection = db.collection("users").document(uid).collection("payment_plans")
        val createdIds = mutableListOf<String>()
        return try {
            for (chunk in plans.chunked(200)) {
                val batch = db.batch()
                chunk.forEach { plan ->
                    val planId = plan.id.ifBlank { UUID.randomUUID().toString() }
                    createdIds.add(planId)
                    val docRef = plansCollection.document(planId)
                    batch.set(docRef, plan.copy(id = planId, userId = uid).toCreateMap(uid))
                }
                batch.commit().awaitWithOfflineSupport()
            }
            Result.success(createdIds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, plansCollection.path)
            Result.failure(e)
        }
    }

    suspend fun deletePaymentPlan(planId: String, contributionIds: List<String> = emptyList()): Result<Unit> {
        val uid = requireUserId()
        val planRef = db.collection("users").document(uid).collection("payment_plans").document(planId)
        val receiptRef = db.collection("users").document(uid).collection("payment_plan_receipts").document(planId)
        val contribCollection = db.collection("users").document(uid).collection("payment_contributions")
        return try {
            val batch = db.batch()
            batch.delete(planRef)
            batch.delete(receiptRef)
            contributionIds.filter { it.isNotBlank() }.forEach { cId ->
                batch.delete(contribCollection.document(cId))
            }
            batch.commit().awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, planRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePaymentPlanDetails(
        plan: PaymentPlan,
        newStartDateMillis: Long,
        newDueDateMillis: Long,
        newTotalAmount: Double,
        currentPaidAmount: Double,
        newMinimumContributionAmount: Double = 0.0,
        newFlexibleFrequency: FlexiblePaymentFrequency? = null,
        newFlexibleWeekStartDayOfWeek: Int? = null
    ): Result<Unit> {
        val uid = requireUserId()
        require(plan.id.isNotBlank()) { "Plan ID must not be blank" }
        val planRef = db.collection("users").document(uid)
            .collection("payment_plans").document(plan.id)

        val safeStart = newStartDateMillis.coerceAtLeast(0L)
        val safeDue = maxOf(newDueDateMillis, PaymentPlan.startOfDayMillis(safeStart))
        val safeTotal = newTotalAmount.coerceAtLeast(0.01)
        val hasPendingBalance = currentPaidAmount < safeTotal - 0.009
        val nextStatus = when {
            hasPendingBalance -> PaymentPlanStatus.ACTIVE.name
            plan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
            else -> PaymentPlanStatus.COMPLETED.name
        }
        val normalizedLabel = plan.displayLabel
            .ifBlank {
                if (plan.isRecurring && plan.totalInstallments > 1L) {
                    PaymentPlan.formatInstallmentLabel(
                        plan.name,
                        plan.installmentNumber.toInt(),
                        plan.totalInstallments.toInt()
                    )
                } else {
                    plan.name.trim()
                }
            }
            .replace(" & [", " [")

        val updatedGroupId = if (
            plan.isFlexibleMinimumPlan &&
            (newMinimumContributionAmount > 0.0 || newFlexibleFrequency != null || newFlexibleWeekStartDayOfWeek != null)
        ) {
            PaymentPlan.updateFlexibleMinimumGroupId(
                currentGroupId = plan.groupId,
                newMinAmount = newMinimumContributionAmount,
                newFrequency = newFlexibleFrequency,
                newWeekStartDayOfWeek = newFlexibleWeekStartDayOfWeek
            )
        } else {
            plan.groupId
        }

        return try {
            val planUpdates = mutableMapOf<String, Any>(
                "name" to plan.name.trim().ifBlank { normalizedLabel }.take(120),
                "displayLabel" to normalizedLabel.take(160),
                "groupId" to updatedGroupId,
                "startDateMillis" to safeStart,
                "dueDateMillis" to safeDue,
                "totalAmount" to safeTotal,
                "paidAmount" to currentPaidAmount.coerceAtLeast(0.0),
                "status" to nextStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hasPendingBalance) {
                planUpdates["paidAtMillis"] = 0L
                planUpdates["paidFromAccountId"] = ""
                planUpdates["paidFromAccountName"] = ""
            }
            planRef.update(planUpdates).awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, planRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePaymentPlanWalletFolderSlot(
        planId: String,
        folderSlot: String
    ): Result<Unit> {
        val uid = requireUserId()
        require(planId.isNotBlank()) { "Plan ID must not be blank" }
        val normalizedSlot = PaymentPlan.normalizeWalletFolderSlot(folderSlot)
        val planRef = db.collection("users").document(uid)
            .collection("payment_plans").document(planId)

        return try {
            planRef.update(
                mapOf(
                    "walletFolderSlot" to normalizedSlot,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, planRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePaymentPlansWalletFolderSlot(
        planIds: List<String>,
        folderSlot: String
    ): Result<Unit> {
        val uid = requireUserId()
        val validIds = planIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (validIds.isEmpty()) return Result.success(Unit)
        val normalizedSlot = PaymentPlan.normalizeWalletFolderSlot(folderSlot)
        val plansCollection = db.collection("users").document(uid).collection("payment_plans")

        return try {
            for (chunk in validIds.chunked(200)) {
                val batch = db.batch()
                chunk.forEach { planId ->
                    batch.update(
                        plansCollection.document(planId),
                        mapOf(
                            "walletFolderSlot" to normalizedSlot,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().awaitWithOfflineSupport()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, plansCollection.path)
            Result.failure(e)
        }
    }

    suspend fun renamePaymentPlanSeries(
        plans: List<PaymentPlan>,
        newBaseName: String
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanNewName = newBaseName.trim().take(120)
        require(cleanNewName.isNotBlank()) { "El nombre del plan no puede estar vacío" }
        val validPlans = plans.filter { it.id.isNotBlank() }.distinctBy { it.id }
        if (validPlans.isEmpty()) return Result.success(Unit)
        val plansCollection = db.collection("users").document(uid).collection("payment_plans")

        return try {
            for (chunk in validPlans.chunked(200)) {
                val batch = db.batch()
                chunk.forEach { plan ->
                    val updatedLabel = PaymentPlan.rebuildDisplayLabelForRename(plan, cleanNewName)
                    batch.update(
                        plansCollection.document(plan.id),
                        mapOf(
                            "name" to cleanNewName,
                            "displayLabel" to updatedLabel,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().awaitWithOfflineSupport()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, plansCollection.path)
            Result.failure(e)
        }
    }

    data class DeferredPlanBatchEntry(
        val plan: PaymentPlan,
        val newStartDateMillis: Long,
        val newDueDateMillis: Long,
        val newTotalAmount: Double,
        val currentPaidAmount: Double
    )

    suspend fun deferPaymentPlanInstallments(
        entries: List<DeferredPlanBatchEntry>
    ): Result<Unit> {
        val uid = requireUserId()
        val validEntries = entries.filter { it.plan.id.isNotBlank() }
        if (validEntries.isEmpty()) return Result.success(Unit)
        val plansCollection = db.collection("users").document(uid).collection("payment_plans")

        return try {
            for (chunk in validEntries.chunked(200)) {
                val batch = db.batch()
                chunk.forEach { entry ->
                    val plan = entry.plan
                    val safeStart = PaymentPlan.normalizeCalendarDateMillis(entry.newStartDateMillis).coerceAtLeast(0L)
                    val safeDue = maxOf(
                        PaymentPlan.normalizeCalendarDateMillis(entry.newDueDateMillis),
                        PaymentPlan.startOfDayMillis(safeStart)
                    )
                    val safeTotal = entry.newTotalAmount.coerceAtLeast(0.01)
                    val safePaid = entry.currentPaidAmount.coerceAtLeast(0.0)
                    val hasPendingBalance = safePaid < safeTotal - 0.009
                    val nextStatus = when {
                        hasPendingBalance -> PaymentPlanStatus.ACTIVE.name
                        plan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
                        else -> PaymentPlanStatus.COMPLETED.name
                    }
                    val updates = mutableMapOf<String, Any>(
                        "startDateMillis" to safeStart,
                        "dueDateMillis" to safeDue,
                        "totalAmount" to safeTotal,
                        "paidAmount" to safePaid,
                        "status" to nextStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (hasPendingBalance) {
                        updates["paidAtMillis"] = 0L
                        updates["paidFromAccountId"] = ""
                        updates["paidFromAccountName"] = ""
                    }
                    batch.update(plansCollection.document(plan.id), updates)
                }
                batch.commit().awaitWithOfflineSupport()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, plansCollection.path)
            Result.failure(e)
        }
    }

    suspend fun addPaymentContribution(
        plan: PaymentPlan,
        amount: Double,
        dateMillis: Long,
        note: String,
        newTotalPaid: Double,
        accountId: String = "acc_efectivo",
        accountName: String = "Efectivo",
        contributionId: String = "",
        contributionStatus: ContributionStatus = plan.defaultContributionStatus(),
        walletFolderSlot: String? = null
    ): Result<String> {
        val uid = requireUserId()
        require(plan.id.isNotBlank()) { "Plan ID must not be blank" }
        val contribId = contributionId.ifBlank { UUID.randomUUID().toString() }
        val contribRef = db.collection("users").document(uid)
            .collection("payment_contributions").document(contribId)
        val planRef = db.collection("users").document(uid)
            .collection("payment_plans").document(plan.id)

        val contribution = PaymentContribution(
            id = contribId,
            userId = uid,
            planId = plan.id,
            amount = amount.coerceAtLeast(0.01),
            dateMillis = dateMillis,
            note = note.trim(),
            accountId = accountId.trim().ifBlank { "acc_efectivo" },
            accountName = accountName.trim().ifBlank { "Efectivo" }
        ).withContributionStatus(
            status = contributionStatus,
            targetAccountId = accountId.trim().ifBlank { "acc_efectivo" },
            targetAccountName = accountName.trim().ifBlank { "Efectivo" }
        )
        val nextStatus = when {
            plan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
            newTotalPaid >= plan.totalAmount - 0.009 -> PaymentPlanStatus.COMPLETED.name
            else -> PaymentPlanStatus.ACTIVE.name
        }

        return try {
            val batch = db.batch()
            batch.set(contribRef, contribution.toCreateMap(uid))
            val planUpdates = mutableMapOf<String, Any>(
                "paidAmount" to newTotalPaid.coerceAtLeast(0.0),
                "status" to nextStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (walletFolderSlot != null) {
                planUpdates["walletFolderSlot"] = PaymentPlan.normalizeWalletFolderSlot(walletFolderSlot)
            }
            batch.update(planRef, planUpdates)
            batch.commit().awaitWithOfflineSupport()
            Result.success(contribId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, contribRef.path)
            Result.failure(e)
        }
    }

    suspend fun markPaymentPlanAsPaid(
        plan: PaymentPlan,
        paidAmount: Double = plan.totalAmount,
        paidFromAccountId: String = PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
        paidFromAccountName: String = PaymentContribution.DIRECT_PAID_ACCOUNT_NAME,
        paidAtMillis: Long = plan.dueDateMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
        contributionsToMarkPaid: List<PaymentContribution> = emptyList(),
        hasReceipt: Boolean? = null,
        contributionIdsToDelete: List<String> = emptyList()
    ): Result<Unit> {
        val uid = requireUserId()
        require(plan.id.isNotBlank()) { "Plan ID must not be blank" }
        val userDoc = db.collection("users").document(uid)
        val planRef = userDoc.collection("payment_plans").document(plan.id)
        val contribCollection = userDoc.collection("payment_contributions")
        val effectivePaid = maxOf(paidAmount, plan.totalAmount).coerceAtLeast(0.01)

        val planUpdates = mutableMapOf<String, Any>(
            "paidAmount" to effectivePaid,
            "status" to PaymentPlanStatus.PAID.name,
            "paidFromAccountId" to paidFromAccountId.trim().take(128),
            "paidFromAccountName" to paidFromAccountName.trim().take(100),
            "paidAtMillis" to paidAtMillis.coerceAtLeast(0L),
            "walletFolderSlot" to "",
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (hasReceipt != null) {
            planUpdates["hasReceipt"] = hasReceipt
        }

        val validContribs = contributionsToMarkPaid.filter { it.id.isNotBlank() }
        val validDeleteIds = contributionIdsToDelete.map { it.trim() }.filter { it.isNotBlank() }.distinct()

        return try {
            if (validContribs.isEmpty() && validDeleteIds.isEmpty()) {
                planRef.update(planUpdates).awaitWithOfflineSupport()
            } else {
                var planUpdatedInBatch = false
                if (validContribs.isNotEmpty()) {
                    validContribs.chunked(400).forEach { chunk ->
                        val batch = db.batch()
                        if (!planUpdatedInBatch) {
                            batch.update(planRef, planUpdates)
                            planUpdatedInBatch = true
                        }
                        chunk.forEach { paidContrib ->
                            batch.update(
                                contribCollection.document(paidContrib.id),
                                mapOf(
                                    "note" to paidContrib.note.trim().take(200),
                                    "accountId" to PaymentContribution.DIRECT_PAID_ACCOUNT_ID,
                                    "accountName" to PaymentContribution.DIRECT_PAID_ACCOUNT_NAME,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        batch.commit().awaitWithOfflineSupport()
                    }
                }
                if (validDeleteIds.isNotEmpty()) {
                    validDeleteIds.chunked(400).forEach { chunk ->
                        val batch = db.batch()
                        if (!planUpdatedInBatch) {
                            batch.update(planRef, planUpdates)
                            planUpdatedInBatch = true
                        }
                        chunk.forEach { deleteId ->
                            batch.delete(contribCollection.document(deleteId))
                        }
                        batch.commit().awaitWithOfflineSupport()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, planRef.path)
            Result.failure(e)
        }
    }

    suspend fun savePaymentPlanReceipt(
        planId: String,
        imageBase64: String,
        mimeType: String,
        width: Int,
        height: Int,
        sizeBytes: Int,
        alsoFlagPlanHasReceipt: Boolean = false
    ): Result<PaymentPlanReceipt> {
        val uid = requireUserId()
        val cleanPlanId = planId.trim()
        require(cleanPlanId.isNotBlank()) { "Plan ID must not be blank" }
        require(imageBase64.isNotBlank() && imageBase64.length <= PaymentPlanReceipt.MAX_BASE64_LENGTH) {
            "La imagen del comprobante excede el tamaño permitido."
        }
        val userDoc = db.collection("users").document(uid)
        val receiptRef = userDoc.collection("payment_plan_receipts").document(cleanPlanId)
        val planRef = userDoc.collection("payment_plans").document(cleanPlanId)

        val model = PaymentPlanReceipt(
            id = cleanPlanId,
            userId = uid,
            planId = cleanPlanId,
            imageBase64 = imageBase64,
            mimeType = PaymentPlanReceipt.sanitizeMimeType(mimeType),
            width = width.toLong().coerceIn(1L, 8000L),
            height = height.toLong().coerceIn(1L, 8000L),
            sizeBytes = sizeBytes.toLong().coerceIn(1L, PaymentPlanReceipt.MAX_BINARY_BYTES)
        )

        return try {
            val exists = documentExistsOfflineFirst(receiptRef)

            val batch = db.batch()
            if (exists) {
                batch.update(receiptRef, model.toUpdateMap())
            } else {
                batch.set(receiptRef, model.toCreateMap(uid))
            }
            if (alsoFlagPlanHasReceipt) {
                batch.update(
                    planRef,
                    mapOf(
                        "hasReceipt" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().awaitWithOfflineSupport()
            Result.success(model)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, receiptRef.path)
            Result.failure(e)
        }
    }

    suspend fun getPaymentPlanReceipt(planId: String): Result<PaymentPlanReceipt?> {
        val uid = requireUserId()
        val cleanPlanId = planId.trim()
        if (cleanPlanId.isBlank()) return Result.success(null)
        val receiptRef = db.collection("users").document(uid)
            .collection("payment_plan_receipts").document(cleanPlanId)

        return try {
            val snapshot = receiptRef.get().awaitWithOfflineSupport()
            if (snapshot == null || !snapshot.exists()) {
                Result.success(null)
            } else {
                val parsed = snapshot.toObject(
                    PaymentPlanReceipt::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                Result.success(parsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, receiptRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePaymentContribution(
        plan: PaymentPlan,
        updatedContribution: PaymentContribution,
        newTotalPaid: Double,
        clearWalletFolderSlot: Boolean = false
    ): Result<Unit> {
        val uid = requireUserId()
        require(updatedContribution.id.isNotBlank()) { "Contribution ID must not be blank" }
        val contribRef = db.collection("users").document(uid)
            .collection("payment_contributions").document(updatedContribution.id)
        val planRef = db.collection("users").document(uid)
            .collection("payment_plans").document(plan.id)

        val hasPendingBalance = newTotalPaid < plan.totalAmount - 0.009
        val nextStatus = when {
            hasPendingBalance -> PaymentPlanStatus.ACTIVE.name
            plan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
            else -> PaymentPlanStatus.COMPLETED.name
        }

        return try {
            val batch = db.batch()
            batch.update(
                contribRef,
                mapOf(
                    "amount" to updatedContribution.amount.coerceAtLeast(0.01),
                    "dateMillis" to updatedContribution.dateMillis.coerceAtLeast(0L),
                    "note" to updatedContribution.note.trim().take(200),
                    "accountId" to updatedContribution.accountId.trim().take(80),
                    "accountName" to updatedContribution.accountName.trim().take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val planUpdates = mutableMapOf<String, Any>(
                "paidAmount" to newTotalPaid.coerceAtLeast(0.0),
                "status" to nextStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hasPendingBalance) {
                planUpdates["paidAtMillis"] = 0L
                planUpdates["paidFromAccountId"] = ""
                planUpdates["paidFromAccountName"] = ""
            }
            if (clearWalletFolderSlot) {
                planUpdates["walletFolderSlot"] = ""
            }
            batch.update(planRef, planUpdates)
            batch.commit().awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, contribRef.path)
            Result.failure(e)
        }
    }

    suspend fun markContributionsAsPaidBatch(
        updatedContributions: List<PaymentContribution>,
        planIdToReleaseFolderSlot: String? = null
    ): Result<Unit> {
        val uid = requireUserId()
        val validContribs = updatedContributions.filter { it.id.isNotBlank() }.distinctBy { it.id }
        val cleanReleasePlanId = planIdToReleaseFolderSlot?.trim().orEmpty()
        if (validContribs.isEmpty() && cleanReleasePlanId.isEmpty()) return Result.success(Unit)
        val userDoc = db.collection("users").document(uid)
        val contribCollection = userDoc.collection("payment_contributions")
        val planCollection = userDoc.collection("payment_plans")
        return try {
            var releasedPlanInBatch = false
            if (validContribs.isNotEmpty()) {
                validContribs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { contrib ->
                        batch.update(
                            contribCollection.document(contrib.id),
                            mapOf(
                                "note" to contrib.note.trim().take(200),
                                "accountId" to contrib.accountId.trim().take(80),
                                "accountName" to contrib.accountName.trim().take(100),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (!releasedPlanInBatch && cleanReleasePlanId.isNotEmpty()) {
                        batch.update(
                            planCollection.document(cleanReleasePlanId),
                            mapOf(
                                "walletFolderSlot" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        releasedPlanInBatch = true
                    }
                    batch.commit().awaitWithOfflineSupport()
                }
            } else if (cleanReleasePlanId.isNotEmpty()) {
                planCollection.document(cleanReleasePlanId).update(
                    mapOf(
                        "walletFolderSlot" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitWithOfflineSupport()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, contribCollection.path)
            Result.failure(e)
        }
    }

    suspend fun applyPlanContributionsBatch(
        updatedContributions: List<PaymentContribution>,
        createdContributions: List<PaymentContribution> = emptyList(),
        planIdToReleaseFolderSlot: String? = null
    ): Result<Unit> {
        val uid = requireUserId()
        val validUpdated = updatedContributions.filter { it.id.isNotBlank() && it.amount > 0.009 }.distinctBy { it.id }
        val validCreated = createdContributions.filter { it.id.isNotBlank() && it.planId.isNotBlank() && it.amount > 0.009 }.distinctBy { it.id }
        val cleanReleasePlanId = planIdToReleaseFolderSlot?.trim().orEmpty()
        if (validUpdated.isEmpty() && validCreated.isEmpty() && cleanReleasePlanId.isEmpty()) {
            return Result.success(Unit)
        }
        val userDoc = db.collection("users").document(uid)
        val contribCollection = userDoc.collection("payment_contributions")
        val planCollection = userDoc.collection("payment_plans")
        return try {
            val allOps = buildList<Pair<Boolean, PaymentContribution>> {
                validUpdated.forEach { add(false to it) }
                validCreated.forEach { add(true to it) }
            }
            var releasedPlanInBatch = false
            if (allOps.isNotEmpty()) {
                allOps.chunked(350).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { (isCreate, contrib) ->
                        if (isCreate) {
                            batch.set(
                                contribCollection.document(contrib.id),
                                mapOf(
                                    "userId" to uid,
                                    "planId" to contrib.planId.trim().take(128),
                                    "amount" to contrib.amount,
                                    "dateMillis" to contrib.dateMillis.coerceAtLeast(0L),
                                    "note" to contrib.note.trim().take(200),
                                    "accountId" to contrib.accountId.trim().take(128),
                                    "accountName" to contrib.accountName.trim().take(100),
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            batch.update(
                                contribCollection.document(contrib.id),
                                mapOf(
                                    "amount" to contrib.amount,
                                    "dateMillis" to contrib.dateMillis.coerceAtLeast(0L),
                                    "note" to contrib.note.trim().take(200),
                                    "accountId" to contrib.accountId.trim().take(128),
                                    "accountName" to contrib.accountName.trim().take(100),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    if (!releasedPlanInBatch && cleanReleasePlanId.isNotEmpty()) {
                        batch.update(
                            planCollection.document(cleanReleasePlanId),
                            mapOf(
                                "walletFolderSlot" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        releasedPlanInBatch = true
                    }
                    batch.commit().awaitWithOfflineSupport()
                }
            } else if (cleanReleasePlanId.isNotEmpty()) {
                planCollection.document(cleanReleasePlanId).update(
                    mapOf(
                        "walletFolderSlot" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitWithOfflineSupport()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, contribCollection.path)
            Result.failure(e)
        }
    }

    suspend fun deletePaymentContribution(
        plan: PaymentPlan,
        contributionId: String,
        newTotalPaid: Double,
        clearWalletFolderSlot: Boolean = false
    ): Result<Unit> {
        val uid = requireUserId()
        require(contributionId.isNotBlank()) { "Contribution ID must not be blank" }
        val contribRef = db.collection("users").document(uid)
            .collection("payment_contributions").document(contributionId)
        val planRef = db.collection("users").document(uid)
            .collection("payment_plans").document(plan.id)

        val hasPendingBalance = newTotalPaid < plan.totalAmount - 0.009
        val nextStatus = when {
            hasPendingBalance -> PaymentPlanStatus.ACTIVE.name
            plan.status == PaymentPlanStatus.PAID.name -> PaymentPlanStatus.PAID.name
            else -> PaymentPlanStatus.COMPLETED.name
        }

        return try {
            val batch = db.batch()
            batch.delete(contribRef)
            val planUpdates = mutableMapOf<String, Any>(
                "paidAmount" to newTotalPaid.coerceAtLeast(0.0),
                "status" to nextStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hasPendingBalance) {
                planUpdates["paidAtMillis"] = 0L
                planUpdates["paidFromAccountId"] = ""
                planUpdates["paidFromAccountName"] = ""
            }
            if (clearWalletFolderSlot) {
                planUpdates["walletFolderSlot"] = ""
            }
            batch.update(planRef, planUpdates)
            batch.commit().awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, contribRef.path)
            Result.failure(e)
        }
    }

    // --- FINANCIAL ACCOUNTS & TRANSFERS ("EFECTIVO / CUENTAS") ---

    suspend fun saveFinancialAccount(
        account: FinancialAccount,
        isExistingInFirestore: Boolean = false
    ): Result<String> {
        val uid = requireUserId()
        val id = account.id.ifBlank { "acc_${UUID.randomUUID()}" }
        val docRef = db.collection("users").document(uid)
            .collection("accounts").document(id)
        val normalized = account.copy(
            id = id,
            userId = uid,
            name = account.name.trim().take(80)
        )
        return try {
            val docExists = documentExistsOfflineFirst(
                docRef = docRef,
                knownExists = isExistingInFirestore || account.createdAt != null
            )
            if (docExists) {
                docRef.update(normalized.toUpdateMap()).awaitWithOfflineSupport()
            } else {
                docRef.set(normalized.toCreateMap(uid)).awaitWithOfflineSupport()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isExistingInFirestore) OperationType.UPDATE else OperationType.CREATE,
                docRef.path
            )
            Result.failure(e)
        }
    }

    suspend fun deleteFinancialAccount(accountId: String): Result<Unit> {
        val uid = requireUserId()
        require(accountId.isNotBlank()) { "Account ID must not be blank" }
        val docRef = db.collection("users").document(uid)
            .collection("accounts").document(accountId)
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

    suspend fun addAccountTransfer(
        fromAccountId: String,
        fromAccountName: String,
        toAccountId: String,
        toAccountName: String,
        amount: Double,
        dateMillis: Long = System.currentTimeMillis(),
        note: String = "",
        transferId: String = ""
    ): Result<String> {
        val uid = requireUserId()
        require(fromAccountId.isNotBlank() && toAccountId.isNotBlank()) { "Account IDs must not be blank" }
        require(fromAccountId != toAccountId) { "Source and destination accounts must be different" }
        require(amount > 0.0) { "Transfer amount must be positive" }

        val id = transferId.ifBlank { "trf_${UUID.randomUUID()}" }
        val docRef = db.collection("users").document(uid)
            .collection("account_transfers").document(id)
        val transfer = AccountTransfer(
            id = id,
            userId = uid,
            fromAccountId = fromAccountId.trim(),
            fromAccountName = fromAccountName.trim(),
            toAccountId = toAccountId.trim(),
            toAccountName = toAccountName.trim(),
            amount = amount,
            dateMillis = dateMillis.coerceAtLeast(0L),
            note = note.trim().take(200)
        )
        return try {
            docRef.set(transfer.toCreateMap(uid)).awaitWithOfflineSupport()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun returnQuickLoanTransfer(
        transferId: String,
        returnReason: String = "Devolver dinero"
    ): Result<Unit> {
        val uid = requireUserId()
        require(transferId.isNotBlank()) { "Transfer ID must not be blank" }
        val docRef = db.collection("users").document(uid)
            .collection("account_transfers").document(transferId)
        return try {
            docRef.update(
                mapOf(
                    "toAccountId" to "quick_loan_returned",
                    "note" to returnReason.trim().ifBlank { "Devolver dinero" }.take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWithOfflineSupport()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountTransfer(transferId: String): Result<Unit> {
        val uid = requireUserId()
        require(transferId.isNotBlank()) { "Transfer ID must not be blank" }
        val docRef = db.collection("users").document(uid)
            .collection("account_transfers").document(transferId)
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

    // --- PRODUCTION PRESETS ("PRODUCCIÓN") ---

    fun observeProductionPresets(userId: String): Flow<List<ProductionPreset>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/production_presets"
        emitAll(
            db.collection("users").document(userId).collection("production_presets")
                .snapshots()
                .map { snap -> snap.toObjects(ProductionPreset::class.java).map { it.normalized() } }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }.flowOn(Dispatchers.IO)

    suspend fun saveProductionPreset(preset: ProductionPreset): Result<String> {
        val uid = requireUserId()
        val id = preset.id.ifBlank { "preset_${UUID.randomUUID()}" }
        val docRef = db.collection("users").document(uid)
            .collection("production_presets").document(id)
        val normalized = preset.copy(id = id, userId = uid).normalized()
        return try {
            val existsAlready = documentExistsOfflineFirst(
                docRef = docRef,
                knownExists = preset.createdAt != null
            )
            if (existsAlready) {
                docRef.update(normalized.toUpdateMap()).awaitWithOfflineSupport()
            } else {
                docRef.set(normalized.toCreateMap(uid)).awaitWithOfflineSupport()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteProductionPreset(presetId: String): Result<Unit> {
        val uid = requireUserId()
        require(presetId.isNotBlank()) { "Preset ID must not be blank" }
        val docRef = db.collection("users").document(uid)
            .collection("production_presets").document(presetId)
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

    // --- EMPLOYEES ("EMPLEADOS") ---

    fun observeEmployees(userId: String): Flow<List<EmployeeRecord>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/employees"
        emitAll(
            db.collection("users").document(userId).collection("employees")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    snap.documents.mapNotNull { doc -> parseEmployeeDocument(doc, userId) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    try {
                        val cached = db.collection("users").document(userId).collection("employees")
                            .get(Source.CACHE).await()
                        emit(cached.documents.mapNotNull { doc -> parseEmployeeDocument(doc, userId) })
                    } catch (_: Exception) {
                        throw error
                    }
                }
        )
    }.flowOn(Dispatchers.IO)

    suspend fun saveEmployee(employee: EmployeeRecord): Result<String> {
        val uid = requireUserId()
        val id = employee.id.ifBlank { "emp_${UUID.randomUUID()}" }
        val docRef = db.collection("users").document(uid)
            .collection("employees").document(id)
        val normalized = employee.copy(id = id, userId = uid).normalized()
        return try {
            val existsAlready = documentExistsOfflineFirst(
                docRef = docRef,
                knownExists = employee.createdAt != null
            )
            if (existsAlready) {
                try {
                    docRef.update(normalized.toUpdateMap()).awaitWithOfflineSupport()
                } catch (updateErr: com.google.firebase.firestore.FirebaseFirestoreException) {
                    if (updateErr.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(normalized.toCreateMap(uid)).awaitWithOfflineSupport()
                    } else {
                        throw updateErr
                    }
                }
            } else {
                docRef.set(normalized.toCreateMap(uid)).awaitWithOfflineSupport()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteEmployee(employeeId: String): Result<Unit> {
        val uid = requireUserId()
        require(employeeId.isNotBlank()) { "Employee ID must not be blank" }
        val docRef = db.collection("users").document(uid)
            .collection("employees").document(employeeId)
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

    // --- PAYROLL ("NÓMINA") ---

    fun observePayrollRecords(userId: String): Flow<List<PayrollRecord>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/payroll_records"
        emitAll(
            db.collection("users").document(userId).collection("payroll_records")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap -> snap.toObjects(PayrollRecord::class.java).map { it.normalized() } }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    try {
                        val cached = db.collection("users").document(userId).collection("payroll_records")
                            .get(Source.CACHE).await()
                        emit(cached.toObjects(PayrollRecord::class.java).map { it.normalized() })
                    } catch (_: Exception) {
                        throw error
                    }
                }
        )
    }.flowOn(Dispatchers.IO)

    suspend fun savePayrollRecord(record: PayrollRecord): Result<String> {
        val uid = requireUserId()
        val id = record.id.ifBlank { "pay_${UUID.randomUUID()}" }
        val docRef = db.collection("users").document(uid)
            .collection("payroll_records").document(id)
        val normalized = record.copy(id = id, userId = uid).normalized()
        return try {
            val existsAlready = documentExistsOfflineFirst(
                docRef = docRef,
                knownExists = record.createdAt != null
            )
            if (existsAlready) {
                docRef.update(normalized.toUpdateMap()).awaitWithOfflineSupport()
            } else {
                docRef.set(normalized.toCreateMap(uid)).awaitWithOfflineSupport()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePayrollRecord(payrollId: String): Result<Unit> {
        val uid = requireUserId()
        require(payrollId.isNotBlank()) { "Payroll ID must not be blank" }
        val docRef = db.collection("users").document(uid)
            .collection("payroll_records").document(payrollId)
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

    // --- VEHICLES ("MIS AUTOS") ---

    private fun parseVehicleDocument(doc: DocumentSnapshot, fallbackUserId: String): VehicleRecord? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        val parsedPrimary = (data["isPrimary"] as? Boolean) ?: (data["primary"] as? Boolean) ?: false
        return try {
            doc.toObject(
                VehicleRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(
                id = doc.id,
                userId = (data["userId"] as? String)?.ifBlank { fallbackUserId } ?: fallbackUserId,
                isPrimary = parsedPrimary
            )?.normalized()
        } catch (_: Exception) {
            try {
                VehicleRecord(
                    id = doc.id,
                    userId = (data["userId"] as? String)?.ifBlank { fallbackUserId } ?: fallbackUserId,
                    make = (data["make"] as? String).orEmpty(),
                    model = (data["model"] as? String).orEmpty(),
                    year = (data["year"] as? Number)?.toInt() ?: 2025,
                    financingName = (data["financingName"] as? String).orEmpty(),
                    linkedPlanKeyword = (data["linkedPlanKeyword"] as? String).orEmpty(),
                    linkedPlanGroupId = (data["linkedPlanGroupId"] as? String).orEmpty(),
                    imageUrl = (data["imageUrl"] as? String).orEmpty(),
                    isPrimary = parsedPrimary,
                    createdAt = doc.getTimestamp("createdAt"),
                    updatedAt = doc.getTimestamp("updatedAt")
                ).normalized()
            } catch (_: Exception) {
                null
            }
        }
    }

    fun observeVehicles(userId: String): Flow<List<VehicleRecord>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/vehicles"
        emitAll(
            db.collection("users").document(userId).collection("vehicles")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap -> snap.documents.mapNotNull { doc -> parseVehicleDocument(doc, userId) } }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    try {
                        val cached = db.collection("users").document(userId).collection("vehicles")
                            .get(Source.CACHE).await()
                        emit(cached.documents.mapNotNull { doc -> parseVehicleDocument(doc, userId) })
                    } catch (_: Exception) {
                        throw error
                    }
                }
        )
    }.flowOn(Dispatchers.IO)

    suspend fun saveVehicle(vehicle: VehicleRecord): Result<String> {
        val uid = requireUserId()
        val id = vehicle.id.ifBlank { "veh_${UUID.randomUUID()}" }
        val docRef = db.collection("users").document(uid)
            .collection("vehicles").document(id)
        val normalized = vehicle.copy(id = id, userId = uid).normalized()
        return try {
            val existsAlready = documentExistsOfflineFirst(
                docRef = docRef,
                knownExists = vehicle.createdAt != null
            )
            if (existsAlready) {
                try {
                    docRef.update(normalized.toUpdateMap()).awaitWithOfflineSupport()
                } catch (updateErr: com.google.firebase.firestore.FirebaseFirestoreException) {
                    if (updateErr.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(normalized.toCreateMap(uid)).awaitWithOfflineSupport()
                    } else {
                        throw updateErr
                    }
                }
            } else {
                docRef.set(normalized.toCreateMap(uid)).awaitWithOfflineSupport()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteVehicle(vehicleId: String): Result<Unit> {
        val uid = requireUserId()
        require(vehicleId.isNotBlank()) { "Vehicle ID must not be blank" }
        val docRef = db.collection("users").document(uid)
            .collection("vehicles").document(vehicleId)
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

    // --- AGUINALDO CONTRIBUTIONS ("AGUINALDOS") ---

    private fun parseAguinaldoDocument(doc: DocumentSnapshot, fallbackUserId: String): AguinaldoContribution? {
        if (!doc.exists()) return null
        return try {
            doc.toObject(
                AguinaldoContribution::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(id = doc.id, userId = fallbackUserId)?.normalized()
        } catch (_: Exception) {
            try {
                val data = doc.data ?: return null
                AguinaldoContribution(
                    id = doc.id,
                    userId = (data["userId"] as? String)?.ifBlank { fallbackUserId } ?: fallbackUserId,
                    employeeId = (data["employeeId"] as? String).orEmpty(),
                    employeeName = (data["employeeName"] as? String).orEmpty(),
                    year = (data["year"] as? Number)?.toInt() ?: AguinaldoContribution.defaultTargetYear(),
                    weekOfYear = (data["weekOfYear"] as? Number)?.toInt() ?: 1,
                    weeklySalarySnapshot = (data["weeklySalarySnapshot"] as? Number)?.toDouble() ?: 0.0,
                    percentageApplied = (data["percentageApplied"] as? Number)?.toDouble() ?: AguinaldoContribution.DEFAULT_WEEKLY_PERCENTAGE,
                    amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
                    dateMillis = (data["dateMillis"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                    note = (data["note"] as? String).orEmpty(),
                    createdAt = doc.getTimestamp("createdAt"),
                    updatedAt = doc.getTimestamp("updatedAt")
                ).normalized()
            } catch (_: Exception) {
                null
            }
        }
    }

    fun observeAguinaldoContributions(userId: String): Flow<List<AguinaldoContribution>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/aguinaldo_contributions"
        emitAll(
            db.collection("users").document(userId).collection("aguinaldo_contributions")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap -> snap.documents.mapNotNull { doc -> parseAguinaldoDocument(doc, userId) } }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    try {
                        val cached = db.collection("users").document(userId).collection("aguinaldo_contributions")
                            .get(Source.CACHE).await()
                        emit(cached.documents.mapNotNull { doc -> parseAguinaldoDocument(doc, userId) })
                    } catch (_: Exception) {
                        throw error
                    }
                }
        )
    }.flowOn(Dispatchers.IO)

    suspend fun saveAguinaldoContribution(contribution: AguinaldoContribution): Result<String> {
        val uid = requireUserId()
        val id = contribution.id.ifBlank { "agui_${UUID.randomUUID()}" }
        val docRef = db.collection("users").document(uid)
            .collection("aguinaldo_contributions").document(id)
        val normalized = contribution.copy(id = id, userId = uid).normalized()
        return try {
            val existsAlready = documentExistsOfflineFirst(
                docRef = docRef,
                knownExists = contribution.createdAt != null
            )
            if (existsAlready) {
                docRef.update(normalized.toUpdateMap()).awaitWithOfflineSupport()
            } else {
                docRef.set(normalized.toCreateMap(uid)).awaitWithOfflineSupport()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAguinaldoContribution(contributionId: String): Result<Unit> {
        val uid = requireUserId()
        require(contributionId.isNotBlank()) { "Aguinaldo contribution ID must not be blank" }
        val docRef = db.collection("users").document(uid)
            .collection("aguinaldo_contributions").document(contributionId)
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

    // --- PAYMENT CALENDAR NON-WORKING DAYS ("DÍAS INHÁBILES") ---

    private fun parsePaymentNonWorkingDayDocument(
        doc: DocumentSnapshot,
        fallbackUserId: String
    ): PaymentNonWorkingDay? {
        if (!doc.exists()) return null
        val fallbackKey = doc.id.trim()
        return try {
            val raw = doc.toObject(
                PaymentNonWorkingDay::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            if (raw != null) {
                val resolvedKey = raw.dateKey.trim().ifBlank { fallbackKey }
                if (!PaymentNonWorkingDay.isValidDateKey(resolvedKey)) return null
                raw.copy(
                    id = resolvedKey,
                    userId = raw.userId.ifBlank { fallbackUserId },
                    dateKey = resolvedKey,
                    dateMillis = raw.dateMillis.takeIf { it > 0L }
                        ?: PaymentPlan.parseDateKeyToLocalNoonMillis(resolvedKey)
                        ?: System.currentTimeMillis()
                )
            } else {
                null
            }
        } catch (_: Exception) {
            try {
                val data = doc.data ?: return null
                val resolvedKey = (data["dateKey"] as? String)?.trim()?.ifBlank { fallbackKey } ?: fallbackKey
                if (!PaymentNonWorkingDay.isValidDateKey(resolvedKey)) return null
                PaymentNonWorkingDay(
                    id = resolvedKey,
                    userId = (data["userId"] as? String)?.ifBlank { fallbackUserId } ?: fallbackUserId,
                    dateKey = resolvedKey,
                    dateMillis = (data["dateMillis"] as? Number)?.toLong()?.takeIf { it > 0L }
                        ?: PaymentPlan.parseDateKeyToLocalNoonMillis(resolvedKey)
                        ?: System.currentTimeMillis(),
                    note = (data["note"] as? String).orEmpty(),
                    createdAt = doc.getTimestamp("createdAt"),
                    updatedAt = doc.getTimestamp("updatedAt")
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun observePaymentNonWorkingDays(userId: String): Flow<List<PaymentNonWorkingDay>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/payment_non_working_days"
        emitAll(
            db.collection("users").document(userId).collection("payment_non_working_days")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap -> snap.documents.mapNotNull { doc -> parsePaymentNonWorkingDayDocument(doc, userId) } }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    try {
                        val cached = db.collection("users").document(userId)
                            .collection("payment_non_working_days")
                            .get(Source.CACHE).await()
                        emit(cached.documents.mapNotNull { doc -> parsePaymentNonWorkingDayDocument(doc, userId) })
                    } catch (_: Exception) {
                        throw error
                    }
                }
        )
    }.flowOn(Dispatchers.IO)

    suspend fun savePaymentNonWorkingDay(day: PaymentNonWorkingDay): Result<String> {
        val uid = requireUserId()
        val cleanKey = day.dateKey.trim().ifBlank { day.id.trim() }
        require(PaymentNonWorkingDay.isValidDateKey(cleanKey)) {
            "dateKey must be in yyyy-MM-dd format"
        }
        val docRef = db.collection("users").document(uid)
            .collection("payment_non_working_days").document(cleanKey)
        val normalized = day.copy(
            id = cleanKey,
            userId = uid,
            dateKey = cleanKey,
            dateMillis = day.dateMillis.takeIf { it > 0L }
                ?: PaymentPlan.parseDateKeyToLocalNoonMillis(cleanKey)
                ?: PaymentPlan.normalizeCalendarDateMillis(System.currentTimeMillis()),
            note = day.note.trim().take(120)
        )
        return try {
            val existsAlready = documentExistsOfflineFirst(
                docRef = docRef,
                knownExists = day.createdAt != null
            )
            if (existsAlready) {
                docRef.update(normalized.toUpdateMap()).awaitWithOfflineSupport()
            } else {
                docRef.set(normalized.toCreateMap(uid)).awaitWithOfflineSupport()
            }
            Result.success(cleanKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePaymentNonWorkingDay(dateKey: String): Result<Unit> {
        val uid = requireUserId()
        val cleanKey = dateKey.trim()
        require(PaymentNonWorkingDay.isValidDateKey(cleanKey)) {
            "dateKey must be in yyyy-MM-dd format"
        }
        val docRef = db.collection("users").document(uid)
            .collection("payment_non_working_days").document(cleanKey)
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

