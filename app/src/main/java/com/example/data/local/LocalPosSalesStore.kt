package com.example.data.local

import android.content.Context
import com.example.data.model.PosEmployeeAccess
import com.example.data.model.PosRouteSale
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * On-device local storage for Point of Sale individual sales, daily quota caches,
 * and pending daily-summary background sync queue.
 *
 * Design guarantees:
 * 1. Individual sales, lunch toggles, and day closures are persisted ONLY on the device
 *    (never written as individual Firestore documents), automatically pruned after 7 days.
 * 2. Today's assigned daily pieces and employee access are cached locally so POS terminals
 *    open and operate 100% offline once the day's quota has been fetched.
 * 3. Only 1 daily summary document per (posKey, dateKey) is queued and synced to Firestore
 *    in the background whenever connectivity is available.
 */
class LocalPosSalesStore(appContext: Context) {

    private val prefs = appContext.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val lock = Any()

    private fun salesPrefKey(ownerUid: String, posKey: String): String {
        val cleanOwner = ownerUid.trim().ifBlank { "local" }
        val cleanPos = posKey.trim().uppercase(Locale.ROOT).ifBlank { "JOSUE" }
        return "local_sales_${cleanOwner}_$cleanPos"
    }

    private fun pendingSyncKey(ownerUid: String, posKey: String): String {
        val cleanOwner = ownerUid.trim().ifBlank { "local" }
        val cleanPos = posKey.trim().uppercase(Locale.ROOT).ifBlank { "JOSUE" }
        return "pending_summaries_${cleanOwner}_$cleanPos"
    }

    private fun employeeAccessKey(email: String): String {
        return "emp_access_${PosEmployeeAccess.normalizeEmail(email)}"
    }

    private fun josueQuotaKey(ownerUid: String): String {
        return "josue_quota_${ownerUid.trim().ifBlank { "local" }}"
    }

    data class CachedJosueDailyQuota(
        val dateKey: String = "",
        val posDisplayName: String = "Josué",
        val unitPrice: Double = 20.0,
        val configuredLunchPieces: Long = 0L,
        val productionAssignedPieces: Long = 0L,
        val productionBreakdownLabel: String = "",
        val linkedIncomeTxId: String = "",
        val confirmedLockedToday: Boolean = false
    )

