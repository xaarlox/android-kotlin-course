package com.xaarlox.task21_microgrid_animated_dashboard.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.xaarlox.task21_microgrid_animated_dashboard.domain.PanelOrientation
import com.xaarlox.task21_microgrid_animated_dashboard.domain.SolarGeometry
import com.xaarlox.task21_microgrid_animated_dashboard.domain.SunPosition
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.GoldenYellow
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.SunOrange
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.SunOrangeDark
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Polar sky chart (view from above): the center is the zenith, the edge is the horizon, North is up.
 *  - dashed line — the sun path for the selected day;
 *  - pulsing disc — the sun (rememberInfiniteTransition);
 *  - square marker — where the panel normal points; it glides with animateOffsetAsState,
 *    animating the Cartesian position avoids the 359° → 1° wrap-around jump of an angle animation;
 *  - in manual mode the marker can be dragged or tapped to aim the panel.
 */
@Composable
fun SkyDome(
    sun: SunPosition,
    panel: PanelOrientation,
    latitudeDeg: Double,
    dayOfYear: Int,
    interactive: Boolean,
    onAim: (tiltDeg: Double, azimuthDeg: Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val measurer = rememberTextMeasurer()
    val onAimState by rememberUpdatedState(onAim)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val panelColor = MaterialTheme.colorScheme.tertiary
    val sunColor = if (dark) SunOrangeDark else SunOrange
    val skyTop = if (dark) Color(0xFF16263A) else Color(0xFFE3F2FD)
    val skyEdge = if (dark) Color(0xFF0D1520) else Color(0xFFBBDEFB)

    // The sun path changes only with the day, so it is computed once per day
    val sunPath = remember(dayOfYear, latitudeDeg) {
        (0..96).map { SolarGeometry.position(latitudeDeg, dayOfYear, it / 4.0) }
    }

    val pulse = rememberInfiniteTransition(label = "sunPulse")
    val glow by pulse.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "sunGlow"
    )

    // Normalized (-1..1) positions; the Canvas scales them to its size
    val panelTarget = polarToUnit(panel.tiltDeg, panel.azimuthDeg)
    val panelPos by animateOffsetAsState(
        targetValue = panelTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "panelMarker"
    )
    val sunPos by animateOffsetAsState(
        targetValue = polarToUnit(90.0 - sun.elevationDeg, sun.azimuthDeg),
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "sunMarker"
    )

    val gestures = if (interactive) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    aimAt(offset, size)?.let { (t, a) ->
                        onAimState(
                            t,
                            a
                        )
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    aimAt(change.position, size)?.let { (t, a) -> onAimState(t, a) }
                }
            }
    } else Modifier

    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .then(gestures)
    ) {
        val radius = min(size.width, size.height) / 2f * 0.86f
        val center = Offset(size.width / 2f, size.height / 2f)
        fun toPx(unit: Offset) = Offset(center.x + unit.x * radius, center.y + unit.y * radius)

        // Sky dome with elevation rings every 30°
        drawCircle(Brush.radialGradient(listOf(skyTop, skyEdge), center, radius), radius, center)
        listOf(1f / 3f, 2f / 3f, 1f).forEach {
            drawCircle(
                gridColor,
                radius * it,
                center,
                style = Stroke(1.5f)
            )
        }
        drawLine(
            gridColor,
            Offset(center.x, center.y - radius),
            Offset(center.x, center.y + radius)
        )
        drawLine(
            gridColor,
            Offset(center.x - radius, center.y),
            Offset(center.x + radius, center.y)
        )
        drawCompassLabels(measurer, center, radius, labelColor)

        // Sun path of the day (only the part above the horizon)
        val path = Path()
        var started = false
        sunPath.forEach { p ->
            if (p.isUp) {
                val point = toPx(polarToUnit(90.0 - p.elevationDeg, p.azimuthDeg))
                if (!started) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                started = true
            } else started = false
        }
        drawPath(
            path, GoldenYellow.copy(alpha = 0.8f),
            style = Stroke(3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
        )

        val sunPx = toPx(sunPos)
        val panelPx = toPx(panelPos)

        // Incidence "beam" between the panel normal and the sun
        if (sun.isUp) {
            drawLine(
                sunColor.copy(alpha = 0.5f), panelPx, sunPx, strokeWidth = 4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )
            drawCircle(sunColor.copy(alpha = 0.25f), 26f * glow, sunPx)
            drawCircle(sunColor, 16f, sunPx)
        } else {
            // Below the horizon: a dim sun on the edge shows where it will rise / has set
            drawCircle(labelColor.copy(alpha = 0.4f), 10f, sunPx)
        }

        // Panel normal marker
        val half = 14f
        drawRect(
            panelColor,
            Offset(panelPx.x - half, panelPx.y - half),
            androidx.compose.ui.geometry.Size(half * 2, half * 2)
        )
        drawRect(
            Color.White, Offset(panelPx.x - half, panelPx.y - half),
            androidx.compose.ui.geometry.Size(half * 2, half * 2), style = Stroke(3f)
        )
    }
}

/** Zenith angle + azimuth → unit-circle position (North up, East right) */
private fun polarToUnit(zenithDeg: Double, azimuthDeg: Double): Offset {
    val r = (zenithDeg / 90.0).coerceIn(0.0, 1.05)
    val a = Math.toRadians(azimuthDeg)
    return Offset((r * sin(a)).toFloat(), (-r * cos(a)).toFloat())
}

/** Touch point → (tilt, azimuth); null if the touch is far outside the dome */
private fun aimAt(position: Offset, size: IntSize): Pair<Double, Double>? {
    val radius = min(size.width, size.height) / 2f * 0.86f
    val dx = position.x - size.width / 2f
    val dy = position.y - size.height / 2f
    val distance = hypot(dx, dy)
    if (distance > radius * 1.2f) return null
    val tilt = (distance / radius * 90.0).coerceIn(0.0, 90.0)
    var azimuth = Math.toDegrees(atan2(dx.toDouble(), (-dy).toDouble()))
    if (azimuth < 0) azimuth += 360.0
    return tilt to azimuth
}

private fun DrawScope.drawCompassLabels(
    measurer: TextMeasurer,
    center: Offset,
    radius: Float,
    color: Color
) {
    val style = TextStyle(color = color, fontSize = 12.sp)
    listOf(
        "Пн" to Offset(0f, -1f),
        "Сх" to Offset(1f, 0f),
        "Пд" to Offset(0f, 1f),
        "Зх" to Offset(-1f, 0f)
    )
        .forEach { (text, dir) ->
            val layout = measurer.measure(text, style)
            val anchor =
                Offset(center.x + dir.x * (radius + 18f), center.y + dir.y * (radius + 18f))
            drawText(
                layout,
                topLeft = Offset(
                    anchor.x - layout.size.width / 2f,
                    anchor.y - layout.size.height / 2f
                )
            )
        }
}