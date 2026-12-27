package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.model.GpsCoordinateFix
import com.example.data.model.PosRouteSale
import com.example.data.model.RouteHotspot
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.RoundCap
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

data class StreetMapStopPin(
    val orderNumber: Int,
    val latitude: Double,
    val longitude: Double,
    val quantityLabel: String,
    val subtitle: String = ""
)

private fun hasConfiguredMapsApiKey(): Boolean {
    val key = BuildConfig.MAPS_API_KEY.trim()
    return key.isNotBlank() &&
        key != "MAPS_API_KEY_DEFAULT_VALUE" &&
        !key.startsWith("YOUR_", ignoreCase = true)
}

private fun createNumberedPinDescriptor(
    numberText: String,
    fillColorArgb: Int,
    density: Float
): BitmapDescriptor? = runCatching {
    val sizePx = (36f * density).roundToInt().coerceAtLeast(48)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val outerRadius = sizePx * 0.44f
    val innerRadius = sizePx * 0.36f

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(65, 0, 0, 0)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy + (2f * density), outerRadius, shadowPaint)

    val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, outerRadius, whitePaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColorArgb
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, innerRadius, fillPaint)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = if (numberText.length > 2) sizePx * 0.30f else sizePx * 0.38f
        isFakeBoldText = true
    }
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(numberText, cx, textY, textPaint)

    BitmapDescriptorFactory.fromBitmap(bitmap)
}.getOrNull()

private data class TileCoord(val z: Int, val x: Int, val y: Int)

private object StreetTileLoader {
    private val cache = LruCache<String, ImageBitmap>(96)

    fun getCached(coord: TileCoord): ImageBitmap? = synchronized(cache) {
        cache.get("${coord.z}/${coord.x}/${coord.y}")
    }

    suspend fun loadTile(coord: TileCoord): ImageBitmap? {
        val key = "${coord.z}/${coord.x}/${coord.y}"
        synchronized(cache) { cache.get(key) }?.let { return it }

        val urls = listOf(
            "https://basemaps.cartocdn.com/rastertiles/voyager/${coord.z}/${coord.x}/${coord.y}@2x.png",
            "https://tile.openstreetmap.org/${coord.z}/${coord.x}/${coord.y}.png"
        )
        val bitmap = withContext(Dispatchers.IO) {
            for (urlStr in urls) {
                val decoded = runCatching {
                    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5_000
                        readTimeout = 6_000
                        requestMethod = "GET"
                        setRequestProperty("User-Agent", "FinFlow-GorditasPOS/1.0 (Android)")
                        setRequestProperty("Accept", "image/png,image/*")
                    }
                    try {
                        if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                            conn.inputStream.use { stream ->
                                BitmapFactory.decodeStream(stream)?.asImageBitmap()
                            }
                        } else {
                            null
                        }
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
                if (decoded != null) return@withContext decoded
            }
            null
        }
        if (bitmap != null) {
            synchronized(cache) { cache.put(key, bitmap) }
        }
        return bitmap
    }
}

private const val TILE_WORLD_SIZE_PX = 256.0

private fun lonToWorldX(lon: Double, zoom: Int): Double {
    val scale = TILE_WORLD_SIZE_PX * 2.0.pow(zoom)
    return ((lon + 180.0) / 360.0) * scale
}

private fun latToWorldY(lat: Double, zoom: Int): Double {
    val clamped = lat.coerceIn(-85.05112878, 85.05112878)
    val rad = clamped * PI / 180.0
    val scale = TILE_WORLD_SIZE_PX * 2.0.pow(zoom)
    val mercN = ln(tan(PI / 4.0 + rad / 2.0))
    return (0.5 - mercN / (2.0 * PI)) * scale
}

private fun chooseBestZoom(
    lats: List<Double>,
    lngs: List<Double>,
    viewWidthPx: Float,
    viewHeightPx: Float
): Int {
    if (lats.isEmpty() || viewWidthPx <= 0f || viewHeightPx <= 0f) return 15
    val minLat = lats.min()
    val maxLat = lats.max()
    val minLng = lngs.min()
    val maxLng = lngs.max()
    if ((maxLat - minLat) < 0.0004 && (maxLng - minLng) < 0.0004) return 16

    val usableW = (viewWidthPx * 0.72).coerceAtLeast(120.0)
    val usableH = (viewHeightPx * 0.68).coerceAtLeast(100.0)
    for (z in 17 downTo 11) {
        val dx = kotlin.math.abs(lonToWorldX(maxLng, z) - lonToWorldX(minLng, z))
        val dy = kotlin.math.abs(latToWorldY(minLat, z) - latToWorldY(maxLat, z))
        if (dx <= usableW && dy <= usableH) {
            return z
        }
    }
    return 11
}

