package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Keep
@Immutable
@IgnoreExtraProperties
data class PosRouteSale(
    @DocumentId val id: String = "",
    val userId: String = "",
    val posKey: String = "JOSUE",
    val posName: String = "Josué",
    val dateKey: String = "",
    val quantity: Long = 1L,
    val unitPrice: Double = 0.0,
    val totalAmount: Double = 0.0,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val hasGpsFix: Boolean = false,
    val soldAtMillis: Long = 0L,
    val recordedByUid: String = "",
    val recordedByEmail: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUserId: String): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "userId" to ownerUserId,
            "posKey" to posKey.trim().ifBlank { "JOSUE" }.take(32),
            "posName" to posName.trim().ifBlank { "Josué" }.take(80),
            "dateKey" to dateKey.trim().ifBlank { todayDateKey() }.take(16),
            "quantity" to quantity.coerceIn(1L, 500L),
            "unitPrice" to unitPrice.coerceIn(0.0, 10000.0),
            "totalAmount" to totalAmount.coerceIn(0.01, 500000.0),
            "latitude" to latitude.coerceIn(-90.0, 90.0),
            "longitude" to longitude.coerceIn(-180.0, 180.0),
            "accuracyMeters" to accuracyMeters.coerceIn(0.0, 50000.0),
            "hasGpsFix" to hasGpsFix,
            "soldAtMillis" to (if (soldAtMillis > 0L) soldAtMillis else System.currentTimeMillis()),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (recordedByUid.isNotBlank()) {
            map["recordedByUid"] = recordedByUid.trim().take(128)
        }
        if (recordedByEmail.isNotBlank()) {
            map["recordedByEmail"] = recordedByEmail.trim().lowercase(Locale.ROOT).take(128)
        }
        if (recordedByName.isNotBlank()) {
            map["recordedByName"] = recordedByName.trim().take(120)
        }
        return map
    }

    companion object {
        fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        }
    }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class PosEmployeeAccess(
    @DocumentId val id: String = "",
    val ownerUserId: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val employeeEmail: String = "",
    val posKey: String = "",
    val posName: String = "",
    val unitPrice: Double = 20.0,
    val assignedDailyPieces: Long = 0L,
    val assignedDateKey: String = "",
    val isActive: Boolean = true,
    val hasPendingPayroll: Boolean = false,
    val pendingPayrollAmount: Double = 0.0,
    val pendingPayrollCount: Long = 0L,
    val pendingPayrollLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val cleanEmail = normalizeEmail(employeeEmail)
        return mapOf(
            "ownerUserId" to ownerUid,
            "employeeId" to employeeId.trim().ifBlank { cleanEmail }.take(128),
            "employeeName" to employeeName.trim().ifBlank { "Empleado" }.take(120),
            "employeeEmail" to cleanEmail,
            "posKey" to posKey.trim().ifBlank { "GENERAL" }.take(32),
            "posName" to posName.trim().ifBlank { "Punto de Venta" }.take(80),
            "unitPrice" to unitPrice.coerceIn(0.01, 10000.0),
            "assignedDailyPieces" to assignedDailyPieces.coerceIn(0L, 10000L),
            "assignedDateKey" to assignedDateKey.trim().ifBlank { PosRouteSale.todayDateKey() }.take(16),
            "isActive" to isActive,
            "hasPendingPayroll" to hasPendingPayroll,
            "pendingPayrollAmount" to pendingPayrollAmount.coerceIn(0.0, 1000000.0),
            "pendingPayrollCount" to pendingPayrollCount.coerceIn(0L, 100L),
            "pendingPayrollLabel" to pendingPayrollLabel.trim().take(140),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "employeeId" to employeeId.trim().ifBlank { normalizeEmail(employeeEmail) }.take(128),
        "employeeName" to employeeName.trim().ifBlank { "Empleado" }.take(120),
        "posKey" to posKey.trim().ifBlank { "GENERAL" }.take(32),
        "posName" to posName.trim().ifBlank { "Punto de Venta" }.take(80),
        "unitPrice" to unitPrice.coerceIn(0.01, 10000.0),
        "assignedDailyPieces" to assignedDailyPieces.coerceIn(0L, 10000L),
        "assignedDateKey" to assignedDateKey.trim().ifBlank { PosRouteSale.todayDateKey() }.take(16),
        "isActive" to isActive,
        "hasPendingPayroll" to hasPendingPayroll,
        "pendingPayrollAmount" to pendingPayrollAmount.coerceIn(0.0, 1000000.0),
        "pendingPayrollCount" to pendingPayrollCount.coerceIn(0L, 100L),
        "pendingPayrollLabel" to pendingPayrollLabel.trim().take(140),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        private val EMAIL_REGEX = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")

        fun normalizeEmail(raw: String?): String =
            raw.orEmpty().trim().lowercase(Locale.ROOT).take(128)

        fun isValidEmail(raw: String?): Boolean {
            val clean = normalizeEmail(raw)
            return clean.length in 5..128 && EMAIL_REGEX.matches(clean)
        }
    }
}

@Immutable
data class GpsCoordinateFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val capturedAtMillis: Long = System.currentTimeMillis()
)

@Immutable
data class RouteHotspot(
    val id: String,
    val rank: Int,
    val zoneLabel: String,
    val latitude: Double,
    val longitude: Double,
    val totalGorditasSold: Long,
    val totalRevenue: Double,
    val salesCount: Int,
    val demandScore: Double,
    val peakHourWindow: String,
    val distanceFromCurrentMeters: Double?,
    val lastSaleMillis: Long
)

@Immutable
data class OptimizedRoutePlan(
    val orderedStops: List<RouteHotspot> = emptyList(),
    val totalRouteDistanceMeters: Double = 0.0,
    val totalGeotaggedSales: Int = 0,
    val totalGeotaggedGorditas: Long = 0L,
    val topZoneSummary: String = "",
    val lastUpdatedMillis: Long = 0L
)

@Immutable
data class DailyRouteHistoryEntry(
    val dateKey: String,
    val displayDate: String,
    val isToday: Boolean,
    val totalPieces: Long,
    val totalRevenue: Double,
    val salesCount: Int,
    val allDaySales: List<PosRouteSale>,
    val chronologicalGpsSales: List<PosRouteSale>,
    val totalDistanceMeters: Double,
    val timeWindowLabel: String
)

@Immutable
data class MonitorPosStatusUiModel(
    val posKey: String,
    val posName: String,
    val employeeName: String,
    val employeeEmail: String,
    val hasEmailAccess: Boolean,
    val unitPrice: Double,
    val assignedDailyPieces: Long,
    val productionBreakdownLabel: String,
    val soldTodayPieces: Long,
    val soldTodayRevenue: Double,
    val salesCountToday: Int,
    val lastSaleMillis: Long,
    val todaySales: List<PosRouteSale>
) {
    val remainingPieces: Long
        get() = (assignedDailyPieces - soldTodayPieces).coerceAtLeast(0L)

    val progressFraction: Float
        get() = if (assignedDailyPieces > 0L) {
            (soldTodayPieces.toFloat() / assignedDailyPieces.toFloat()).coerceIn(0f, 1f)
        } else if (soldTodayPieces > 0L) {
            1f
        } else {
            0f
        }
}
