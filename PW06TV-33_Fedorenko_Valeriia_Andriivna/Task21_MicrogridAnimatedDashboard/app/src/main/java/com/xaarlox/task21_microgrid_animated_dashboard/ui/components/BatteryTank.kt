package com.xaarlox.task21_microgrid_animated_dashboard.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task21_microgrid_animated_dashboard.domain.EnergyFlows
import com.xaarlox.task21_microgrid_animated_dashboard.domain.MicrogridConfig
import com.xaarlox.task21_microgrid_animated_dashboard.ui.fmt
import com.xaarlox.task21_microgrid_animated_dashboard.ui.kw
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.AlarmRed
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.AlarmRedDark
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.GoldenYellow
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.GoldenYellowDark
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.StatusOk
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.StatusOkDark
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * BESS "liquid" tank: the level follows SoC (spring), the surface waves continuously
 * (infinite transition) and the waves move faster while the battery is charging or discharging.
 * The direction arrow rotates (0° — charging, 180° — discharging) and hides when the battery is idle
 */
@Composable
fun BatteryTank(
    flows: EnergyFlows,
    modifier: Modifier = Modifier,
    config: MicrogridConfig = MicrogridConfig()
) {
    val dark = isSystemInDarkTheme()
    val level by animateFloatAsState(
        targetValue = (flows.socPercent / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "socLevel"
    )
    val liquid by animateColorAsState(
        targetValue = scaleColor(
            (flows.socPercent / 100.0).toFloat(),
            if (dark) AlarmRedDark else AlarmRed,
            if (dark) GoldenYellowDark else GoldenYellow,
            if (dark) StatusOkDark else StatusOk
        ),
        animationSpec = tween(800),
        label = "socColor"
    )
    val active = abs(flows.batteryKw) > 0.1
    val charging = flows.batteryKw > 0
    val waves = rememberInfiniteTransition(label = "waves")
    val wavePhase by waves.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(if (active) 1200 else 3500, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val arrowAngle by animateFloatAsState(
        if (charging) 0f else 180f,
        spring(),
        label = "arrowAngle"
    )
    val outline = MaterialTheme.colorScheme.onSurface

    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 90.dp, height = 140.dp)) {
            val stroke = 4.dp.toPx()
            val capH = 10.dp.toPx()
            val body = Size(size.width - stroke, size.height - capH - stroke)
            val top = capH + stroke / 2
            // Battery terminal
            drawRoundRect(
                outline,
                Offset(size.width * 0.32f, 0f),
                Size(size.width * 0.36f, capH),
                CornerRadius(4f)
            )
            val shape = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        stroke / 2,
                        top,
                        stroke / 2 + body.width,
                        top + body.height,
                        CornerRadius(18f)
                    )
                )
            }
            clipPath(shape) {
                val surface = top + body.height * (1f - level)
                val amplitude = if (active) 6f else 2.5f
                val wave = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(0f, surface)
                    var x = 0f
                    while (x <= size.width) {
                        lineTo(
                            x,
                            surface + amplitude * sin(wavePhase + x / size.width * 2f * PI.toFloat())
                        )
                        x += 4f
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(wave, liquid.copy(alpha = 0.85f))
            }
            drawPath(shape, outline, style = Stroke(stroke))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Накопичувач (BESS)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "${fmt(flows.socPercent)} %",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = liquid
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(
                    visible = active,
                    enter = scaleIn() + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    Icon(
                        Icons.Filled.ArrowUpward,
                        contentDescription = if (charging) "Заряд" else "Розряд",
                        modifier = Modifier.rotate(arrowAngle),
                        tint = liquid
                    )
                }
                Text(
                    when {
                        !active -> "Очікування"
                        charging -> "Заряд ${kw(flows.batteryKw)}"
                        else -> "Розряд ${kw(-flows.batteryKw)}"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                remainingTime(flows, config),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}

/** Estimated time to full / to the minimum SoC at the current power */
private fun remainingTime(flows: EnergyFlows, config: MicrogridConfig): String {
    val p = flows.batteryKw
    if (abs(p) < 0.1) return "Ємність ${fmt(config.batteryCapacityKwh, 0)} кВт·год"
    val energy =
        if (p > 0) (config.socMaxPercent - flows.socPercent) else (flows.socPercent - config.socMinPercent)
    val hours = (energy.coerceAtLeast(0.0) / 100.0 * config.batteryCapacityKwh) / abs(p)
    val label = if (p > 0) "До повного" else "До мінімуму"
    return "$label: ${fmt(hours)} год (модельного часу)"
}