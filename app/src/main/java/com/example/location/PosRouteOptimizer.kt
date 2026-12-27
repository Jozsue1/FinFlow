package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.data.model.DailyRouteHistoryEntry
import com.example.data.model.GpsCoordinateFix
import com.example.data.model.OptimizedRoutePlan
import com.example.data.model.PosRouteSale
import com.example.data.model.RouteHotspot
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real Android LocationManager helper + Haversine Hotspot Clustering + 2-opt Optimal Route Planner
 * for Josué's mobile gordita sales.
 */
object PosRouteOptimizer {
    private const val TAG = "PosRouteOptimizer"
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val CLUSTER_RADIUS_METERS = 120.0
    private const val MAX_ROUTE_WAYPOINTS = 10

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationEnabled(context: Context): Boolean {
        val lm = context.getSystemService(LocationManager::class.java) ?: return false
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    /**
     * Starts continuous foreground GPS + Network location updates while POS Josué is active.
     * Returns an idempotent stop/cleanup lambda. Uses only foreground location permissions.
     */
    @SuppressLint("MissingPermission")
    fun startContinuousLocationUpdates(
        context: Context,
        minTimeMs: Long = 5_000L,
        minDistanceMeters: Float = 8f,
        onLocationFix: (GpsCoordinateFix) -> Unit
    ): () -> Unit {
        if (!hasLocationPermission(context)) return {}
        val lm = context.getSystemService(LocationManager::class.java) ?: return {}

        // Emit freshest cached fix immediately if present
        getBestLastKnownFix(context)?.let(onLocationFix)

        val listener = LocationListener { location ->
            if (!(location.latitude == 0.0 && location.longitude == 0.0)) {
                onLocationFix(location.toCoordinateFix())
            }
        }

        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { lm.isProviderEnabled(LocationManager.FUSED_PROVIDER) }.getOrDefault(false)
            ) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }

        var registered = false
        for (provider in providers) {
            runCatching {
                lm.requestLocationUpdates(
                    provider,
                    minTimeMs,
                    minDistanceMeters,
                    listener,
                    Looper.getMainLooper()
                )
                registered = true
            }.onFailure { err ->
                Log.w(TAG, "Unable to start continuous location updates on $provider: ${err.message}")
            }
        }

