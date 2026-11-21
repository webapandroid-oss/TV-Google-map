package com.android.app.tvmap.ui.map

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.android.app.tvmap.model.LocationCategory
import com.android.app.tvmap.model.LocationPoint
import com.android.app.tvmap.model.MapLayerType
import com.android.app.tvmap.model.MapOverlay
import com.android.app.tvmap.model.NavigationRoute
import com.android.app.tvmap.ui.theme.GoogleBlue
import com.android.app.tvmap.ui.theme.GoogleGreen
import com.android.app.tvmap.ui.theme.GoogleRed
import com.android.app.tvmap.ui.theme.GoogleYellow
import com.android.app.tvmap.ui.theme.MapContourTerrain
import com.android.app.tvmap.ui.theme.MapLandDay
import com.android.app.tvmap.ui.theme.MapLandNight
import com.android.app.tvmap.ui.theme.MapLandSatellite
import com.android.app.tvmap.ui.theme.MapLandTerrain
import com.android.app.tvmap.ui.theme.MapOceanDay
import com.android.app.tvmap.ui.theme.MapOceanNight
import com.android.app.tvmap.ui.theme.MapOceanSatellite
import com.android.app.tvmap.ui.theme.MapOceanTerrain
import com.android.app.tvmap.ui.theme.MapRoadNight
import com.android.app.tvmap.ui.theme.TvAccentFocus
import com.android.app.tvmap.ui.theme.TvSurface
import com.android.app.tvmap.ui.theme.TvTextPrimary
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

private val continentalOutlines = listOf(
    listOf(-165.0 to 65.0, -140.0 to 70.0, -100.0 to 75.0, -60.0 to 60.0, -65.0 to 45.0, -75.0 to 35.0, -80.0 to 25.0, -90.0 to 30.0, -97.0 to 22.0, -105.0 to 20.0, -117.0 to 32.0, -125.0 to 48.0, -140.0 to 58.0, -165.0 to 65.0),
    listOf(-75.0 to 10.0, -60.0 to 5.0, -35.0 to -5.0, -40.0 to -22.0, -55.0 to -35.0, -65.0 to -55.0, -75.0 to -50.0, -72.0 to -30.0, -80.0 to -5.0, -75.0 to 10.0),
    listOf(-10.0 to 36.0, 0.0 to 43.0, -5.0 to 48.0, 2.0 to 51.0, 5.0 to 58.0, 15.0 to 55.0, 25.0 to 70.0, 32.0 to 70.0, 30.0 to 60.0, 25.0 to 40.0, 15.0 to 38.0, -5.0 to 36.0, -10.0 to 36.0),
    listOf(-17.0 to 15.0, -17.0 to 30.0, 10.0 to 37.0, 32.0 to 32.0, 42.0 to 15.0, 51.0 to 10.0, 40.0 to -10.0, 32.0 to -30.0, 20.0 to -34.0, 12.0 to -18.0, 9.0 to 4.0, -17.0 to 15.0),
    listOf(35.0 to 35.0, 40.0 to 45.0, 60.0 to 60.0, 80.0 to 75.0, 130.0 to 72.0, 170.0 to 65.0, 140.0 to 40.0, 120.0 to 30.0, 105.0 to 20.0, 100.0 to 5.0, 80.0 to 10.0, 70.0 to 25.0, 50.0 to 25.0, 35.0 to 35.0),
    listOf(115.0 to -22.0, 130.0 to -12.0, 142.0 to -11.0, 153.0 to -28.0, 150.0 to -38.0, 138.0 to -35.0, 115.0 to -34.0, 115.0 to -22.0)
)

private val MapRoadDay = Color(0xFFFFFFFF)

private fun lngToWorldX(lng: Double, worldPixels: Double): Double {
    return ((lng + 180.0) / 360.0) * worldPixels
}