/**
 * Interactive route map backed by native Google Maps SDK when MAPS_API_KEY is configured
 * in AI Studio Secrets, with a graceful tile-based street map fallback if the key is not set.
 */
@Composable
fun StreetRouteMapView(
    stops: List<StreetMapStopPin>,
    currentLocation: GpsCoordinateFix?,
    routeColor: Color = Color(0xFF2563EB),
    titleBadge: String? = null,
    allowExpand: Boolean = true,
    modifier: Modifier = Modifier
) {
    var showFullScreen by remember { mutableStateOf(false) }

    StreetRouteMapCanvasSurface(
        stops = stops,
        currentLocation = currentLocation,
        routeColor = routeColor,
        titleBadge = titleBadge,
        showExpandButton = allowExpand,
        onExpandClick = { showFullScreen = true },
        modifier = modifier
    )

    if (showFullScreen && allowExpand) {
        Dialog(
            onDismissRequest = { showFullScreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = titleBadge ?: "Mapa de ruta",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        IconButton(onClick = { showFullScreen = false }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar mapa ampliado"
                            )
                        }
                    }
                    StreetRouteMapCanvasSurface(
                        stops = stops,
                        currentLocation = currentLocation,
                        routeColor = routeColor,
                        titleBadge = null,
                        showExpandButton = false,
                        onExpandClick = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StreetRouteMapCanvasSurface(
    stops: List<StreetMapStopPin>,
    currentLocation: GpsCoordinateFix?,
    routeColor: Color,
    titleBadge: String?,
    showExpandButton: Boolean,
    onExpandClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val useGoogleMaps = remember { hasConfiguredMapsApiKey() }
    if (useGoogleMaps) {
        GoogleRouteMapSurface(
            stops = stops,
            currentLocation = currentLocation,
            routeColor = routeColor,
            titleBadge = titleBadge,
            showExpandButton = showExpandButton,
            onExpandClick = onExpandClick,
            modifier = modifier
        )
    } else {
        FallbackTileRouteMapSurface(
            stops = stops,
            currentLocation = currentLocation,
            routeColor = routeColor,
            titleBadge = titleBadge,
            showExpandButton = showExpandButton,
            onExpandClick = onExpandClick,
            modifier = modifier
        )
    }
}

@Composable
private fun GoogleRouteMapSurface(
    stops: List<StreetMapStopPin>,
    currentLocation: GpsCoordinateFix?,
    routeColor: Color,
    titleBadge: String?,
    showExpandButton: Boolean,
    onExpandClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val coroutineScope = rememberCoroutineScope()
    var isMapLoaded by remember { mutableStateOf(false) }

    val allPoints = remember(stops, currentLocation) {
        buildList {
            stops.forEach { add(LatLng(it.latitude, it.longitude)) }
            currentLocation?.let { add(LatLng(it.latitude, it.longitude)) }
        }
    }

    val initialCenter = remember(allPoints) {
        if (allPoints.isEmpty()) {
            LatLng(21.8853, -102.2916)
        } else {
            val avgLat = (allPoints.minOf { it.latitude } + allPoints.maxOf { it.latitude }) / 2.0
            val avgLng = (allPoints.minOf { it.longitude } + allPoints.maxOf { it.longitude }) / 2.0
            LatLng(avgLat, avgLng)
        }
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialCenter, 14.5f)
    }

    val routePoints = remember(stops) {
        stops.map { LatLng(it.latitude, it.longitude) }
    }
    val liveLatLng = remember(currentLocation) {
        currentLocation?.let { LatLng(it.latitude, it.longitude) }
    }

    LaunchedEffect(isMapLoaded, allPoints) {
        if (!isMapLoaded || allPoints.isEmpty()) return@LaunchedEffect
        runCatching {
            if (allPoints.size == 1) {
                cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(allPoints.first(), 16f))
            } else {
                val builder = LatLngBounds.Builder()
                allPoints.forEach { builder.include(it) }
                val bounds = builder.build()
                val latSpan = kotlin.math.abs(bounds.northeast.latitude - bounds.southwest.latitude)
                val lngSpan = kotlin.math.abs(bounds.northeast.longitude - bounds.southwest.longitude)
                if (latSpan < 0.0004 && lngSpan < 0.0004) {
                    cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(bounds.center, 16f))
                } else {
                    val paddingPx = (48f * density).roundToInt()
                    cameraPositionState.move(CameraUpdateFactory.newLatLngBounds(bounds, paddingPx))
                }
            }
        }
    }

    val mapProperties = remember {
        MapProperties(
            mapType = MapType.NORMAL,
            isTrafficEnabled = false
        )
    }
    val mapUiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = false,
            compassEnabled = false,
            mapToolbarEnabled = false,
            myLocationButtonEnabled = false,
            rotationGesturesEnabled = false,
            tiltGesturesEnabled = false,
            scrollGesturesEnabled = true,
            zoomGesturesEnabled = true
        )
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .testTag("street_route_map_surface"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFE8EEF5),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                properties = mapProperties,
                uiSettings = mapUiSettings,
                onMapLoaded = { isMapLoaded = true }
            ) {
                if (liveLatLng != null && routePoints.isNotEmpty()) {
                    Polyline(
                        points = listOf(liveLatLng, routePoints.first()),
                        color = Color(0xFF0EA5E9),
                        width = 8f,
                        startCap = RoundCap(),
                        endCap = RoundCap(),
                        pattern = listOf(Dash(18f), Gap(12f))
                    )
                }

                if (routePoints.size >= 2) {
                    Polyline(
                        points = routePoints,
                        color = Color.White.copy(alpha = 0.92f),
                        width = 14f,
                        startCap = RoundCap(),
                        endCap = RoundCap()
                    )
                    Polyline(
                        points = routePoints,
                        color = routeColor,
                        width = 8.5f,
                        startCap = RoundCap(),
                        endCap = RoundCap()
                    )
                }

                if (liveLatLng != null) {
                    Circle(
                        center = liveLatLng,
                        radius = 28.0,
                        fillColor = Color(0xFF0284C7).copy(alpha = 0.22f),
                        strokeColor = Color(0xFF0284C7),
                        strokeWidth = 3f
                    )
                }

                if (isMapLoaded) {
                    stops.forEachIndexed { idx, stop ->
                        val pinColor = when {
                            idx == 0 -> Color(0xFF059669)
                            idx == stops.lastIndex && stops.size > 1 -> Color(0xFFDC2626)
                            else -> routeColor
                        }
                        val pinIcon = remember(stop.orderNumber, pinColor, density) {
                            createNumberedPinDescriptor(
                                numberText = stop.orderNumber.toString(),
                                fillColorArgb = pinColor.toArgb(),
                                density = density
                            )
                        }
                        val markerState = remember(stop.orderNumber, stop.latitude, stop.longitude) {
                            MarkerState(position = LatLng(stop.latitude, stop.longitude))
                        }
                        Marker(
                            state = markerState,
                            title = "Parada #${stop.orderNumber} • ${stop.quantityLabel}",
                            snippet = stop.subtitle.takeIf { it.isNotBlank() },
                            icon = pinIcon,
                            anchor = Offset(0.5f, 0.5f)
                        )
                    }
                }
            }

            if (!titleBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF0F172A).copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = titleBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showExpandButton) {
                    Surface(
                        onClick = onExpandClick,
                        shape = CircleShape,
                        color = Color(0xFF0F172A).copy(alpha = 0.78f),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("street_map_expand_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "Ampliar mapa",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0F172A).copy(alpha = 0.78f)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    runCatching {
                                        cameraPositionState.animate(CameraUpdateFactory.zoomIn())
                                    }
                                }
                            },
                            modifier = Modifier.testTag("street_map_zoom_in_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Acercar mapa",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    runCatching {
                                        cameraPositionState.animate(CameraUpdateFactory.zoomOut())
                                    }
                                }
                            },
                            modifier = Modifier.testTag("street_map_zoom_out_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Alejar mapa",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FallbackTileRouteMapSurface(
    stops: List<StreetMapStopPin>,
    currentLocation: GpsCoordinateFix?,
    routeColor: Color,
    titleBadge: String?,
    showExpandButton: Boolean,
    onExpandClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var zoomDelta by remember(stops.size, stops.firstOrNull()?.latitude, stops.lastOrNull()?.longitude) {
        mutableIntStateOf(0)
    }

    val allLats = remember(stops, currentLocation) {
        buildList {
            stops.forEach { add(it.latitude) }
            currentLocation?.let { add(it.latitude) }
        }
    }
    val allLngs = remember(stops, currentLocation) {
        buildList {
            stops.forEach { add(it.longitude) }
            currentLocation?.let { add(it.longitude) }
        }
    }

    val centerLat = remember(allLats) {
        if (allLats.isEmpty()) 21.8853 else (allLats.min() + allLats.max()) / 2.0
    }
    val centerLng = remember(allLngs) {
        if (allLngs.isEmpty()) -102.2916 else (allLngs.min() + allLngs.max()) / 2.0
    }

    val autoZoom = remember(allLats, allLngs, canvasSize) {
        chooseBestZoom(allLats, allLngs, canvasSize.width.toFloat(), canvasSize.height.toFloat())
    }
    val effectiveZoom = (autoZoom + zoomDelta).coerceIn(11, 18)

    val neededTiles = remember(centerLat, centerLng, effectiveZoom, canvasSize) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) {
            emptyList()
        } else {
            val centerX = lonToWorldX(centerLng, effectiveZoom)
            val centerY = latToWorldY(centerLat, effectiveZoom)
            val halfW = canvasSize.width / 2.0
            val halfH = canvasSize.height / 2.0
            val maxTileIndex = (1 shl effectiveZoom) - 1

            val minTileX = floor((centerX - halfW) / TILE_WORLD_SIZE_PX).toInt()
            val maxTileX = floor((centerX + halfW) / TILE_WORLD_SIZE_PX).toInt()
            val minTileY = max(0, floor((centerY - halfH) / TILE_WORLD_SIZE_PX).toInt())
            val maxTileY = min(maxTileIndex, floor((centerY + halfH) / TILE_WORLD_SIZE_PX).toInt())

            val list = mutableListOf<TileCoord>()
            val n = 1 shl effectiveZoom
            for (tx in minTileX..maxTileX) {
                val wrappedX = ((tx % n) + n) % n
                for (ty in minTileY..maxTileY) {
                    list.add(TileCoord(effectiveZoom, wrappedX, ty))
                }
            }
            list.distinct().take(28)
        }
    }

    var loadedTiles by remember { mutableStateOf<Map<TileCoord, ImageBitmap>>(emptyMap()) }
    var isLoadingTiles by remember { mutableStateOf(false) }

    LaunchedEffect(neededTiles) {
        if (neededTiles.isEmpty()) return@LaunchedEffect
        val initial = neededTiles.mapNotNull { coord ->
            StreetTileLoader.getCached(coord)?.let { coord to it }
        }.toMap()
        if (initial.isNotEmpty()) {
            loadedTiles = loadedTiles + initial
        }
        val missing = neededTiles.filter { it !in initial }
        if (missing.isEmpty()) {
            isLoadingTiles = false
            return@LaunchedEffect
        }
        isLoadingTiles = true
        val fetched = coroutineScope {
            missing.map { coord ->
                async {
                    StreetTileLoader.loadTile(coord)?.let { coord to it }
                }
            }.awaitAll().filterNotNull().toMap()
        }
        if (fetched.isNotEmpty()) {
            loadedTiles = (loadedTiles + fetched).filterKeys { it in neededTiles }
        }
        isLoadingTiles = false
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .testTag("street_route_map_surface"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFE8EEF5),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                drawRect(color = Color(0xFFEAEFF4))

                val centerX = lonToWorldX(centerLng, effectiveZoom)
                val centerY = latToWorldY(centerLat, effectiveZoom)
                val n = 1 shl effectiveZoom
                val minTileX = floor((centerX - w / 2.0) / TILE_WORLD_SIZE_PX).toInt()
                val maxTileX = floor((centerX + w / 2.0) / TILE_WORLD_SIZE_PX).toInt()
                val minTileY = max(0, floor((centerY - h / 2.0) / TILE_WORLD_SIZE_PX).toInt())
                val maxTileY = min(n - 1, floor((centerY + h / 2.0) / TILE_WORLD_SIZE_PX).toInt())

                val tilePx = ceil(TILE_WORLD_SIZE_PX).toInt()
                for (tx in minTileX..maxTileX) {
                    val wrappedX = ((tx % n) + n) % n
                    val drawLeft = ((tx * TILE_WORLD_SIZE_PX) - centerX + w / 2.0).roundToInt()
                    for (ty in minTileY..maxTileY) {
                        val drawTop = ((ty * TILE_WORLD_SIZE_PX) - centerY + h / 2.0).roundToInt()
                        val bmp = loadedTiles[TileCoord(effectiveZoom, wrappedX, ty)]
                        if (bmp != null) {
                            drawImage(
                                image = bmp,
                                dstOffset = IntOffset(drawLeft, drawTop),
                                dstSize = IntSize(tilePx + 1, tilePx + 1)
                            )
                        }
                    }
                }

                fun project(lat: Double, lng: Double): Offset {
                    val px = (lonToWorldX(lng, effectiveZoom) - centerX + w / 2.0).toFloat()
                    val py = (latToWorldY(lat, effectiveZoom) - centerY + h / 2.0).toFloat()
                    return Offset(px, py)
                }

                val stopOffsets = stops.map { project(it.latitude, it.longitude) }
                val liveOffset = currentLocation?.let { project(it.latitude, it.longitude) }

                if (liveOffset != null && stopOffsets.isNotEmpty()) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.85f),
                        start = liveOffset,
                        end = stopOffsets.first(),
                        strokeWidth = 9f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF0EA5E9),
                        start = liveOffset,
                        end = stopOffsets.first(),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    )
                }

                for (i in 0 until stopOffsets.lastIndex) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.92f),
                        start = stopOffsets[i],
                        end = stopOffsets[i + 1],
                        strokeWidth = 11f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = routeColor,
                        start = stopOffsets[i],
                        end = stopOffsets[i + 1],
                        strokeWidth = 6f,
                        cap = StrokeCap.Round
                    )
                }

                if (liveOffset != null) {
                    drawCircle(
                        color = Color(0xFF0284C7).copy(alpha = 0.24f),
                        radius = 22f,
                        center = liveOffset
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 11f,
                        center = liveOffset
                    )
                    drawCircle(
                        color = Color(0xFF0284C7),
                        radius = 7.5f,
                        center = liveOffset
                    )
                }

                val textPaint = Paint().apply {
                    color = android.graphics.Color.WHITE
                    textAlign = Paint.Align.CENTER
                    textSize = 26f
                    isFakeBoldText = true
                    isAntiAlias = true
                }

                stopOffsets.forEachIndexed { idx, pt ->
                    val stop = stops[idx]
                    val pinColor = when {
                        idx == 0 -> Color(0xFF059669)
                        idx == stopOffsets.lastIndex && stopOffsets.size > 1 -> Color(0xFFDC2626)
                        else -> routeColor
                    }
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.24f),
                        radius = 19f,
                        center = Offset(pt.x, pt.y + 3f)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 18.5f,
                        center = pt
                    )
                    drawCircle(
                        color = pinColor,
                        radius = 15f,
                        center = pt
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.25f),
                        radius = 15f,
                        center = pt,
                        style = Stroke(width = 1.5f)
                    )
                    val textY = pt.y - (textPaint.descent() + textPaint.ascent()) / 2f
                    drawContext.canvas.nativeCanvas.drawText(
                        stop.orderNumber.toString(),
                        pt.x,
                        textY,
                        textPaint
                    )
                }
            }

            if (!titleBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF0F172A).copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = titleBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            if (isLoadingTiles && loadedTiles.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0F172A).copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Cargando mapa...",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showExpandButton) {
                    Surface(
                        onClick = onExpandClick,
                        shape = CircleShape,
                        color = Color(0xFF0F172A).copy(alpha = 0.78f),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("street_map_expand_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "Ampliar mapa",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0F172A).copy(alpha = 0.78f)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = { zoomDelta = (zoomDelta + 1).coerceAtMost(4) },
                            modifier = Modifier.testTag("street_map_zoom_in_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Acercar mapa",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { zoomDelta = (zoomDelta - 1).coerceAtLeast(-4) },
                            modifier = Modifier.testTag("street_map_zoom_out_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Alejar mapa",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = "© OpenStreetMap • CARTO",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = Color(0xFF334155),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                Text(
                    text = "Configura MAPS_API_KEY en Secrets",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
    }
}

fun List<RouteHotspot>.toStreetMapPins(): List<StreetMapStopPin> = map { stop ->
    StreetMapStopPin(
        orderNumber = stop.rank,
        latitude = stop.latitude,
        longitude = stop.longitude,
        quantityLabel = "${stop.totalGorditasSold} pz",
        subtitle = stop.zoneLabel
    )
}

fun List<PosRouteSale>.toChronologicalStreetMapPins(): List<StreetMapStopPin> =
    filter { it.hasGpsFix && !(it.latitude == 0.0 && it.longitude == 0.0) }
        .sortedBy { it.soldAtMillis }
        .mapIndexed { idx, sale ->
            StreetMapStopPin(
                orderNumber = idx + 1,
                latitude = sale.latitude,
                longitude = sale.longitude,
                quantityLabel = "${sale.quantity} pz"
            )
        }
