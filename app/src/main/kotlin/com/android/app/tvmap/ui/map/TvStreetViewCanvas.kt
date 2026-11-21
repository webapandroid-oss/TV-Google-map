package com.android.app.tvmap.ui.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.app.tvmap.model.LocationPoint
import com.android.app.tvmap.model.StreetViewState
import com.android.app.tvmap.model.StreetViewTimeOfDay
import com.android.app.tvmap.ui.components.TvFocusButton
import com.android.app.tvmap.ui.theme.GoogleBlue
import com.android.app.tvmap.ui.theme.GoogleGreen
import com.android.app.tvmap.ui.theme.GoogleRed
import com.android.app.tvmap.ui.theme.GoogleYellow
import com.android.app.tvmap.ui.theme.TvBackground
import com.android.app.tvmap.ui.theme.TvSurface
import com.android.app.tvmap.ui.theme.TvSurfaceElevated
import com.android.app.tvmap.ui.theme.TvSurfaceVariant
import com.android.app.tvmap.ui.theme.TvTextPrimary
import com.android.app.tvmap.ui.theme.TvTextSecondary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

private const val BLOCK_STRIDE = 80f
private const val ROAD_HALF_WIDTH = 7f
private const val SIDEWALK_WIDTH = 3.2f

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class StreetBuilding(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val height: Float,
    val wallColor: Color,
    val sideColor: Color,
    val awningColor: Color?,
    val label: String?,
    val distSq: Float
)

private data class StreetProp(
    val x: Float,
    val z: Float,
    val isTree: Boolean,
    val distSq: Float
)