private fun latToWorldY(lat: Double, worldPixels: Double): Double {
    val clamped = lat.coerceIn(-85.051128, 85.051128)
    val rad = Math.toRadians(clamped)
    val mercN = ln(tan(PI / 4.0 + rad / 2.0))
    return (0.5 - mercN / (2.0 * PI)) * worldPixels
}

private fun tileUrlForLayer(layer: MapLayerType, z: Int, x: Int, y: Int): String {
    return when (layer) {
        MapLayerType.SATELLITE -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
        MapLayerType.STANDARD -> "https://a.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png"
        MapLayerType.TERRAIN -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/$z/$y/$x"
        MapLayerType.NIGHT -> "https://a.basemaps.cartocdn.com/dark_all/$z/$x/$y.png"
    }
}

@Composable
fun TvMapCanvas(
    latitude: Double,
    longitude: Double,
    zoom: Float,
    layer: MapLayerType,
    overlays: Set<MapOverlay>,
    locations: List<LocationPoint>,
    selectedLocation: LocationPoint?,
    activeRoute: NavigationRoute?,
    onPan: (Float, Float) -> Unit,
    onSelectLocation: (LocationPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAnim by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseRadius"
    )
    val dashPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 40f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dashPhase"
    )

    val textMeasurer = rememberTextMeasurer()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("tv_map_canvas")
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val center = Offset(width / 2f, height / 2f)
            val worldPixels = 256.0 * 2.0.pow(zoom.toDouble())
            val centerWorldX = lngToWorldX(longitude, worldPixels)
            val centerWorldY = latToWorldY(latitude, worldPixels)

            val oceanColor = when (layer) {
                MapLayerType.STANDARD -> MapOceanDay
                MapLayerType.SATELLITE -> MapOceanSatellite
                MapLayerType.TERRAIN -> MapOceanTerrain
                MapLayerType.NIGHT -> MapOceanNight
            }
            drawRect(color = oceanColor)

            val landColor = when (layer) {
                MapLayerType.STANDARD -> MapLandDay
                MapLayerType.SATELLITE -> MapLandSatellite
                MapLayerType.TERRAIN -> MapLandTerrain
                MapLayerType.NIGHT -> MapLandNight
            }

            continentalOutlines.forEach { continent ->
                val path = Path()
                var first = true
                continent.forEach { (cLng, cLat) ->
                    val screenX = center.x + (lngToWorldX(cLng, worldPixels) - centerWorldX).toFloat()
                    val screenY = center.y + (latToWorldY(cLat, worldPixels) - centerWorldY).toFloat()
                    if (first) {
                        path.moveTo(screenX, screenY)
                        first = false
                    } else {
                        path.lineTo(screenX, screenY)
                    }
                }
                path.close()
                drawPath(path = path, color = landColor)
                drawPath(
                    path = path,
                    color = when (layer) {
                        MapLayerType.NIGHT -> GoogleBlue.copy(alpha = 0.45f)
                        MapLayerType.TERRAIN -> MapContourTerrain
                        MapLayerType.SATELLITE -> Color(0xFF22C55E).copy(alpha = 0.35f)
                        else -> landColor.copy(alpha = 0.8f)
                    },
                    style = Stroke(width = 1.5f)
                )
            }

            if (zoom >= 8f) {
                drawLocalGrid(center = center, width = width, height = height, zoom = zoom, layer = layer)
            }
        }

        MapTileGridOverlay(
            latitude = latitude,
            longitude = longitude,
            zoom = zoom,
            layer = layer,
            widthPx = widthPx,
            heightPx = heightPx
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onPan(-dragAmount.x / 400f, -dragAmount.y / 400f)
                    }
                }
        ) {
            val width = size.width
            val height = size.height
            val center = Offset(width / 2f, height / 2f)
            val worldPixels = 256.0 * 2.0.pow(zoom.toDouble())
            val centerWorldX = lngToWorldX(longitude, worldPixels)
            val centerWorldY = latToWorldY(latitude, worldPixels)

            if (layer == MapLayerType.SATELLITE || layer == MapLayerType.NIGHT) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.32f)),
                        center = center,
                        radius = width * 0.78f
                    )
                )
            }

            if (overlays.contains(MapOverlay.GRID)) {
                drawGraticule(
                    center = center,
                    width = width,
                    height = height,
                    worldPixels = worldPixels,
                    centerWorldX = centerWorldX,
                    centerWorldY = centerWorldY,
                    layer = layer,
                    textMeasurer = textMeasurer
                )
            }

            if (overlays.contains(MapOverlay.TRAFFIC) && zoom >= 7f) {
                drawTrafficLines(center = center)
            }

            if (overlays.contains(MapOverlay.TRANSIT) && zoom >= 7f) {
                drawTransitLines(center = center)
            }

            if (activeRoute != null) {
                drawNavigationRoute(
                    route = activeRoute,
                    center = center,
                    worldPixels = worldPixels,
                    centerWorldX = centerWorldX,
                    centerWorldY = centerWorldY,
                    dashPhase = dashPhase,
                    textMeasurer = textMeasurer
                )
            }

            if (overlays.contains(MapOverlay.LANDMARKS)) {
                locations.forEach { loc ->
                    val screenX = center.x + (lngToWorldX(loc.longitude, worldPixels) - centerWorldX).toFloat()
                    val screenY = center.y + (latToWorldY(loc.latitude, worldPixels) - centerWorldY).toFloat()

                    if (screenX in -60f..(width + 60f) && screenY in -60f..(height + 60f)) {
                        val isSelected = selectedLocation?.id == loc.id
                        drawLandmarkMarker(
                            loc = loc,
                            x = screenX,
                            y = screenY,
                            isSelected = isSelected,
                            pulseAnim = pulseAnim,
                            textMeasurer = textMeasurer,
                            zoom = zoom
                        )
                    }
                }
            }

            drawCenterReticle(center = center, layer = layer)
            drawCompass(width = width, textMeasurer = textMeasurer)
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TvSurface.copy(alpha = 0.92f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Text(
                text = "${layer.label}  |  ${String.format(Locale.US, "%.4f", latitude)}°N, ${String.format(Locale.US, "%.4f", longitude)}°E  |  ${String.format(Locale.US, "%.1f", zoom)}x",
                color = TvTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun MapTileGridOverlay(
    latitude: Double,
    longitude: Double,
    zoom: Float,
    layer: MapLayerType,
    widthPx: Float,
    heightPx: Float
) {
    if (widthPx <= 0f || heightPx <= 0f) return
    val context = LocalContext.current
    val density = LocalDensity.current

    val tileZoom = floor(zoom.toDouble()).toInt().coerceIn(2, 18)
    val n = 1 shl tileZoom
    val scale = 2.0.pow((zoom - tileZoom).toDouble())
    val tileSizePx = (256.0 * scale).toFloat()
    val tileSizeDp = with(density) { tileSizePx.toDp() }

    val centerTileXFloat = ((longitude + 180.0) / 360.0) * n
    val clampedLat = latitude.coerceIn(-85.051128, 85.051128)
    val latRad = Math.toRadians(clampedLat)
    val centerTileYFloat = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n

    val centerTileX = floor(centerTileXFloat).toInt()
    val centerTileY = floor(centerTileYFloat).toInt()

    val offsetInCenterX = (centerTileXFloat - centerTileX) * tileSizePx
    val offsetInCenterY = (centerTileYFloat - centerTileY) * tileSizePx

    val colsRadius = ((widthPx / 2f) / tileSizePx).toInt() + 1
    val rowsRadius = ((heightPx / 2f) / tileSizePx).toInt() + 1

    Box(modifier = Modifier.fillMaxSize()) {
        for (dy in -rowsRadius..rowsRadius) {
            val ty = centerTileY + dy
            if (ty !in 0 until n) continue
            for (dx in -colsRadius..colsRadius) {
                val rawTx = centerTileX + dx
                val wrappedTx = ((rawTx % n) + n) % n
                val screenX = (widthPx / 2f) - offsetInCenterX.toFloat() + (dx * tileSizePx)
                val screenY = (heightPx / 2f) - offsetInCenterY.toFloat() + (dy * tileSizePx)

                val url = remember(layer, tileZoom, wrappedTx, ty) {
                    tileUrlForLayer(layer, tileZoom, wrappedTx, ty)
                }
                val request = remember(url) {
                    ImageRequest.Builder(context)
                        .data(url)
                        .addHeader("User-Agent", "TVGoogleMapAndroidTV/1.0")
                        .crossfade(120)
                        .build()
                }

                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .offset { IntOffset(screenX.roundToInt(), screenY.roundToInt()) }
                        .size(tileSizeDp + 1.dp)
                )
            }
        }
    }
}

private fun DrawScope.drawLocalGrid(
    center: Offset,
    width: Float,
    height: Float,
    zoom: Float,
    layer: MapLayerType
) {
    val roadColor = if (layer == MapLayerType.NIGHT) MapRoadNight else MapRoadDay
    val spacing = (30f + (zoom - 8f) * 15f).coerceIn(20f, 120f)

    var x = center.x % spacing
    while (x < width) {
        drawLine(
            color = roadColor.copy(alpha = 0.28f),
            start = Offset(x, 0f),
            end = Offset(x, height),
            strokeWidth = 1.5f
        )
        x += spacing
    }

    var y = center.y % spacing
    while (y < height) {
        drawLine(
            color = roadColor.copy(alpha = 0.28f),
            start = Offset(0f, y),
            end = Offset(width, y),
            strokeWidth = 1.5f
        )
        y += spacing
    }

    val avenueColor = if (layer == MapLayerType.NIGHT) GoogleBlue.copy(alpha = 0.45f) else GoogleYellow.copy(alpha = 0.5f)
    drawLine(
        color = avenueColor,
        start = Offset(center.x - 200f, center.y - 150f),
        end = Offset(center.x + 300f, center.y + 250f),
        strokeWidth = 4f
    )
    drawLine(
        color = avenueColor,
        start = Offset(center.x - 300f, center.y + 100f),
        end = Offset(center.x + 250f, center.y - 200f),
        strokeWidth = 3.5f
    )
}

private fun DrawScope.drawGraticule(
    center: Offset,
    width: Float,
    height: Float,
    worldPixels: Double,
    centerWorldX: Double,
    centerWorldY: Double,
    layer: MapLayerType,
    textMeasurer: TextMeasurer
) {
    val gridColor = when (layer) {
        MapLayerType.NIGHT -> GoogleBlue.copy(alpha = 0.28f)
        MapLayerType.SATELLITE -> Color.White.copy(alpha = 0.26f)
        else -> Color.Gray.copy(alpha = 0.35f)
    }

    for (latDeg in -75..75 step 15) {
        val y = center.y + (latToWorldY(latDeg.toDouble(), worldPixels) - centerWorldY).toFloat()
        if (y in 0f..height) {
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = if (latDeg == 0) 2f else 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            )
            val label = if (latDeg == 0) "Equator 0°" else "${Math.abs(latDeg)}°${if (latDeg > 0) "N" else "S"}"
            drawText(
                textMeasurer = textMeasurer,
                text = label,
                style = TextStyle(color = gridColor, fontSize = 10.sp),
                topLeft = Offset(12f, y - 16f)
            )
        }
    }

    for (lngDeg in -180..180 step 15) {
        val x = center.x + (lngToWorldX(lngDeg.toDouble(), worldPixels) - centerWorldX).toFloat()
        if (x in 0f..width) {
            drawLine(
                color = gridColor,
                start = Offset(x, 0f),
                end = Offset(x, height),
                strokeWidth = if (lngDeg == 0) 2f else 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            )
            val label = if (lngDeg == 0) "Prime Meridian 0°" else "${Math.abs(lngDeg)}°${if (lngDeg > 0) "E" else "W"}"
            drawText(
                textMeasurer = textMeasurer,
                text = label,
                style = TextStyle(color = gridColor, fontSize = 10.sp),
                topLeft = Offset(x + 4f, 8f)
            )
        }
    }
}

