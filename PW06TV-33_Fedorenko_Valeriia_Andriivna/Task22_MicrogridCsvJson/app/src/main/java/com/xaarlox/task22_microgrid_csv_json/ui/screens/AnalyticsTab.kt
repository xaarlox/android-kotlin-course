package com.xaarlox.task22_microgrid_csv_json.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task22_microgrid_csv_json.domain.DateTimes
import com.xaarlox.task22_microgrid_csv_json.domain.RecordQuery
import com.xaarlox.task22_microgrid_csv_json.domain.RecordStatus
import com.xaarlox.task22_microgrid_csv_json.domain.SourceType
import com.xaarlox.task22_microgrid_csv_json.ui.LogView
import com.xaarlox.task22_microgrid_csv_json.ui.color
import com.xaarlox.task22_microgrid_csv_json.ui.components.AppCard
import com.xaarlox.task22_microgrid_csv_json.ui.components.CountBars
import com.xaarlox.task22_microgrid_csv_json.ui.components.DonutChart
import com.xaarlox.task22_microgrid_csv_json.ui.components.EnergyBarChart
import com.xaarlox.task22_microgrid_csv_json.ui.components.FilterActions
import com.xaarlox.task22_microgrid_csv_json.ui.components.FilterPanel
import com.xaarlox.task22_microgrid_csv_json.ui.fmt
import com.xaarlox.task22_microgrid_csv_json.ui.kwh

/**
 * Analytics of the records read from the file. It uses the same RecordQuery as the log,
 * so choosing a period here or there gives the same subset of data
 */
@Composable
fun AnalyticsTab(
    view: LogView,
    query: RecordQuery,
    dates: DateTimes,
    filterActions: FilterActions,
    contentPadding: PaddingValues
) {
    val s = view.summary
    val typeColors = SourceType.entries.associateWith { it.color() }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    FilterPanel(query, dates, filterActions, showSort = false, showDetails = false)
                }
            }
        }
        if (s.count == 0) {
            item {
                Text(
                    "Немає даних для обраного періоду",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            return@LazyColumn
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kpi("Генерація", kwh(s.generationKwh), Modifier.weight(1f))
                Kpi("Споживання", kwh(s.consumptionKwh), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kpi(
                    "Імпорт / експорт",
                    "${kwh(s.importKwh)} / ${kwh(s.exportKwh)}",
                    Modifier.weight(1f)
                )
                Kpi("Автономність", "${fmt(s.selfSufficiencyPercent, 0)} %", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kpi(
                    "Пікова генерація",
                    s.peakRecord?.let { "${fmt(it.powerKw)} кВт\n${dates.display(it.timestamp)}" }
                        ?: "—",
                    Modifier.weight(1f)
                )
                Kpi(
                    "BESS заряд / розряд",
                    "${kwh(s.chargeKwh)} / ${kwh(s.dischargeKwh)}",
                    Modifier.weight(1f)
                )
            }
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        if (s.hourlyBuckets) "Енергія по годинах" else "Енергія по днях",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    EnergyBarChart(
                        s.buckets,
                        s.hourlyBuckets,
                        dates,
                        typeColors,
                        Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Структура генерації",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    DonutChart(
                        slices = s.generationShare.map { it.type.shortTitle to it.energyKwh },
                        colors = s.generationShare.map { typeColors.getValue(it.type) },
                        centerLabel = kwh(s.generationKwh),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Записи за статусом",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    CountBars(
                        RecordStatus.entries.map {
                            Triple(
                                it.title,
                                s.statusCounts[it] ?: 0,
                                it.color()
                            )
                        },
                        Modifier.padding(top = 8.dp)
                    )
                    Text(
                        "Середня потужність ВДЕ: ${fmt(s.averagePowerKw)} кВт · записів: ${s.count}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Kpi(title: String, value: String, modifier: Modifier = Modifier) {
    AppCard(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}