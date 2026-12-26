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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(authenticatedUserId: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUserId,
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

    companion object {
        fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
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