private fun DrawScope.drawTrafficLines(center: Offset) {
    val trafficGreen = Color(0xFF00E676)
    val trafficOrange = Color(0xFFFF9100)
    val trafficRed = Color(0xFFFF1744)

    drawLine(color = trafficGreen, start = Offset(center.x - 300f, center.y + 40f), end = Offset(center.x - 50f, center.y + 40f), strokeWidth = 5f)
    drawLine(color = trafficOrange, start = Offset(center.x - 50f, center.y + 40f), end = Offset(center.x + 80f, center.y + 40f), strokeWidth = 5f)
    drawLine(color = trafficRed, start = Offset(center.x + 80f, center.y + 40f), end = Offset(center.x + 220f, center.y + 40f), strokeWidth = 6f)
}

private fun DrawScope.drawTransitLines(center: Offset) {
    val metroCyan = Color(0xFF38BDF8)
    val railPurple = Color(0xFFA855F7)

    drawLine(
        color = metroCyan.copy(alpha = 0.85f),
        start = Offset(center.x - 260f, center.y - 120f),
        end = Offset(center.x + 260f, center.y + 90f),
        strokeWidth = 4.5f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 8f), 0f)
    )
    drawLine(
        color = railPurple.copy(alpha = 0.85f),
        start = Offset(center.x - 90f, center.y + 220f),
        end = Offset(center.x + 140f, center.y - 220f),
        strokeWidth = 4.5f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
    )
}