        return {
            if (registered) {
                runCatching { lm.removeUpdates(listener) }
            }
        }
    }

    /**
     * Returns the freshest real last-known GPS/Network/Fused fix immediately (non-blocking) if available.
     */
    @SuppressLint("MissingPermission")
    fun getBestLastKnownFix(context: Context): GpsCoordinateFix? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (loc.latitude == 0.0 && loc.longitude == 0.0) continue
            if (best == null || isBetterLocation(loc, best)) {
                best = loc
            }
        }
        return best?.toCoordinateFix()
    }

    /**
     * Captures a fresh real GPS fix using LocationManagerCompat.getCurrentLocation with a fast timeout,
     * falling back gracefully to the freshest last-known fix so street sales stay instantaneous.
     */
    @SuppressLint("MissingPermission")
    suspend fun captureCurrentFix(
        context: Context,
        timeoutMillis: Long = 3_500L
    ): GpsCoordinateFix? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null

        val cached = getBestLastKnownFix(context)
        val now = System.currentTimeMillis()
        // If we already have a very fresh (< 20s) accurate (< 35m) fix, return immediately for ultra-fast POS UX
        if (cached != null && (now - cached.capturedAtMillis) <= 20_000L && cached.accuracyMeters <= 35.0) {
            return cached
        }

        val preferredProvider = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { lm.isProviderEnabled(LocationManager.FUSED_PROVIDER) }.getOrDefault(false) ->
                LocationManager.FUSED_PROVIDER
            runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                LocationManager.GPS_PROVIDER
            runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                LocationManager.NETWORK_PROVIDER
            else -> null
        }

        val fresh = if (preferredProvider != null) {
            withTimeoutOrNull(timeoutMillis) {
                requestSingleLocation(context, lm, preferredProvider)
            }
        } else {
            null
        }

        return fresh?.toCoordinateFix() ?: cached
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocation(
        context: Context,
        lm: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        val cancelSignal = CancellationSignal()
        cont.invokeOnCancellation {
            runCatching { cancelSignal.cancel() }
        }
        try {
            LocationManagerCompat.getCurrentLocation(
                lm,
                provider,
                cancelSignal,
                ContextCompat.getMainExecutor(context)
            ) { location ->
                if (cont.isActive) {
                    cont.resume(location)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query current location from $provider: ${e.message}")
            if (cont.isActive) cont.resume(null)
        }
    }

    private fun isBetterLocation(candidate: Location, currentBest: Location): Boolean {
        val timeDelta = candidate.time - currentBest.time
        val isMuchNewer = timeDelta > 60_000L
        val isMuchOlder = timeDelta < -60_000L
        if (isMuchNewer) return true
        if (isMuchOlder) return false
        return candidate.accuracy < currentBest.accuracy
    }

    private fun Location.toCoordinateFix(): GpsCoordinateFix = GpsCoordinateFix(
        latitude = latitude.coerceIn(-90.0, 90.0),
        longitude = longitude.coerceIn(-180.0, 180.0),
        accuracyMeters = accuracy.toDouble().coerceAtLeast(0.0),
        capturedAtMillis = if (time > 0L) time else System.currentTimeMillis()
    )

    /**
     * Exact Haversine great-circle distance in meters between two WGS84 coordinates.
     */
    fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2.0).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2.0).pow(2)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Spatial clustering + recency-weighted demand scoring + 2-opt TSP route optimization.
     * Automatically updates every time a new GPS-tagged sale is recorded!
     */
    fun computeOptimalRoute(
        allSales: List<PosRouteSale>,
        currentLocation: GpsCoordinateFix?,
        nowMillis: Long = System.currentTimeMillis()
    ): OptimizedRoutePlan {
        val geoSales = allSales.filter {
            !it.lunchEntry &&
                !it.dayClosedEntry &&
                it.hasGpsFix &&
                it.quantity > 0L &&
                !(it.latitude == 0.0 && it.longitude == 0.0) &&
                it.latitude in -90.0..90.0 &&
                it.longitude in -180.0..180.0
        }
        if (geoSales.isEmpty()) {
            return OptimizedRoutePlan(
                orderedStops = emptyList(),
                totalRouteDistanceMeters = 0.0,
                totalGeotaggedSales = 0,
                totalGeotaggedGorditas = 0L,
                topZoneSummary = "",
                lastUpdatedMillis = nowMillis
            )
        }

        // 1. Greedy density-seeded spatial clustering (120m radius)
        val clusters = mutableListOf<MutableList<PosRouteSale>>()
        val sortedByQtyDesc = geoSales.sortedByDescending { it.quantity }
        for (sale in sortedByQtyDesc) {
            var matchedCluster: MutableList<PosRouteSale>? = null
            var bestDist = Double.MAX_VALUE
            for (cluster in clusters) {
                val cLat = cluster.map { it.latitude }.average()
                val cLng = cluster.map { it.longitude }.average()
                val d = haversineMeters(sale.latitude, sale.longitude, cLat, cLng)
                if (d <= CLUSTER_RADIUS_METERS && d < bestDist) {
                    bestDist = d
                    matchedCluster = cluster
                }
            }
            if (matchedCluster != null) {
                matchedCluster.add(sale)
            } else {
                clusters.add(mutableListOf(sale))
            }
        }

        // 2. Score each hotspot by total gorditas sold + recency decay (half-life ~21 days) + consistency
        val rawHotspots = clusters.mapIndexed { idx, cluster ->
            val totalQty = cluster.sumOf { it.quantity }
            val totalRev = cluster.sumOf { it.totalAmount }
            val weightSum = cluster.sumOf { it.quantity.toDouble() }.coerceAtLeast(1.0)
            val weightedLat = cluster.sumOf { it.latitude * it.quantity.toDouble() } / weightSum
            val weightedLng = cluster.sumOf { it.longitude * it.quantity.toDouble() } / weightSum
            val lastMillis = cluster.maxOfOrNull { it.soldAtMillis } ?: nowMillis

            val demandScore = cluster.sumOf { s ->
                val ageDays = ((nowMillis - s.soldAtMillis).coerceAtLeast(0L) / 86_400_000.0)
                val recencyWeight = 0.45 + 0.55 * exp(-ageDays / 21.0)
                s.quantity.toDouble() * recencyWeight
            } * (1.0 + (cluster.size.coerceAtMost(10) * 0.06))

            val peakWindow = computePeakHourWindow(cluster)
            val distFromNow = currentLocation?.let {
                haversineMeters(it.latitude, it.longitude, weightedLat, weightedLng)
            }

            RouteHotspot(
                id = "zone_${idx + 1}_${String.format(Locale.US, "%.4f_%.4f", weightedLat, weightedLng)}",
                rank = idx + 1,
                zoneLabel = "Zona #${idx + 1}",
                latitude = weightedLat,
                longitude = weightedLng,
                totalGorditasSold = totalQty,
                totalRevenue = totalRev,
                salesCount = cluster.size,
                demandScore = demandScore,
                peakHourWindow = peakWindow,
                distanceFromCurrentMeters = distFromNow,
                lastSaleMillis = lastMillis
            )
        }
            .sortedByDescending { it.demandScore }
            .take(MAX_ROUTE_WAYPOINTS)

        // 3. Build optimal visiting order:
        //    Start at current GPS (or top-selling hotspot), choose next stop balancing proximity & demand,
        //    then refine path with 2-opt swaps to eliminate backtracking!
        val ordered = optimizeStopSequence(rawHotspots, currentLocation).mapIndexed { idx, stop ->
            stop.copy(
                rank = idx + 1,
                zoneLabel = "Parada ${idx + 1}"
            )
        }

        // 4. Compute total route length in meters
        var totalMeters = 0.0
        if (ordered.isNotEmpty()) {
            if (currentLocation != null) {
                totalMeters += haversineMeters(
                    currentLocation.latitude,
                    currentLocation.longitude,
                    ordered.first().latitude,
                    ordered.first().longitude
                )
            }
            for (i in 0 until ordered.lastIndex) {
                totalMeters += haversineMeters(
                    ordered[i].latitude,
                    ordered[i].longitude,
                    ordered[i + 1].latitude,
                    ordered[i + 1].longitude
                )
            }
        }

        val bestStop = ordered.maxByOrNull { it.totalGorditasSold }
        val topSummary = if (bestStop != null) {
            "${bestStop.zoneLabel}: ${bestStop.totalGorditasSold} gorditas (${bestStop.peakHourWindow})"
        } else {
            ""
        }

        return OptimizedRoutePlan(
            orderedStops = ordered,
            totalRouteDistanceMeters = totalMeters,
            totalGeotaggedSales = geoSales.size,
            totalGeotaggedGorditas = geoSales.sumOf { it.quantity },
            topZoneSummary = topSummary,
            lastUpdatedMillis = nowMillis
        )
    }

    private fun optimizeStopSequence(
        stops: List<RouteHotspot>,
        startFix: GpsCoordinateFix?
    ): List<RouteHotspot> {
        if (stops.size <= 2) return stops

        val remaining = stops.toMutableList()
        val route = mutableListOf<RouteHotspot>()

        // Pick anchor stop: closest high-value stop to user's current position, or #1 highest demand if no fix
        var curLat: Double
        var curLng: Double
        if (startFix != null) {
            curLat = startFix.latitude
            curLng = startFix.longitude
        } else {
            val anchor = remaining.removeAt(0)
            route.add(anchor)
            curLat = anchor.latitude
            curLng = anchor.longitude
        }

        // Nearest-neighbor weighted gently by demand score so we favor nearby strong zones first
        while (remaining.isNotEmpty()) {
            val maxDemand = remaining.maxOf { it.demandScore }.coerceAtLeast(1.0)
            val next = remaining.minBy { candidate ->
                val distMeters = haversineMeters(curLat, curLng, candidate.latitude, candidate.longitude)
                val demandBonusFactor = 1.0 - 0.22 * (candidate.demandScore / maxDemand)
                distMeters * demandBonusFactor
            }
            remaining.remove(next)
            route.add(next)
            curLat = next.latitude
            curLng = next.longitude
        }

        // 2-opt local refinement to eliminate crossing loops (keeping start anchored)
        if (route.size >= 4) {
            var improved = true
            var iterations = 0
            while (improved && iterations < 24) {
                improved = false
                iterations++
                for (i in 0 until route.size - 2) {
                    for (j in i + 2 until route.size) {
                        val currentDist = legCost(route, startFix, i, j)
                        reverseSublist(route, i + 1, j)
                        val newDist = legCost(route, startFix, i, j)
                        if (newDist + 1.0 < currentDist) {
                            improved = true
                        } else {
                            reverseSublist(route, i + 1, j)
                        }
                    }
                }
            }
        }
        return route
    }

    private fun legCost(
        route: List<RouteHotspot>,
        startFix: GpsCoordinateFix?,
        i: Int,
        j: Int
    ): Double {
        var total = 0.0
        if (startFix != null && route.isNotEmpty()) {
            total += haversineMeters(startFix.latitude, startFix.longitude, route[0].latitude, route[0].longitude)
        }
        for (k in 0 until route.lastIndex) {
            total += haversineMeters(route[k].latitude, route[k].longitude, route[k + 1].latitude, route[k + 1].longitude)
        }
        return total
    }

    private fun <T> reverseSublist(list: MutableList<T>, fromInclusive: Int, toInclusive: Int) {
        var l = fromInclusive
        var r = toInclusive
        while (l < r) {
            val tmp = list[l]
            list[l] = list[r]
            list[r] = tmp
            l++
            r--
        }
    }

    private fun computePeakHourWindow(sales: List<PosRouteSale>): String {
        if (sales.isEmpty()) return "Todo el día"
        val cal = Calendar.getInstance()
        val hourWeights = mutableMapOf<Int, Long>()
        sales.forEach { s ->
            if (s.soldAtMillis > 0L) {
                cal.timeInMillis = s.soldAtMillis
                val hr = cal.get(Calendar.HOUR_OF_DAY)
                hourWeights[hr] = (hourWeights[hr] ?: 0L) + s.quantity
            }
        }
        val peakHour = hourWeights.maxByOrNull { it.value }?.key ?: return "Todo el día"
        val endHour = (peakHour + 2).coerceAtMost(23)
        return String.format(Locale.US, "%02d:00 - %02d:00", peakHour, endHour)
    }

    fun formatDistance(meters: Double): String {
        return if (meters < 1000.0) {
            "${meters.toInt().coerceAtLeast(1)} m"
        } else {
            String.format(Locale.US, "%.1f km", meters / 1000.0)
        }
    }

    /**
     * Builds an official Google Maps multi-stop driving route URI from the seller's live GPS
     * through all optimized high-selling stops.
     */
    fun buildGoogleMapsRouteUri(
        orderedStops: List<RouteHotspot>,
        currentLocation: GpsCoordinateFix?
    ): Uri? {
        if (orderedStops.isEmpty()) return null
        val destination = orderedStops.last()
        val builder = Uri.parse("https://www.google.com/maps/dir/").buildUpon()
            .appendQueryParameter("api", "1")
            .appendQueryParameter("travelmode", "driving")
            .appendQueryParameter(
                "destination",
                String.format(Locale.US, "%.6f,%.6f", destination.latitude, destination.longitude)
            )
        if (currentLocation != null) {
            builder.appendQueryParameter(
                "origin",
                String.format(Locale.US, "%.6f,%.6f", currentLocation.latitude, currentLocation.longitude)
            )
        }
        val intermediates = if (orderedStops.size > 1) orderedStops.dropLast(1) else emptyList()
        if (intermediates.isNotEmpty()) {
            val waypointsParam = intermediates.joinToString("|") { stop ->
                String.format(Locale.US, "%.6f,%.6f", stop.latitude, stop.longitude)
            }
            builder.appendQueryParameter("waypoints", waypointsParam)
        }
        return builder.build()
    }

    /**
     * Groups all sales for a POS by dateKey (descending) and computes the exact chronological
     * GPS path followed each day, distance traveled, time window, and totals.
     */
    fun buildDailyRouteHistory(
        allSales: List<PosRouteSale>,
        todayKey: String = PosRouteSale.todayDateKey()
    ): List<DailyRouteHistoryEntry> {
        if (allSales.isEmpty()) return emptyList()
        val parseKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val displayFmt = SimpleDateFormat("EEE d MMM", Locale("es", "MX"))
        val timeFmt = SimpleDateFormat("hh:mm a", Locale("es", "MX"))

        return allSales
            .groupBy { it.dateKey.ifBlank { PosRouteSale.todayDateKey(it.soldAtMillis) } }
            .entries
            .sortedByDescending { it.key }
            .map { (dateKey, daySales) ->
                val sortedDesc = daySales.sortedByDescending { it.soldAtMillis }
                val sortedChrono = daySales.sortedBy { it.soldAtMillis }
                val gpsSales = sortedChrono.filter {
                    it.hasGpsFix && !(it.latitude == 0.0 && it.longitude == 0.0) &&
                        it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0
                }
                var distMeters = 0.0
                for (i in 0 until gpsSales.lastIndex) {
                    distMeters += haversineMeters(
                        gpsSales[i].latitude,
                        gpsSales[i].longitude,
                        gpsSales[i + 1].latitude,
                        gpsSales[i + 1].longitude
                    )
                }

                val parsedDate = runCatching { parseKey.parse(dateKey) }.getOrNull()
                val rawLabel = if (parsedDate != null) {
                    displayFmt.format(parsedDate)
                        .replace(".", "")
                        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("es", "MX")) else it.toString() }
                } else {
                    dateKey
                }
                val isToday = dateKey == todayKey
                val displayDate = if (isToday) "Hoy • $rawLabel" else rawLabel

                val firstMs = sortedChrono.firstOrNull { it.soldAtMillis > 0L }?.soldAtMillis ?: 0L
                val lastMs = sortedChrono.lastOrNull { it.soldAtMillis > 0L }?.soldAtMillis ?: 0L
                val windowLabel = when {
                    firstMs > 0L && lastMs > firstMs ->
                        "${timeFmt.format(Date(firstMs))} – ${timeFmt.format(Date(lastMs))}"
                    firstMs > 0L -> timeFmt.format(Date(firstMs))
                    else -> ""
                }

                val paidSales = daySales.filter { !it.lunchEntry && !it.dayClosedEntry }
                val lunchPiecesDay = daySales.filter { it.lunchEntry }.sumOf { it.quantity }
                val closeEntry = daySales.firstOrNull { it.dayClosedEntry }
                val isDayClosed = closeEntry != null
                val leftoverPiecesDay = closeEntry?.quantity?.coerceAtLeast(0L) ?: 0L
                val totalDiscountDay = paidSales.sumOf { it.manualDiscount.coerceAtLeast(0.0) }
                val discountedCountDay = paidSales.count { it.manualDiscount > 0.005 }

                DailyRouteHistoryEntry(
                    dateKey = dateKey,
                    displayDate = displayDate,
                    isToday = isToday,
                    totalPieces = paidSales.sumOf { it.quantity },
                    totalRevenue = paidSales.sumOf { it.totalAmount },
                    salesCount = paidSales.size,
                    allDaySales = sortedDesc,
                    chronologicalGpsSales = gpsSales,
                    totalDistanceMeters = distMeters,
                    timeWindowLabel = windowLabel,
                    lunchPieces = lunchPiecesDay,
                    totalManualDiscount = totalDiscountDay,
                    discountedSalesCount = discountedCountDay,
                    isDayClosed = isDayClosed,
                    leftoverPieces = leftoverPiecesDay
                )
            }
    }

    /**
     * Builds a Google Maps multi-stop URI reproducing the chronological route followed on a saved day.
     */
    fun buildGoogleMapsDayRouteUri(chronologicalGpsSales: List<PosRouteSale>): Uri? {
        val valid = chronologicalGpsSales.filter {
            it.hasGpsFix && !(it.latitude == 0.0 && it.longitude == 0.0)
        }
        if (valid.isEmpty()) return null
        // Sample down to at most 10 waypoints if a day had many stops
        val sampled = if (valid.size <= 10) {
            valid
        } else {
            val step = (valid.size - 1).toDouble() / 9.0
            (0..9).map { idx -> valid[(idx * step).toInt().coerceIn(0, valid.lastIndex)] }.distinctBy { it.id }
        }
        val origin = sampled.first()
        val destination = sampled.last()
        val builder = Uri.parse("https://www.google.com/maps/dir/").buildUpon()
            .appendQueryParameter("api", "1")
            .appendQueryParameter("travelmode", "driving")
            .appendQueryParameter(
                "destination",
                String.format(Locale.US, "%.6f,%.6f", destination.latitude, destination.longitude)
            )
        if (sampled.size >= 2) {
            builder.appendQueryParameter(
                "origin",
                String.format(Locale.US, "%.6f,%.6f", origin.latitude, origin.longitude)
            )
        }
        val intermediates = if (sampled.size > 2) sampled.subList(1, sampled.lastIndex) else emptyList()
        if (intermediates.isNotEmpty()) {
            builder.appendQueryParameter(
                "waypoints",
                intermediates.joinToString("|") { s ->
                    String.format(Locale.US, "%.6f,%.6f", s.latitude, s.longitude)
                }
            )
        }
        return builder.build()
    }
}
