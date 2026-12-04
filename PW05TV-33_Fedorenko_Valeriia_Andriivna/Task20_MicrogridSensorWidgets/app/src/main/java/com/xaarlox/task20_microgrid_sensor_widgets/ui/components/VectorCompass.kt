package com.xaarlox.task20_microgrid_sensor_widgets.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.xaarlox.task20_microgrid_sensor_widgets.domain.MotionSensor
import com.xaarlox.task20_microgrid_sensor_widgets.domain.Orientation
import com.xaarlox.task20_microgrid_sensor_widgets.domain.Vec3
import com.xaarlox.task20_microgrid_sensor_widgets.domain.WidgetSettings
import com.xaarlox.task20_microgrid_sensor_widgets.domain.WidgetStyle
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private const val GRAVITY = 9.80665f

/** Angular speed (rad/s) that corresponds to the full radius at scale 1 */
private const val GYRO_FULL_SCALE = 3f

/**
 * Custom component "vector compass" — shows three sensors at once on one dial:
 *  - accelerometer: arrow of the tilt direction ("downhill"), length ∝ tilt (full radius ≈ 90°);
 *  - gyroscope: arrow of the angular speed around X/Y + an arc on the rim for the rotation around Z;
 *  - magnetometer (+ accelerometer): the dial turns so that "Пн" points to the magnetic north.
 *
 * All values are animated by springs, so the arrows move smoothly even with noisy sensors.
 * The look is set by [settings]: colors, scale (sensitivity), size, line width, style, grid
 */