private fun DrawScope.drawNavigationRoute(
    route: NavigationRoute,
    center: Offset,
    worldPixels: Double,
    centerWorldX: Double,
    centerWorldY: Double,
    dashPhase: Float,
    textMeasurer: TextMeasurer
) {
    val startX = center.x + (lngToWorldX(route.origin.longitude, worldPixels) - centerWorldX).toFloat()
    val startY = center.y + (latToWorldY(route.origin.latitude, worldPixels) - centerWorldY).toFloat()
    val endX = center.x + (lngToWorldX(route.destination.longitude, worldPixels) - centerWorldX).toFloat()
    val endY = center.y + (latToWorldY(route.destination.latitude, worldPixels) - centerWorldY).toFloat()

    val routePath = Path()
    routePath.moveTo(startX, startY)
    val midX = (startX + endX) / 2f
    val midY = (startY + endY) / 2f - 60f
    routePath.quadraticTo(midX, midY, endX, endY)

    drawPath(path = routePath, color = GoogleBlue.copy(alpha = 0.4f), style = Stroke(width = 12f))
    drawPath(
        path = routePath,
        color = GoogleYellow,
        style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 10f), dashPhase))
    )

    val routeText = "${route.title}: ${String.format(Locale.US, "%.0f", route.distanceKm)} km (${String.format(Locale.US, "%.1f", route.flightHours)}h flight)"
    drawText(
        textMeasurer = textMeasurer,
        text = routeText,
        style = TextStyle(
            color = Color.White,
            background = TvSurface.copy(alpha = 0.92f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        ),
        topLeft = Offset(midX - 100f, midY - 24f)
    )
}