@Composable
fun TvStreetViewOverlay(
    streetView: StreetViewState,
    nearbyLocations: List<LocationPoint>,
    isForwardActive: Boolean,
    isBackwardActive: Boolean,
    isLeftActive: Boolean,
    isRightActive: Boolean,
    onStepFrame: (Float) -> Unit,
    onHoldForward: (Boolean) -> Unit,
    onHoldBackward: (Boolean) -> Unit,
    onHoldTurnLeft: (Boolean) -> Unit,
    onHoldTurnRight: (Boolean) -> Unit,
    onTogglePause: () -> Unit,
    onCycleTimeOfDay: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(streetView.isActive, streetView.isPaused) {
        if (!streetView.isActive) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = (frameNanos - lastNanos) / 1_000_000_000f
                    onStepFrame(dt)
                }
                lastNanos = frameNanos
            }
        }
    }

    val textMeasurer = rememberTextMeasurer()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("tv_street_view_overlay")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("tv_street_view_canvas")
        ) {
            drawStreetViewScene(
                sv = streetView,
                nearbyLocations = nearbyLocations,
                textMeasurer = textMeasurer
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                    )
                )
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TvSurface.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, GoogleBlue.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(GoogleGreen)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "STREET VIEW • ${streetView.streetName}",
                            color = TvTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${streetView.areaLabel}  |  ${String.format(Locale.US, "%.5f°N, %.5f°E", streetView.currentLatitude, streetView.currentLongitude)}",
                        color = TvTextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            StreetCompassRibbon(yawDegrees = streetView.yawDegrees)

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                StreetMiniMapRadar(
                    worldX = streetView.worldX,
                    worldZ = streetView.worldZ,
                    yawDegrees = streetView.yawDegrees
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    TvFocusButton(
                        text = "Exit Street View",
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = onExit,
                        accentColor = GoogleRed,
                        isSelected = true,
                        testTag = "exit_street_view_btn"
                    )
                    TvFocusButton(
                        text = streetView.timeOfDay.label,
                        icon = Icons.Default.WbSunny,
                        onClick = onCycleTimeOfDay,
                        accentColor = GoogleYellow,
                        testTag = "street_time_btn"
                    )
                }
            }
        }

        StreetViewHoldDpad(
            isForwardActive = isForwardActive || streetView.strideSpeedMps > 0.25f,
            isBackwardActive = isBackwardActive || streetView.strideSpeedMps < -0.25f,
            isLeftActive = isLeftActive || streetView.turnSpeedDegPerSec < -5f,
            isRightActive = isRightActive || streetView.turnSpeedDegPerSec > 5f,
            isPaused = streetView.isPaused,
            onHoldForward = onHoldForward,
            onHoldBackward = onHoldBackward,
            onHoldTurnLeft = onHoldTurnLeft,
            onHoldTurnRight = onHoldTurnRight,
            onTogglePause = onTogglePause,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 24.dp, bottom = 20.dp)
        )

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = TvSurface.copy(alpha = 0.92f),
            border = BorderStroke(
                width = 1.5.dp,
                color = when {
                    streetView.strideSpeedMps > 0.1f -> GoogleGreen
                    streetView.strideSpeedMps < -0.1f -> GoogleYellow
                    abs(streetView.turnSpeedDegPerSec) > 3f -> GoogleBlue
                    else -> TvSurfaceVariant
                }
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
                .testTag("street_view_status_bar")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Explore,
                    contentDescription = null,
                    tint = GoogleBlue,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = streetView.activeInputLabel,
                    color = TvTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .background(TvSurfaceElevated, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Walked: ${String.format(Locale.US, "%.0f", streetView.totalDistanceWalkedMeters)} m",
                        color = GoogleYellow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "BACK: Exit",
                    color = TvTextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun StreetCompassRibbon(yawDegrees: Float) {
    val normalized = ((yawDegrees % 360f) + 360f) % 360f
    val cardinal = when {
        normalized < 22.5f || normalized >= 337.5f -> "N"
        normalized < 67.5f -> "NE"
        normalized < 112.5f -> "E"
        normalized < 157.5f -> "SE"
        normalized < 202.5f -> "S"
        normalized < 247.5f -> "SW"
        normalized < 292.5f -> "W"
        else -> "NW"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TvSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, TvSurfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = cardinal,
                color = GoogleRed,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "${normalized.toInt()}°",
                color = TvTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun StreetMiniMapRadar(
    worldX: Float,
    worldZ: Float,
    yawDegrees: Float
) {
    Surface(
        shape = CircleShape,
        color = TvBackground.copy(alpha = 0.90f),
        border = BorderStroke(2.dp, GoogleBlue),
        modifier = Modifier.size(92.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val scale = 0.65f

            val offsetX = (worldX % BLOCK_STRIDE) * scale
            val offsetZ = (worldZ % BLOCK_STRIDE) * scale
            for (i in -2..2) {
                val gx = c.x - offsetX + i * BLOCK_STRIDE * scale
                drawLine(
                    color = TvSurfaceElevated,
                    start = Offset(gx, 0f),
                    end = Offset(gx, size.height),
                    strokeWidth = 5f
                )
                val gz = c.y + offsetZ + i * BLOCK_STRIDE * scale
                drawLine(
                    color = TvSurfaceElevated,
                    start = Offset(0f, gz),
                    end = Offset(size.width, gz),
                    strokeWidth = 5f
                )
            }

            rotate(degrees = yawDegrees, pivot = c) {
                val cone = Path().apply {
                    moveTo(c.x, c.y)
                    lineTo(c.x - 18f, c.y - 34f)
                    lineTo(c.x + 18f, c.y - 34f)
                    close()
                }
                drawPath(path = cone, color = GoogleBlue.copy(alpha = 0.35f))
                drawLine(
                    color = GoogleYellow,
                    start = c,
                    end = Offset(c.x, c.y - 26f),
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round
                )
            }

            drawCircle(color = Color.White, radius = 6f, center = c)
            drawCircle(color = GoogleBlue, radius = 4f, center = c)
        }
    }
}

@Composable
private fun StreetViewHoldDpad(
    isForwardActive: Boolean,
    isBackwardActive: Boolean,
    isLeftActive: Boolean,
    isRightActive: Boolean,
    isPaused: Boolean,
    onHoldForward: (Boolean) -> Unit,
    onHoldBackward: (Boolean) -> Unit,
    onHoldTurnLeft: (Boolean) -> Unit,
    onHoldTurnRight: (Boolean) -> Unit,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = TvSurface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, TvSurfaceVariant),
        modifier = modifier.testTag("street_view_hold_dpad")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(10.dp)
        ) {
            HoldablePadButton(
                active = isForwardActive,
                activeColor = GoogleGreen,
                onHoldChange = onHoldForward,
                testTag = "street_up_hold_btn"
            ) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Walk Forward", tint = Color.White)
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HoldablePadButton(
                    active = isLeftActive,
                    activeColor = GoogleBlue,
                    onHoldChange = onHoldTurnLeft,
                    testTag = "street_left_hold_btn"
                ) {
                    Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Turn Left", tint = Color.White)
                }

                Surface(
                    onClick = onTogglePause,
                    shape = CircleShape,
                    color = if (isPaused) GoogleYellow else GoogleBlue,
                    modifier = Modifier.size(40.dp).testTag("street_pause_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (isPaused) "Resume" else "Pause",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HoldablePadButton(
                    active = isRightActive,
                    activeColor = GoogleBlue,
                    onHoldChange = onHoldTurnRight,
                    testTag = "street_right_hold_btn"
                ) {
                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Turn Right", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            HoldablePadButton(
                active = isBackwardActive,
                activeColor = GoogleYellow,
                onHoldChange = onHoldBackward,
                testTag = "street_down_hold_btn"
            ) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Walk Backward", tint = Color.White)
            }
        }
    }
}

@Composable
private fun HoldablePadButton(
    active: Boolean,
    activeColor: Color,
    onHoldChange: (Boolean) -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val highlighted = active || pressed

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) activeColor else TvSurfaceElevated,
        border = BorderStroke(1.5.dp, if (highlighted) Color.White else TvSurfaceVariant),
        modifier = Modifier
            .size(44.dp)
            .testTag(testTag)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onHoldChange(true)
                        try {
                            tryAwaitRelease()
                        } finally {
                            pressed = false
                            onHoldChange(false)
                        }
                    }
                )
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

