package com.xaarlox.task19_microgrid_charts.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task19_microgrid_charts.domain.EnergySeries
import com.xaarlox.task19_microgrid_charts.domain.EnergyZone
import com.xaarlox.task19_microgrid_charts.domain.ZoneShare
import java.util.Locale

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
}

/** Card around a chart: title, zoom buttons and the chart itself */
@Composable
fun ChartCard(
    title: String,
    zoom: Float,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    chart: @Composable () -> Unit
) {
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionTitle(title)
                    Text(
                        "Масштаб ×${
                            String.format(
                                Locale.forLanguageTag("uk-UA"),
                                "%.1f",
                                zoom
                            )
                        } · щипок — масштаб, свайп — прокрутка, дотик — підказка",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onZoomOut) {
                    Icon(
                        Icons.Filled.ZoomOut,
                        contentDescription = "Зменшити"
                    )
                }
                IconButton(onClick = onZoomIn) {
                    Icon(
                        Icons.Filled.ZoomIn,
                        contentDescription = "Збільшити"
                    )
                }
                IconButton(onClick = onReset) {
                    Icon(
                        Icons.Filled.RestartAlt,
                        contentDescription = "Скинути масштаб"
                    )
                }
            }
            chart()
        }
    }
}

/** Additional indicators: total, average, peak, minimum, change, self-sufficiency */
@Composable
fun StatsCard(series: EnergySeries, modifier: Modifier = Modifier) {
    val stats = series.stats ?: return
    val peak = series.points[stats.peakIndex]
    val min = series.points[stats.minIndex]
    val bucket = when (series.interval.bucketHours) {
        1 -> "годину"
        24 -> "добу"
        else -> "${series.interval.bucketHours} год"
    }
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("${series.metric.title} · ${series.interval.title}")
            Row(Modifier.fillMaxWidth()) {
                StatTile("Сумарно за період", formatKwh(stats.total), Modifier.weight(1f))
                StatTile("Середнє за $bucket", formatKwh(stats.average), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth()) {
                StatTile(
                    "Пік",
                    formatKwh(peak.value),
                    Modifier.weight(1f),
                    hint = peak.longLabel,
                    accent = true
                )
                StatTile("Мінімум", formatKwh(min.value), Modifier.weight(1f), hint = min.longLabel)
            }
            Row(Modifier.fillMaxWidth()) {
                StatTile(
                    "Зміна до попереднього періоду",
                    stats.changePercent?.let { formatSignedPercent(it) } ?: "—",
                    Modifier.weight(1f)
                )
                StatTile(
                    "Самозабезпечення ВДЕ",
                    stats.selfSufficiencyPercent?.let { formatPercent(it) } ?: "—",
                    Modifier.weight(1f),
                    hint = "частка споживання, покрита СЕС + ВЕУ"
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    accent: Boolean = false
) {
    Column(modifier.padding(end = 8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (accent) peakColor() else MaterialTheme.colorScheme.onSurface
        )
        if (hint != null) {
            Text(
                hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Bar chart comparing consumption of the zones. A tap on a bar shows a tooltip with details;
 * the width of the bars is animated when the interval changes
 */
@Composable
fun ZoneComparisonCard(
    zones: List<ZoneShare>,
    selected: EnergyZone?,
    onSelect: (EnergyZone) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxKwh = zones.maxOfOrNull { it.kwh }?.takeIf { it > 0 } ?: 1.0
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Споживання за зонами")
            zones.forEach { share ->
                val fraction by animateFloatAsState(
                    (share.kwh / maxKwh).toFloat(),
                    label = "zoneBar"
                )
                val color = zoneColor(share.zone)
                val isSelected = share.zone == selected
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(share.zone) },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            share.zone.title,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            formatPercent(share.share * 100),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(7.dp)
                            )
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(fraction.coerceIn(0.01f, 1f))
                                .height(14.dp)
                                .background(
                                    if (selected == null || isSelected) color else color.copy(alpha = 0.35f),
                                    RoundedCornerShape(7.dp)
                                )
                        )
                    }
                    if (isSelected) {
                        // Tooltip with details of the selected zone
                        Text(
                            "${formatKwh(share.kwh)} за період · ${formatPercent(share.share * 100)} від загального споживання",
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.inverseSurface,
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.inverseOnSurface
                        )
                    }
                }
            }
        }
    }
}