private fun DrawScope.drawLandmarkMarker(
    loc: LocationPoint,
    x: Float,
    y: Float,
    isSelected: Boolean,
    pulseAnim: Float,
    textMeasurer: TextMeasurer,
    zoom: Float
) {
    val isCurrentLocation = loc.id == "my_current_location" || loc.id == "tv_detected_live_location"

    val pinColor = when {
        isCurrentLocation -> GoogleBlue
        loc.isRemoteSearchResult -> Color(0xFFEC4899)
        loc.category == LocationCategory.RESTAURANTS -> GoogleRed
        loc.category == LocationCategory.COFFEE -> GoogleYellow
        loc.category == LocationCategory.SHOPS -> GoogleGreen
        loc.category == LocationCategory.SUPERMARKETS -> GoogleBlue
        loc.category == LocationCategory.SHOWROOMS -> TvAccentFocus
        loc.category == LocationCategory.WONDERS -> GoogleRed
        loc.category == LocationCategory.CITIES -> GoogleBlue
        loc.category == LocationCategory.NATURE -> GoogleGreen
        else -> GoogleBlue
    }

    if (isCurrentLocation) {
        drawCircle(color = GoogleBlue.copy(alpha = 0.25f), radius = 36f * pulseAnim, center = Offset(x, y))
        drawCircle(color = Color.White, radius = 14f, center = Offset(x, y))
        drawCircle(color = GoogleBlue, radius = 10f, center = Offset(x, y))
        drawText(
            textMeasurer = textMeasurer,
            text = "YOU ARE HERE (${loc.city})",
            style = TextStyle(color = Color.White, background = GoogleBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold),
            topLeft = Offset(x - 30f, y + 16f)
        )
        return
    }

    if (isSelected) {
        drawCircle(color = pinColor.copy(alpha = 0.35f), radius = 28f * pulseAnim, center = Offset(x, y))
        drawCircle(color = pinColor, radius = 8f, center = Offset(x, y))
    }

    drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = 11f, center = Offset(x + 2f, y + 2f))
    drawCircle(color = pinColor, radius = 10f, center = Offset(x, y))
    drawCircle(color = Color.White, radius = 4f, center = Offset(x, y))

    if (zoom >= 5f || isSelected) {
        drawText(
            textMeasurer = textMeasurer,
            text = loc.name,
            style = TextStyle(
                color = Color.White,
                background = Color.Black.copy(alpha = 0.78f),
                fontSize = if (isSelected) 12.sp else 10.sp,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
            ),
            topLeft = Offset(x - 20f, y + 14f)
        )
    }
}