private fun DrawScope.drawStreetViewScene(
    sv: StreetViewState,
    nearbyLocations: List<LocationPoint>,
    textMeasurer: TextMeasurer
) {
    val width = size.width
    val height = size.height
    val centerX = width / 2f

    val speedRatio = (abs(sv.strideSpeedMps) / 1.85f).coerceIn(0f, 1f)
    val headBobY = sin(sv.walkPhase) * 0.055f * speedRatio
    val headSwayX = cos(sv.walkPhase * 0.5f) * 0.025f * speedRatio
    val horizonY = height * 0.48f - headBobY * 140f
    val focal = height * 0.88f

    val yawRad = Math.toRadians(sv.yawDegrees.toDouble()).toFloat()
    val cosYaw = cos(yawRad)
    val sinYaw = sin(yawRad)

    val camX = sv.worldX + cosYaw * headSwayX
    val camZ = sv.worldZ - sinYaw * headSwayX
    val camY = 1.72f + headBobY

    fun project(wx: Float, wy: Float, wz: Float): Offset? {
        val dx = wx - camX
        val dz = wz - camZ
        val rx = dx * cosYaw - dz * sinYaw
        val rz = dx * sinYaw + dz * cosYaw
        if (rz <= 0.35f) return null
        val ry = wy - camY
        val sx = centerX + (rx / rz) * focal
        val sy = horizonY - (ry / rz) * focal
        return Offset(sx, sy)
    }

    val skyColors = when (sv.timeOfDay) {
        StreetViewTimeOfDay.DAYLIGHT -> listOf(Color(0xFF1D4ED8), Color(0xFF60A5FA), Color(0xFFBAE6FD))
        StreetViewTimeOfDay.GOLDEN_HOUR -> listOf(Color(0xFF311042), Color(0xFFBE185D), Color(0xFFF59E0B))
        StreetViewTimeOfDay.NIGHT_CITY -> listOf(Color(0xFF020617), Color(0xFF0F172A), Color(0xFF1E293B))
    }
    drawRect(
        brush = Brush.verticalGradient(colors = skyColors, startY = 0f, endY = horizonY),
        topLeft = Offset.Zero,
        size = Size(width, horizonY + 4f)
    )

    if (sv.timeOfDay == StreetViewTimeOfDay.NIGHT_CITY) {
        for (i in 0..38) {
            val starAngle = (i * 47) % 360
            val relAngle = ((starAngle - sv.yawDegrees + 540f) % 360f) - 180f
            if (abs(relAngle) < 60f) {
                val sx = centerX + (relAngle / 55f) * (width * 0.5f)
                val sy = ((i * 29) % 100) / 100f * (horizonY * 0.72f)
                drawCircle(color = Color.White.copy(alpha = 0.75f), radius = if (i % 4 == 0) 2.2f else 1.3f, center = Offset(sx, sy))
            }
        }
    }

    val celestialRel = ((35f - sv.yawDegrees + 540f) % 360f) - 180f
    if (abs(celestialRel) < 65f) {
        val sunX = centerX + (celestialRel / 55f) * (width * 0.5f)
        val sunY = horizonY * if (sv.timeOfDay == StreetViewTimeOfDay.GOLDEN_HOUR) 0.78f else 0.35f
        val sunColor = when (sv.timeOfDay) {
            StreetViewTimeOfDay.DAYLIGHT -> Color(0xFFFEF08A)
            StreetViewTimeOfDay.GOLDEN_HOUR -> Color(0xFFFDE047)
            StreetViewTimeOfDay.NIGHT_CITY -> Color(0xFFE2E8F0)
        }
        drawCircle(color = sunColor.copy(alpha = 0.25f), radius = 48f, center = Offset(sunX, sunY))
        drawCircle(color = sunColor, radius = 22f, center = Offset(sunX, sunY))
    }

    val groundColor = when (sv.timeOfDay) {
        StreetViewTimeOfDay.DAYLIGHT -> Color(0xFF475569)
        StreetViewTimeOfDay.GOLDEN_HOUR -> Color(0xFF3F3649)
        StreetViewTimeOfDay.NIGHT_CITY -> Color(0xFF0F172A)
    }
    drawRect(
        color = groundColor,
        topLeft = Offset(0f, horizonY),
        size = Size(width, height - horizonY)
    )

    drawHorizonSkyline(sv = sv, horizonY = horizonY, width = width)

    val centerBlockX = floor(camX / BLOCK_STRIDE).toInt()
    val centerBlockZ = floor(camZ / BLOCK_STRIDE).toInt()
    val roadAsphalt = when (sv.timeOfDay) {
        StreetViewTimeOfDay.DAYLIGHT -> Color(0xFF272D38)
        StreetViewTimeOfDay.GOLDEN_HOUR -> Color(0xFF25212E)
        StreetViewTimeOfDay.NIGHT_CITY -> Color(0xFF141923)
    }
    val sidewalkColor = when (sv.timeOfDay) {
        StreetViewTimeOfDay.DAYLIGHT -> Color(0xFF94A3B8)
        StreetViewTimeOfDay.GOLDEN_HOUR -> Color(0xFF6B5B73)
        StreetViewTimeOfDay.NIGHT_CITY -> Color(0xFF334155)
    }

    fun drawQuad(p1: Vec3, p2: Vec3, p3: Vec3, p4: Vec3, color: Color, stroke: Color? = null) {
        val pts = listOf(p1, p2, p3, p4)
        val projected = mutableListOf<Offset>()
        var anyInFront = false
        for (pt in pts) {
            val dx = pt.x - camX
            val dz = pt.z - camZ
            val rx = dx * cosYaw - dz * sinYaw
            val rzRaw = dx * sinYaw + dz * cosYaw
            if (rzRaw > 0.35f) anyInFront = true
            val rz = rzRaw.coerceAtLeast(0.35f)
            val ry = pt.y - camY
            projected.add(Offset(centerX + (rx / rz) * focal, horizonY - (ry / rz) * focal))
        }
        if (!anyInFront) return

        val path = Path().apply {
            moveTo(projected[0].x, projected[0].y)
            lineTo(projected[1].x, projected[1].y)
            lineTo(projected[2].x, projected[2].y)
            lineTo(projected[3].x, projected[3].y)
            close()
        }
        drawPath(path = path, color = color)
        if (stroke != null) {
            drawPath(path = path, color = stroke, style = Stroke(width = 1.2f))
        }
    }

    for (bx in (centerBlockX - 2)..(centerBlockX + 2)) {
        val roadCenterX = bx * BLOCK_STRIDE
        for (seg in -20..20) {
            val z0 = centerBlockZ * BLOCK_STRIDE + seg * 10f
            val z1 = z0 + 10f
            drawQuad(
                Vec3(roadCenterX - ROAD_HALF_WIDTH - SIDEWALK_WIDTH, 0.02f, z0),
                Vec3(roadCenterX + ROAD_HALF_WIDTH + SIDEWALK_WIDTH, 0.02f, z0),
                Vec3(roadCenterX + ROAD_HALF_WIDTH + SIDEWALK_WIDTH, 0.02f, z1),
                Vec3(roadCenterX - ROAD_HALF_WIDTH - SIDEWALK_WIDTH, 0.02f, z1),
                sidewalkColor
            )
            drawQuad(
                Vec3(roadCenterX - ROAD_HALF_WIDTH, 0.05f, z0),
                Vec3(roadCenterX + ROAD_HALF_WIDTH, 0.05f, z0),
                Vec3(roadCenterX + ROAD_HALF_WIDTH, 0.05f, z1),
                Vec3(roadCenterX - ROAD_HALF_WIDTH, 0.05f, z1),
                roadAsphalt
            )
            if (seg % 2 == 0) {
                drawQuad(
                    Vec3(roadCenterX - 0.14f, 0.07f, z0 + 1.5f),
                    Vec3(roadCenterX + 0.14f, 0.07f, z0 + 1.5f),
                    Vec3(roadCenterX + 0.14f, 0.07f, z0 + 6.5f),
                    Vec3(roadCenterX - 0.14f, 0.07f, z0 + 6.5f),
                    GoogleYellow.copy(alpha = 0.85f)
                )
            }
        }
    }

    for (bz in (centerBlockZ - 2)..(centerBlockZ + 2)) {
        val roadCenterZ = bz * BLOCK_STRIDE
        for (seg in -20..20) {
            val x0 = centerBlockX * BLOCK_STRIDE + seg * 10f
            val x1 = x0 + 10f
            drawQuad(
                Vec3(x0, 0.03f, roadCenterZ - ROAD_HALF_WIDTH - SIDEWALK_WIDTH),
                Vec3(x1, 0.03f, roadCenterZ - ROAD_HALF_WIDTH - SIDEWALK_WIDTH),
                Vec3(x1, 0.03f, roadCenterZ + ROAD_HALF_WIDTH + SIDEWALK_WIDTH),
                Vec3(x0, 0.03f, roadCenterZ + ROAD_HALF_WIDTH + SIDEWALK_WIDTH),
                sidewalkColor
            )
            drawQuad(
                Vec3(x0, 0.055f, roadCenterZ - ROAD_HALF_WIDTH),
                Vec3(x1, 0.055f, roadCenterZ - ROAD_HALF_WIDTH),
                Vec3(x1, 0.055f, roadCenterZ + ROAD_HALF_WIDTH),
                Vec3(x0, 0.055f, roadCenterZ + ROAD_HALF_WIDTH),
                roadAsphalt
            )
            if (seg % 2 == 0) {
                drawQuad(
                    Vec3(x0 + 1.5f, 0.07f, roadCenterZ - 0.14f),
                    Vec3(x0 + 6.5f, 0.07f, roadCenterZ - 0.14f),
                    Vec3(x0 + 6.5f, 0.07f, roadCenterZ + 0.14f),
                    Vec3(x0 + 1.5f, 0.07f, roadCenterZ + 0.14f),
                    GoogleYellow.copy(alpha = 0.85f)
                )
            }
        }
    }

    for (bx in (centerBlockX - 1)..(centerBlockX + 1)) {
        for (bz in (centerBlockZ - 1)..(centerBlockZ + 1)) {
            val ix = bx * BLOCK_STRIDE
            val iz = bz * BLOCK_STRIDE
            for (stripe in -4..4 step 2) {
                val sx = ix + stripe * 1.2f
                drawQuad(
                    Vec3(sx - 0.4f, 0.08f, iz + ROAD_HALF_WIDTH + 0.4f),
                    Vec3(sx + 0.4f, 0.08f, iz + ROAD_HALF_WIDTH + 0.4f),
                    Vec3(sx + 0.4f, 0.08f, iz + ROAD_HALF_WIDTH + 3.0f),
                    Vec3(sx - 0.4f, 0.08f, iz + ROAD_HALF_WIDTH + 3.0f),
                    Color.White.copy(alpha = 0.8f)
                )
            }
        }
    }

    val buildings = mutableListOf<StreetBuilding>()
    val props = mutableListOf<StreetProp>()

    val palette = listOf(
        Color(0xFF3B4D6B) to Color(0xFF28354B),
        Color(0xFF5C4D42) to Color(0xFF42362E),
        Color(0xFF334155) to Color(0xFF1E293B),
        Color(0xFF4B5563) to Color(0xFF374151),
        Color(0xFF3F4E4F) to Color(0xFF2C3639)
    )
    val awnings = listOf(GoogleRed, GoogleBlue, GoogleGreen, GoogleYellow, null)
    val shopNames = listOf("CAFE", "BISTRO", "MARKET", "HOTEL", "GALLERY", null)

    for (bx in (centerBlockX - 2)..(centerBlockX + 1)) {
        for (bz in (centerBlockZ - 2)..(centerBlockZ + 1)) {
            val blockMinX = bx * BLOCK_STRIDE + ROAD_HALF_WIDTH + SIDEWALK_WIDTH + 1.5f
            val blockMaxX = (bx + 1) * BLOCK_STRIDE - ROAD_HALF_WIDTH - SIDEWALK_WIDTH - 1.5f
            val blockMinZ = bz * BLOCK_STRIDE + ROAD_HALF_WIDTH + SIDEWALK_WIDTH + 1.5f
            val blockMaxZ = (bz + 1) * BLOCK_STRIDE - ROAD_HALF_WIDTH - SIDEWALK_WIDTH - 1.5f

            val midX = (blockMinX + blockMaxX) / 2f
            val midZ = (blockMinZ + blockMaxZ) / 2f

            val quadrants = listOf(
                listOf(blockMinX, midX - 2f, blockMinZ, midZ - 2f),
                listOf(midX + 2f, blockMaxX, blockMinZ, midZ - 2f),
                listOf(blockMinX, midX - 2f, midZ + 2f, blockMaxZ),
                listOf(midX + 2f, blockMaxX, midZ + 2f, blockMaxZ)
            )
            quadrants.forEachIndexed { qIdx, bounds ->
                val seed = abs((bx * 73856093) xor (bz * 19349663) xor (qIdx * 83492791))
                val (frontCol, sideCol) = palette[seed % palette.size]
                val bHeight = 11f + (seed % 5) * 5.5f
                val bcx = (bounds[0] + bounds[1]) / 2f
                val bcz = (bounds[2] + bounds[3]) / 2f
                val dSq = (bcx - camX) * (bcx - camX) + (bcz - camZ) * (bcz - camZ)
                if (dSq < 190f * 190f) {
                    buildings.add(
                        StreetBuilding(
                            minX = bounds[0],
                            maxX = bounds[1],
                            minZ = bounds[2],
                            maxZ = bounds[3],
                            height = bHeight,
                            wallColor = frontCol,
                            sideColor = sideCol,
                            awningColor = awnings[seed % awnings.size],
                            label = shopNames[seed % shopNames.size],
                            distSq = dSq
                        )
                    )
                }
            }

            val curbOffset = ROAD_HALF_WIDTH + 1.2f
            val sx1 = bx * BLOCK_STRIDE + curbOffset
            val sx2 = (bx + 1) * BLOCK_STRIDE - curbOffset
            for (step in 1..3) {
                val sz = bz * BLOCK_STRIDE + step * 20f
                props.add(StreetProp(sx1, sz, isTree = step % 2 == 0, distSq = (sx1 - camX) * (sx1 - camX) + (sz - camZ) * (sz - camZ)))
                props.add(StreetProp(sx2, sz, isTree = step % 2 == 1, distSq = (sx2 - camX) * (sx2 - camX) + (sz - camZ) * (sz - camZ)))
            }
        }
    }

    buildings.sortedByDescending { it.distSq }.forEach { b ->
        val corners = listOf(
            Vec3(b.minX, 0f, b.minZ) to Vec3(b.maxX, 0f, b.minZ),
            Vec3(b.maxX, 0f, b.minZ) to Vec3(b.maxX, 0f, b.maxZ),
            Vec3(b.maxX, 0f, b.maxZ) to Vec3(b.minX, 0f, b.maxZ),
            Vec3(b.minX, 0f, b.maxZ) to Vec3(b.minX, 0f, b.minZ)
        )
        corners.forEachIndexed { idx, (cA, cB) ->
            val midWallX = (cA.x + cB.x) / 2f
            val midWallZ = (cA.z + cB.z) / 2f
            val toCamX = camX - midWallX
            val toCamZ = camZ - midWallZ
            val nx = when (idx) {
                0 -> 0f; 1 -> 1f; 2 -> 0f; else -> -1f
            }
            val nz = when (idx) {
                0 -> -1f; 1 -> 0f; 2 -> 1f; else -> 0f
            }
            if (nx * toCamX + nz * toCamZ > 0f) {
                val faceColor = if (idx % 2 == 0) b.wallColor else b.sideColor
                drawQuad(
                    cA,
                    cB,
                    Vec3(cB.x, b.height, cB.z),
                    Vec3(cA.x, b.height, cA.z),
                    faceColor,
                    stroke = Color.Black.copy(alpha = 0.25f)
                )

                val windowLit = if (sv.timeOfDay == StreetViewTimeOfDay.NIGHT_CITY) {
                    Color(0xFFFDE68A).copy(alpha = 0.72f)
                } else {
                    Color(0xFF93C5FD).copy(alpha = 0.35f)
                }
                val floors = (b.height / 4.2f).toInt().coerceIn(2, 6)
                for (fl in 1 until floors) {
                    val wy0 = fl * 3.8f
                    val wy1 = wy0 + 1.5f
                    drawQuad(
                        Vec3(cA.x + (cB.x - cA.x) * 0.14f, wy0, cA.z + (cB.z - cA.z) * 0.14f),
                        Vec3(cA.x + (cB.x - cA.x) * 0.86f, wy0, cA.z + (cB.z - cA.z) * 0.86f),
                        Vec3(cA.x + (cB.x - cA.x) * 0.86f, wy1, cA.z + (cB.z - cA.z) * 0.86f),
                        Vec3(cA.x + (cB.x - cA.x) * 0.14f, wy1, cA.z + (cB.z - cA.z) * 0.14f),
                        windowLit
                    )
                }

                if (b.awningColor != null && idx % 2 == 0) {
                    drawQuad(
                        Vec3(cA.x + (cB.x - cA.x) * 0.12f, 2.7f, cA.z + (cB.z - cA.z) * 0.12f),
                        Vec3(cA.x + (cB.x - cA.x) * 0.88f, 2.7f, cA.z + (cB.z - cA.z) * 0.88f),
                        Vec3(cA.x + (cB.x - cA.x) * 0.88f, 3.5f, cA.z + (cB.z - cA.z) * 0.88f),
                        Vec3(cA.x + (cB.x - cA.x) * 0.12f, 3.5f, cA.z + (cB.z - cA.z) * 0.12f),
                        b.awningColor.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }

    props.filter { it.distSq < 140f * 140f }.sortedByDescending { it.distSq }.forEach { prop ->
        val base = project(prop.x, 0f, prop.z) ?: return@forEach
        if (prop.isTree) {
            val top = project(prop.x, 4.6f, prop.z) ?: return@forEach
            val dist = sqrt(prop.distSq).coerceAtLeast(3f)
            val canopyR = (focal * 1.6f / dist).coerceIn(4f, 68f)
            drawLine(
                color = Color(0xFF5D4037),
                start = base,
                end = Offset(top.x, (base.y + top.y) * 0.55f),
                strokeWidth = (canopyR * 0.22f).coerceIn(2f, 12f),
                cap = StrokeCap.Round
            )
            val leafColor = when (sv.timeOfDay) {
                StreetViewTimeOfDay.DAYLIGHT -> Color(0xFF22C55E)
                StreetViewTimeOfDay.GOLDEN_HOUR -> Color(0xFF15803D)
                StreetViewTimeOfDay.NIGHT_CITY -> Color(0xFF14532D)
            }
            drawCircle(color = leafColor.copy(alpha = 0.92f), radius = canopyR, center = top)
        } else {
            val lampTop = project(prop.x, 5.4f, prop.z) ?: return@forEach
            val dist = sqrt(prop.distSq).coerceAtLeast(3f)
            val lampR = (focal * 0.35f / dist).coerceIn(2f, 18f)
            drawLine(
                color = Color(0xFF94A3B8),
                start = base,
                end = lampTop,
                strokeWidth = (lampR * 0.4f).coerceIn(1.5f, 5f)
            )
            if (sv.timeOfDay != StreetViewTimeOfDay.DAYLIGHT) {
                drawCircle(color = Color(0xFFFDE047).copy(alpha = 0.32f), radius = lampR * 3.5f, center = lampTop)
            }
            drawCircle(color = Color(0xFFFEF08A), radius = lampR, center = lampTop)
        }
    }

    val arrowBaseZ = 5.5f
    val arrowAlpha = if (sv.strideSpeedMps > 0.1f) 0.85f else 0.45f
    for (step in 0..2) {
        val az = arrowBaseZ + step * 3.2f
        val leftPt = project(camX - cosYaw * 0.9f + sinYaw * az, 0.1f, camZ + sinYaw * 0.9f + cosYaw * az)
        val tipPt = project(camX + sinYaw * (az + 1.1f), 0.1f, camZ + cosYaw * (az + 1.1f))
        val rightPt = project(camX + cosYaw * 0.9f + sinYaw * az, 0.1f, camZ - sinYaw * 0.9f + cosYaw * az)
        if (leftPt != null && tipPt != null && rightPt != null) {
            val arrowPath = Path().apply {
                moveTo(leftPt.x, leftPt.y)
                lineTo(tipPt.x, tipPt.y)
                lineTo(rightPt.x, rightPt.y)
            }
            val arrowColor = if (sv.strideSpeedMps < -0.1f) GoogleYellow else GoogleBlue
            drawPath(
                path = arrowPath,
                color = arrowColor.copy(alpha = arrowAlpha - step * 0.18f),
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
        }
    }

    nearbyLocations.take(4).forEachIndexed { index, loc ->
        val bearingDeg = (index * 72f + 15f) % 360f
        val relAngle = ((bearingDeg - sv.yawDegrees + 540f) % 360f) - 180f
        if (abs(relAngle) < 48f) {
            val screenX = centerX + (relAngle / 48f) * (width * 0.46f)
            val badgeY = horizonY - 46f
            drawCircle(color = GoogleRed, radius = 8f, center = Offset(screenX, badgeY))
            drawCircle(color = Color.White, radius = 3.5f, center = Offset(screenX, badgeY))
            drawText(
                textMeasurer = textMeasurer,
                text = loc.name,
                style = TextStyle(
                    color = Color.White,
                    background = TvSurface.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                topLeft = Offset(screenX - 40f, badgeY - 26f)
            )
        }
    }
}

private fun DrawScope.drawHorizonSkyline(
    sv: StreetViewState,
    horizonY: Float,
    width: Float
) {
    val silhouetteColor = when (sv.timeOfDay) {
        StreetViewTimeOfDay.DAYLIGHT -> Color(0xFF334155).copy(alpha = 0.55f)
        StreetViewTimeOfDay.GOLDEN_HOUR -> Color(0xFF2D1B3D).copy(alpha = 0.72f)
        StreetViewTimeOfDay.NIGHT_CITY -> Color(0xFF090E1A).copy(alpha = 0.90f)
    }

    val towerCount = 24
    val stepAngle = 360f / towerCount
    for (i in 0 until towerCount) {
        val worldAngle = i * stepAngle
        val rel = ((worldAngle - sv.yawDegrees + 540f) % 360f) - 180f
        if (abs(rel) < 62f) {
            val sx = width / 2f + (rel / 55f) * (width * 0.5f)
            val bWidth = 28f + ((i * 19) % 24)
            val bHeight = 26f + ((i * 37) % 62)
            drawRect(
                color = silhouetteColor,
                topLeft = Offset(sx - bWidth / 2f, horizonY - bHeight),
                size = Size(bWidth, bHeight + 2f)
            )
        }
    }

    val isTowerCity = sv.areaLabel.contains("Paris", ignoreCase = true) ||
            sv.areaLabel.contains("Dubai", ignoreCase = true) ||
            sv.areaLabel.contains("Tokyo", ignoreCase = true)
    if (isTowerCity) {
        val relSpire = ((0f - sv.yawDegrees + 540f) % 360f) - 180f
        if (abs(relSpire) < 55f) {
            val sx = width / 2f + (relSpire / 55f) * (width * 0.5f)
            val spirePath = Path().apply {
                moveTo(sx, horizonY - 140f)
                lineTo(sx - 24f, horizonY)
                lineTo(sx + 24f, horizonY)
                close()
            }
            drawPath(path = spirePath, color = silhouetteColor)
        }
    }
}
