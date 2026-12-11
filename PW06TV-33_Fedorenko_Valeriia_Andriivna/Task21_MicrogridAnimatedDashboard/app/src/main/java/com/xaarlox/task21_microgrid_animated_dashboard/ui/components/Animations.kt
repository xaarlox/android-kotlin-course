package com.xaarlox.task21_microgrid_animated_dashboard.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.delay

/** Direction of change of a value over the last few seconds */
enum class Trend { UP, DOWN, STEADY }

/**
 * Trend of a fast-changing value. Comparing every frame would make the arrow flicker,
 * so the value is sampled every [periodMs] and compared with the previous sample
 */
@Composable
fun rememberTrend(value: Double, threshold: Double, periodMs: Long = 1_500): Trend {
    val current by rememberUpdatedState(value)
    var trend by remember { mutableStateOf(Trend.STEADY) }
    LaunchedEffect(threshold, periodMs) {
        var previous = current
        while (true) {
            delay(periodMs)
            val diff = current - previous
            trend = when {
                diff > threshold -> Trend.UP
                diff < -threshold -> Trend.DOWN
                else -> Trend.STEADY
            }
            previous = current
        }
    }
    return trend
}

/** Three-stop color scale: [low] → [mid] → [high] for fraction 0..1 */
fun scaleColor(fraction: Float, low: Color, mid: Color, high: Color): Color {
    val f = fraction.coerceIn(0f, 1f)
    return if (f < 0.5f) lerp(low, mid, f * 2f) else lerp(mid, high, (f - 0.5f) * 2f)
}