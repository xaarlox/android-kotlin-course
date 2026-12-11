package com.xaarlox.task21_microgrid_animated_dashboard.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task21_microgrid_animated_dashboard.domain.DashboardSnapshot
import com.xaarlox.task21_microgrid_animated_dashboard.ui.fmt
import com.xaarlox.task21_microgrid_animated_dashboard.ui.kw
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.AlarmRed
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.AlarmRedDark
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.GoldenYellow
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.GoldenYellowDark
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.StatusOk
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.StatusOkDark

/**
 * Main card: current PV power and how well the "panel" (phone) is aimed at the sun.
 *
 * Animation APIs used:
 *  - animateFloatAsState with a spring — the number "rolls" to the new value instead of jumping;
 *  - animateColorAsState — the gauge color follows the alignment level;
 *  - AnimatedContent — the trend arrow slides in from the direction of the change
 */
@Composable
fun PvHeroCard(snapshot: DashboardSnapshot, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val pv by animateFloatAsState(
        targetValue = snapshot.pvKw.toFloat(),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "pvPower"
    )
    val trend = rememberTrend(snapshot.pvKw, threshold = 0.3)

    AppCard(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Віртуальна PV-панель",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        fmt(pv),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        " кВт",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    TrendIcon(trend)
                }
                Text(
                    "Ідеальний трекер: ${kw(snapshot.trackerKw)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Кут падіння: ${fmt(snapshot.irradiance.incidenceDeg, 0)}° · " +
                            "${fmt(snapshot.irradiance.totalWm2, 0)} Вт/м²",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.padding(top = 6.dp))
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            snapshot.panel.source.title,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
            AlignmentGauge(
                percent = snapshot.alignmentPercent.toFloat(),
                low = if (dark) AlarmRedDark else AlarmRed,
                mid = if (dark) GoldenYellowDark else GoldenYellow,
                high = if (dark) StatusOkDark else StatusOk
            )
        }
    }
}

@Composable
private fun TrendIcon(trend: Trend) {
    AnimatedContent(
        targetState = trend,
        transitionSpec = {
            // The new arrow comes from below when power grows and from above when it falls
            val fromBelow = targetState == Trend.UP
            (slideInVertically { h -> if (fromBelow) h else -h } + fadeIn()) togetherWith
                    (slideOutVertically { h -> if (fromBelow) -h else h } + fadeOut())
        },
        label = "trend"
    ) { t ->
        val (icon, text) = when (t) {
            Trend.UP -> Icons.AutoMirrored.Filled.TrendingUp to "Зростає"
            Trend.DOWN -> Icons.AutoMirrored.Filled.TrendingDown to "Спадає"
            Trend.STEADY -> Icons.AutoMirrored.Filled.TrendingFlat to "Стабільно"
        }
        Icon(icon, contentDescription = text, tint = MaterialTheme.colorScheme.secondary)
    }
}

/** 240° arc gauge: share of the ideal tracker power reached by the current orientation */
@Composable
fun AlignmentGauge(
    percent: Float,
    low: Color,
    mid: Color,
    high: Color,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = percent.coerceIn(0f, 100f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "alignment"
    )
    val color by animateColorAsState(
        targetValue = scaleColor(percent / 100f, low, mid, high),
        animationSpec = tween(durationMillis = 600),
        label = "alignmentColor"
    )
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    Box(modifier.size(120.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(120.dp)) {
            val stroke = 12.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2, stroke / 2)
            drawArc(
                track,
                150f,
                240f,
                false,
                topLeft,
                arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color, 150f, 240f * animated / 100f, false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "${fmt(animated, 0)}%",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text("на сонце", style = MaterialTheme.typography.labelSmall)
        }
    }
}