private fun DrawScope.drawCenterReticle(center: Offset, layer: MapLayerType) {
    val reticleColor = if (layer == MapLayerType.NIGHT || layer == MapLayerType.SATELLITE) GoogleYellow else GoogleRed

    drawLine(color = reticleColor, start = Offset(center.x - 16f, center.y), end = Offset(center.x - 4f, center.y), strokeWidth = 2.5f)
    drawLine(color = reticleColor, start = Offset(center.x + 4f, center.y), end = Offset(center.x + 16f, center.y), strokeWidth = 2.5f)
    drawLine(color = reticleColor, start = Offset(center.x, center.y - 16f), end = Offset(center.x, center.y - 4f), strokeWidth = 2.5f)
    drawLine(color = reticleColor, start = Offset(center.x, center.y + 4f), end = Offset(center.x, center.y + 16f), strokeWidth = 2.5f)
    drawCircle(color = reticleColor.copy(alpha = 0.65f), radius = 18f, center = center, style = Stroke(width = 1.5f))
}

private fun DrawScope.drawCompass(width: Float, textMeasurer: TextMeasurer) {
    val compassX = width - 40f
    val compassY = 40f

    val northPath = Path().apply {
        moveTo(compassX, compassY - 18f)
        lineTo(compassX - 6f, compassY + 4f)
        lineTo(compassX, compassY)
        close()
    }
    drawPath(path = northPath, color = GoogleRed)

    val southPath = Path().apply {
        moveTo(compassX, compassY + 18f)
        lineTo(compassX + 6f, compassY - 4f)
        lineTo(compassX, compassY)
        close()
    }
    drawPath(path = southPath, color = Color.White.copy(alpha = 0.85f))

    drawText(
        textMeasurer = textMeasurer,
        text = "N",
        style = TextStyle(color = GoogleRed, fontSize = 10.sp, fontWeight = FontWeight.Bold),
        topLeft = Offset(compassX - 4f, compassY - 32f)
    )
}