@Composable
fun VectorCompass(
    accel: Vec3?,
    gyro: Vec3?,
    azimuthDeg: Float?,
    settings: WidgetSettings,
    modifier: Modifier = Modifier
) {
    val accelColor = Color(settings.accelColor)
    val gyroColor = Color(settings.gyroColor)
    val compassColor = Color(settings.compassColor)
    val ringColor = MaterialTheme.colorScheme.outline
    val fillColor = MaterialTheme.colorScheme.surfaceVariant
    val textColor = MaterialTheme.colorScheme.onSurface
    val textMeasurer = rememberTextMeasurer()
    val labelStyle =
        MaterialTheme.typography.labelMedium.copy(color = textColor, fontWeight = FontWeight.Bold)

    val showAccel = MotionSensor.ACCELEROMETER in settings.visibleSensors && accel != null
    val showGyro = MotionSensor.GYROSCOPE in settings.visibleSensors && gyro != null
    val showCompass = MotionSensor.MAGNETOMETER in settings.visibleSensors && azimuthDeg != null

    // Springs smooth the movement of the arrows
    val motion = spring<Float>(stiffness = Spring.StiffnessMediumLow)
    val ax by animateFloatAsState(accel?.x ?: 0f, motion, label = "ax")
    val ay by animateFloatAsState(accel?.y ?: 0f, motion, label = "ay")
    val gx by animateFloatAsState(gyro?.x ?: 0f, motion, label = "gx")
    val gy by animateFloatAsState(gyro?.y ?: 0f, motion, label = "gy")
    val gz by animateFloatAsState(gyro?.z ?: 0f, motion, label = "gz")

    // The dial turns along the shortest path (359° → 1° is +2°, not −358°)
    val dialRotation = remember { Animatable(0f) }
    LaunchedEffect(azimuthDeg) {
        if (azimuthDeg != null) {
            val target = -azimuthDeg
            dialRotation.animateTo(
                dialRotation.value + Orientation.shortestDelta(dialRotation.value, target),
                spring(stiffness = Spring.StiffnessLow)
            )
        }
    }

    Canvas(modifier.size(settings.sizeDp.dp)) {
        val radius = size.minDimension / 2f * 0.86f
        val stroke = settings.strokeWidthDp.dp.toPx()

        // 1) Dial background in the chosen style
        when (settings.style) {
            WidgetStyle.FILLED -> {
                drawCircle(fillColor, radius)
                drawCircle(ringColor, radius, style = Stroke(stroke))
            }

            WidgetStyle.OUTLINE -> drawCircle(ringColor, radius, style = Stroke(stroke))
            WidgetStyle.MINIMAL -> drawCircle(
                ringColor.copy(alpha = 0.4f),
                radius,
                style = Stroke(1.dp.toPx())
            )
        }
        if (settings.showGrid) {
            val grid = ringColor.copy(alpha = 0.25f)
            drawCircle(grid, radius / 3f, style = Stroke(1.dp.toPx()))
            drawCircle(grid, radius * 2f / 3f, style = Stroke(1.dp.toPx()))
            drawLine(grid, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y))
            drawLine(grid, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius))
        }

        // 2) Compass scale, turned by the azimuth
        if (showCompass) {
            rotate(dialRotation.value, pivot = center) {
                for (deg in 0 until 360 step 10) {
                    val long = deg % 30 == 0
                    val inner = radius - (if (long) 12.dp else 6.dp).toPx()
                    val a = Math.toRadians(deg.toDouble() - 90).toFloat()
                    drawLine(
                        color = if (deg == 0) compassColor else ringColor,
                        start = center + polar(inner, a),
                        end = center + polar(radius, a),
                        strokeWidth = if (long) 2.dp.toPx() else 1.dp.toPx()
                    )
                }
                listOf(0 to "Пн", 90 to "Сх", 180 to "Пд", 270 to "Зх").forEach { (deg, text) ->
                    val layout = textMeasurer.measure(
                        text,
                        labelStyle.copy(color = if (deg == 0) compassColor else textColor)
                    )
                    val p = center + polar(
                        radius - 26.dp.toPx(),
                        Math.toRadians(deg.toDouble() - 90).toFloat()
                    )
                    drawText(
                        layout,
                        topLeft = Offset(
                            p.x - layout.size.width / 2f,
                            p.y - layout.size.height / 2f
                        )
                    )
                }
                // North marker — triangle outside the ring
                val tip = center + Offset(0f, -radius - 2.dp.toPx())
                val north = Path().apply {
                    moveTo(tip.x, tip.y - 12.dp.toPx())
                    lineTo(tip.x - 8.dp.toPx(), tip.y + 2.dp.toPx())
                    lineTo(tip.x + 8.dp.toPx(), tip.y + 2.dp.toPx())
                    close()
                }
                drawPath(north, compassColor)
            }
        }

        // 3) Gyroscope Z: arc on the rim, positive rotation (counterclockwise) — to the left from the top
        if (showGyro) {
            val sweep = (-gz / GYRO_FULL_SCALE * 180f * settings.scale).coerceIn(-180f, 180f)
            val arcRadius = radius + stroke + 4.dp.toPx()
            drawArc(
                color = gyroColor.copy(alpha = 0.8f),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = Size(arcRadius * 2, arcRadius * 2),
                style = Stroke(stroke * 1.5f, cap = StrokeCap.Round)
            )
        }

        // 4) Accelerometer: "downhill" direction. Screen Y goes down, the device Y goes up — hence the signs
        if (showAccel) {
            val k = radius / GRAVITY * settings.scale
            drawArrow(accelColor, Offset(-ax * k, ay * k), radius, stroke, settings.style)
        }

        // 5) Gyroscope X/Y: angular speed vector
        if (showGyro) {
            val k = radius / GYRO_FULL_SCALE * settings.scale
            drawArrow(gyroColor, Offset(gy * k, gx * k), radius, stroke, settings.style)
        }

        drawCircle(textColor, radius = stroke * 1.2f, center = center)
    }
}

private fun polar(r: Float, angleRad: Float) = Offset(r * cos(angleRad), r * sin(angleRad))

/** Arrow from the center; the length is limited by the dial radius */
private fun DrawScope.drawArrow(
    color: Color,
    vector: Offset,
    maxLength: Float,
    stroke: Float,
    style: WidgetStyle
) {
    val length = hypot(vector.x, vector.y)
    if (length < 1f) return
    val clamped = if (length > maxLength) vector * (maxLength / length) else vector
    val end = center + clamped
    drawLine(color, center, end, strokeWidth = stroke, cap = StrokeCap.Round)

    val angle = atan2(clamped.y, clamped.x)
    val head = min(14.dp.toPx() + stroke * 2, hypot(clamped.x, clamped.y) * 0.6f)
    val left = end - polar(head, angle - 0.45f)
    val right = end - polar(head, angle + 0.45f)
    val path = Path().apply {
        moveTo(end.x, end.y)
        lineTo(left.x, left.y)
        lineTo(right.x, right.y)
        close()
    }
    if (style == WidgetStyle.OUTLINE) drawPath(path, color, style = Stroke(stroke)) else drawPath(
        path,
        color
    )
}