    fun loadLocalSales(ownerUid: String, posKey: String): List<PosRouteSale> = synchronized(lock) {
        val key = salesPrefKey(ownerUid, posKey)
        val raw = prefs.getString(key, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        val parsed = deserializeSales(raw)
        val cutoff = PosRouteSale.dateKeyDaysAgo(LOCAL_RETENTION_DAYS)
        val pruned = parsed.filter { it.dateKey.isBlank() || it.dateKey >= cutoff }
        if (pruned.size != parsed.size) {
            prefs.edit().putString(key, serializeSales(pruned)).apply()
        }
        pruned.sortedByDescending { it.soldAtMillis }
    }

    fun upsertLocalSale(ownerUid: String, posKey: String, sale: PosRouteSale): List<PosRouteSale> = synchronized(lock) {
        val current = loadLocalSales(ownerUid, posKey).toMutableList()
        val idx = current.indexOfFirst { it.id == sale.id }
        if (idx >= 0) {
            current[idx] = sale
        } else {
            current.add(0, sale)
        }
        val cutoff = PosRouteSale.dateKeyDaysAgo(LOCAL_RETENTION_DAYS)
        val pruned = current
            .filter { it.dateKey.isBlank() || it.dateKey >= cutoff }
            .sortedByDescending { it.soldAtMillis }
        prefs.edit().putString(salesPrefKey(ownerUid, posKey), serializeSales(pruned)).apply()
        pruned
    }

    fun deleteLocalSale(ownerUid: String, posKey: String, saleId: String): List<PosRouteSale> = synchronized(lock) {
        if (saleId.isBlank()) return loadLocalSales(ownerUid, posKey)
        val updated = loadLocalSales(ownerUid, posKey).filterNot { it.id == saleId }
        prefs.edit().putString(salesPrefKey(ownerUid, posKey), serializeSales(updated)).apply()
        updated
    }

    fun deleteLocalSalesWhere(
        ownerUid: String,
        posKey: String,
        predicate: (PosRouteSale) -> Boolean
    ): List<PosRouteSale> = synchronized(lock) {
        val updated = loadLocalSales(ownerUid, posKey).filterNot(predicate)
        prefs.edit().putString(salesPrefKey(ownerUid, posKey), serializeSales(updated)).apply()
        updated
    }

    fun markSummaryPendingSync(ownerUid: String, posKey: String, dateKey: String) = synchronized(lock) {
        if (dateKey.isBlank()) return
        val key = pendingSyncKey(ownerUid, posKey)
        val existing = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet()
        existing.add(dateKey)
        prefs.edit().putStringSet(key, existing).apply()
    }

    fun clearSummaryPendingSync(ownerUid: String, posKey: String, dateKey: String) = synchronized(lock) {
        if (dateKey.isBlank()) return
        val key = pendingSyncKey(ownerUid, posKey)
        val existing = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet()
        if (existing.remove(dateKey)) {
            prefs.edit().putStringSet(key, existing).apply()
        }
    }

    fun getPendingSummaryDateKeys(ownerUid: String, posKey: String): Set<String> = synchronized(lock) {
        prefs.getStringSet(pendingSyncKey(ownerUid, posKey), emptySet()).orEmpty().toSet()
    }

    fun saveCachedEmployeeAccess(email: String, access: PosEmployeeAccess?) = synchronized(lock) {
        val cleanEmail = PosEmployeeAccess.normalizeEmail(email)
        if (!PosEmployeeAccess.isValidEmail(cleanEmail)) return
        val key = employeeAccessKey(cleanEmail)
        if (access == null) {
            prefs.edit().remove(key).apply()
            return
        }
        val obj = JSONObject().apply {
            put("id", access.id)
            put("ownerUserId", access.ownerUserId)
            put("employeeId", access.employeeId)
            put("employeeName", access.employeeName)
            put("employeeEmail", access.employeeEmail)
            put("posKey", access.posKey)
            put("posName", access.posName)
            put("unitPrice", access.unitPrice)
            put("assignedDailyPieces", access.assignedDailyPieces)
            put("assignedDateKey", access.assignedDateKey)
            put("isActive", access.isActive)
            put("hasPendingPayroll", access.hasPendingPayroll)
            put("pendingPayrollAmount", access.pendingPayrollAmount)
            put("pendingPayrollCount", access.pendingPayrollCount)
            put("pendingPayrollLabel", access.pendingPayrollLabel)
            put("lunchPieces", access.lunchPieces)
            put("confirmedLocked", access.confirmedLocked)
            put("adminOverrideActive", access.adminOverrideActive)
            put("adminOverrideSoldPieces", access.adminOverrideSoldPieces)
            put("adminOverrideLunchPieces", access.adminOverrideLunchPieces)
            put("adminOverrideLeftoverPieces", access.adminOverrideLeftoverPieces)
            put("adminOverrideRevenue", access.adminOverrideRevenue)
            put("adminOverrideAtMillis", access.adminOverrideAtMillis)
        }
        prefs.edit().putString(key, obj.toString()).apply()
    }

    fun loadCachedEmployeeAccess(email: String): PosEmployeeAccess? = synchronized(lock) {
        val cleanEmail = PosEmployeeAccess.normalizeEmail(email)
        if (!PosEmployeeAccess.isValidEmail(cleanEmail)) return null
        val raw = prefs.getString(employeeAccessKey(cleanEmail), null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            PosEmployeeAccess(
                id = obj.optString("id", cleanEmail),
                ownerUserId = obj.optString("ownerUserId", ""),
                employeeId = obj.optString("employeeId", ""),
                employeeName = obj.optString("employeeName", ""),
                employeeEmail = obj.optString("employeeEmail", cleanEmail),
                posKey = obj.optString("posKey", ""),
                posName = obj.optString("posName", ""),
                unitPrice = obj.optDouble("unitPrice", 20.0),
                assignedDailyPieces = obj.optLong("assignedDailyPieces", 0L),
                assignedDateKey = obj.optString("assignedDateKey", ""),
                isActive = obj.optBoolean("isActive", true),
                hasPendingPayroll = obj.optBoolean("hasPendingPayroll", false),
                pendingPayrollAmount = obj.optDouble("pendingPayrollAmount", 0.0),
                pendingPayrollCount = obj.optLong("pendingPayrollCount", 0L),
                pendingPayrollLabel = obj.optString("pendingPayrollLabel", ""),
                lunchPieces = obj.optLong("lunchPieces", 0L),
                confirmedLocked = obj.optBoolean("confirmedLocked", false),
                adminOverrideActive = obj.optBoolean("adminOverrideActive", false),
                adminOverrideSoldPieces = obj.optLong("adminOverrideSoldPieces", 0L),
                adminOverrideLunchPieces = obj.optLong("adminOverrideLunchPieces", 0L),
                adminOverrideLeftoverPieces = obj.optLong("adminOverrideLeftoverPieces", 0L),
                adminOverrideRevenue = obj.optDouble("adminOverrideRevenue", 0.0),
                adminOverrideAtMillis = obj.optLong("adminOverrideAtMillis", 0L)
            )
        }.getOrNull()
    }

    fun saveCachedJosueDailyQuota(ownerUid: String, quota: CachedJosueDailyQuota) = synchronized(lock) {
        if (ownerUid.isBlank()) return
        val obj = JSONObject().apply {
            put("dateKey", quota.dateKey)
            put("posDisplayName", quota.posDisplayName)
            put("unitPrice", quota.unitPrice)
            put("configuredLunchPieces", quota.configuredLunchPieces)
            put("productionAssignedPieces", quota.productionAssignedPieces)
            put("productionBreakdownLabel", quota.productionBreakdownLabel)
            put("linkedIncomeTxId", quota.linkedIncomeTxId)
            put("confirmedLockedToday", quota.confirmedLockedToday)
        }
        prefs.edit().putString(josueQuotaKey(ownerUid), obj.toString()).apply()
    }

    fun loadCachedJosueDailyQuota(ownerUid: String): CachedJosueDailyQuota? = synchronized(lock) {
        if (ownerUid.isBlank()) return null
        val raw = prefs.getString(josueQuotaKey(ownerUid), null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            CachedJosueDailyQuota(
                dateKey = obj.optString("dateKey", ""),
                posDisplayName = obj.optString("posDisplayName", "Josué"),
                unitPrice = obj.optDouble("unitPrice", 20.0),
                configuredLunchPieces = obj.optLong("configuredLunchPieces", 0L),
                productionAssignedPieces = obj.optLong("productionAssignedPieces", 0L),
                productionBreakdownLabel = obj.optString("productionBreakdownLabel", ""),
                linkedIncomeTxId = obj.optString("linkedIncomeTxId", ""),
                confirmedLockedToday = obj.optBoolean("confirmedLockedToday", false)
            )
        }.getOrNull()
    }

    private fun serializeSales(sales: List<PosRouteSale>): String {
        val arr = JSONArray()
        sales.forEach { sale ->
            val obj = JSONObject().apply {
                put("id", sale.id)
                put("userId", sale.userId)
                put("posKey", sale.posKey)
                put("posName", sale.posName)
                put("dateKey", sale.dateKey)
                put("quantity", sale.quantity)
                put("unitPrice", sale.unitPrice)
                put("totalAmount", sale.totalAmount)
                put("soldAtMillis", sale.soldAtMillis)
                put("recordedByUid", sale.recordedByUid)
                put("recordedByEmail", sale.recordedByEmail)
                put("recordedByName", sale.recordedByName)
                put("lunchEntry", sale.lunchEntry)
                put("dayClosedEntry", sale.dayClosedEntry)
                put("dailySummaryEntry", sale.dailySummaryEntry)
                put("manualDiscount", sale.manualDiscount)
                put("summaryLunchPieces", sale.summaryLunchPieces)
                put("summaryDayClosed", sale.summaryDayClosed)
                put("summaryLeftoverPieces", sale.summaryLeftoverPieces)
                put("summarySalesCount", sale.summarySalesCount)
                put("summaryDiscountedCount", sale.summaryDiscountedCount)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun deserializeSales(raw: String): List<PosRouteSale> {
        return runCatching {
            val arr = JSONArray(raw)
            val result = ArrayList<PosRouteSale>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                result.add(
                    PosRouteSale(
                        id = obj.optString("id", ""),
                        userId = obj.optString("userId", ""),
                        posKey = obj.optString("posKey", "JOSUE"),
                        posName = obj.optString("posName", "Josué"),
                        dateKey = obj.optString("dateKey", ""),
                        quantity = obj.optLong("quantity", 0L),
                        unitPrice = obj.optDouble("unitPrice", 20.0),
                        totalAmount = obj.optDouble("totalAmount", 0.0),
                        latitude = 0.0,
                        longitude = 0.0,
                        accuracyMeters = 0.0,
                        hasGpsFix = false,
                        soldAtMillis = obj.optLong("soldAtMillis", 0L),
                        recordedByUid = obj.optString("recordedByUid", ""),
                        recordedByEmail = obj.optString("recordedByEmail", ""),
                        recordedByName = obj.optString("recordedByName", ""),
                        lunchEntry = obj.optBoolean("lunchEntry", false),
                        dayClosedEntry = obj.optBoolean("dayClosedEntry", false),
                        dailySummaryEntry = obj.optBoolean("dailySummaryEntry", false),
                        manualDiscount = obj.optDouble("manualDiscount", 0.0),
                        summaryLunchPieces = obj.optLong("summaryLunchPieces", 0L),
                        summaryDayClosed = obj.optBoolean("summaryDayClosed", false),
                        summaryLeftoverPieces = obj.optLong("summaryLeftoverPieces", 0L),
                        summarySalesCount = obj.optLong("summarySalesCount", 0L),
                        summaryDiscountedCount = obj.optLong("summaryDiscountedCount", 0L)
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val PREFS_NAME = "pos_offline_local_sales_store_v1"
        private const val LOCAL_RETENTION_DAYS = 7
    }
}
