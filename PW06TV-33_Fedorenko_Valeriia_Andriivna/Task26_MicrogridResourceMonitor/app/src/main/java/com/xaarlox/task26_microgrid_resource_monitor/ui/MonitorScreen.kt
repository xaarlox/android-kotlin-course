package com.xaarlox.task26_microgrid_resource_monitor.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xaarlox.task26_microgrid_resource_monitor.domain.ChargeStatus
import com.xaarlox.task26_microgrid_resource_monitor.domain.Level
import com.xaarlox.task26_microgrid_resource_monitor.domain.SamplingInterval
import com.xaarlox.task26_microgrid_resource_monitor.domain.ThemeMode
import com.xaarlox.task26_microgrid_resource_monitor.domain.Thresholds
import com.xaarlox.task26_microgrid_resource_monitor.domain.UiPreferences
import com.xaarlox.task26_microgrid_resource_monitor.domain.Units
import com.xaarlox.task26_microgrid_resource_monitor.ui.components.ArcGauge
import com.xaarlox.task26_microgrid_resource_monitor.ui.components.BatteryGlyph
import com.xaarlox.task26_microgrid_resource_monitor.ui.components.CoreBars
import com.xaarlox.task26_microgrid_resource_monitor.ui.components.InfoRow
import com.xaarlox.task26_microgrid_resource_monitor.ui.components.ResourceCard
import com.xaarlox.task26_microgrid_resource_monitor.ui.components.SegmentBar
import com.xaarlox.task26_microgrid_resource_monitor.ui.components.Sparkline
import com.xaarlox.task26_microgrid_resource_monitor.ui.components.animatedLevelColor
import com.xaarlox.task26_microgrid_resource_monitor.ui.components.color
import java.util.Locale

private fun f(v: Double?, d: Int = 1) =
    v?.let { String.format(Locale.forLanguageTag("uk-UA"), "%.${d}f", it) } ?: "—"

/**
 * Device resource monitor for the microgrid operator tablet.
 * LazyVerticalGrid with Adaptive(340.dp): one column on a phone, two or three on a tablet / landscape
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonitorScreen(viewModel: MonitorViewModel, background: Color) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val paused by viewModel.paused.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(setOf<String>()) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val animate = prefs.animations
    fun toggle(key: String) {
        expanded = if (key in expanded) expanded - key else expanded + key
    }

    val s = state.snapshot
    val h = state.histories

    Scaffold(containerColor = background) { inner ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(340.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                16.dp,
                inner.calculateTopPadding() + 16.dp,
                16.dp,
                inner.calculateBottomPadding() + 16.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Ресурси пристрою",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val overallColor = animatedLevelColor(state.overall, animate)
                        AnimatedContent(
                            targetState = state.overall,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "overall"
                        ) { level ->
                            Text(
                                when (level) {
                                    Level.OK -> "Усі показники в нормі"
                                    Level.WARNING -> "Є попередження"
                                    Level.CRITICAL -> "Критичний стан ресурсу"
                                    Level.UNKNOWN -> "Збір даних…"
                                } + if (paused) " · пауза" else " · оновлення ${prefs.interval.title}",
                                color = overallColor,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    FilledTonalIconButton(onClick = viewModel::togglePause) {
                        Icon(
                            if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            if (paused) "Продовжити" else "Пауза"
                        )
                    }
                    FilledTonalIconButton(onClick = {
                        showSettings = true
                    }) { Icon(Icons.Filled.Settings, "Налаштування") }
                }
            }

            // ---------------- CPU
            item {
                val level = Thresholds.cpu(s?.cpu?.appUsagePercent)
                val color = animatedLevelColor(level, animate)
                ResourceCard(
                    title = "Процесор",
                    icon = Icons.Filled.DeveloperBoard,
                    level = level,
                    headline = "${s?.cpu?.cores ?: "—"} ядер · потоків застосунку: ${s?.cpu?.threads ?: "—"}",
                    expanded = "cpu" in expanded,
                    onToggle = { toggle("cpu") },
                    animate = animate,
                    details = {
                        Text("Частоти ядер, МГц", style = MaterialTheme.typography.labelMedium)
                        val frequencies = s?.cpu?.coreFrequenciesMhz.orEmpty()
                        if (frequencies.any { it != null }) {
                            CoreBars(frequencies, s?.cpu?.maxFrequencyMhz, color, animate)
                            Text(
                                frequencies.joinToString(" · ") { it?.toString() ?: "—" },
                                style = MaterialTheme.typography.labelSmall
                            )
                        } else {
                            Text(
                                "Пристрій не надає частоти ядер (/sys недоступний)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        InfoRow(
                            "Тепловий стан",
                            s?.cpu?.thermalStatus?.title ?: "—",
                            Thresholds.thermal(
                                s?.cpu?.thermalStatus
                                    ?: com.xaarlox.task26_microgrid_resource_monitor.domain.ThermalStatus.UNKNOWN
                            ).color()
                        )
                        Text(
                            "З Android 8 застосунок не може читати загальне навантаження CPU (/proc/stat), тому показано частку процесорного часу самого застосунку від усіх ядер.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ArcGauge(s?.cpu?.appUsagePercent?.toFloat(), color, "застосунок", animate)
                        Spacer(Modifier.width(12.dp))
                        Sparkline(
                            h.cpu,
                            color,
                            Modifier.weight(1f),
                            maxValue = 100f,
                            animate = animate
                        )
                    }
                }
            }

            // ---------------- Memory
            item {
                val m = s?.memory
                val level = m?.let { Thresholds.memory(it) } ?: Level.UNKNOWN
                val color = animatedLevelColor(level, animate)
                ResourceCard(
                    title = "Оперативна пам'ять",
                    icon = Icons.Filled.Memory,
                    level = level,
                    headline = m?.let {
                        "${Units.bytes(it.usedBytes)} з ${Units.bytes(it.totalBytes)} (${
                            f(
                                it.usedPercent,
                                0
                            )
                        }%)"
                    } ?: "—",
                    expanded = "mem" in expanded,
                    onToggle = { toggle("mem") },
                    animate = animate,
                    details = {
                        InfoRow("Доступно", m?.let { Units.bytes(it.availableBytes) } ?: "—")
                        InfoRow(
                            "Поріг нестачі пам'яті",
                            m?.let { Units.bytes(it.thresholdBytes) } ?: "—")
                        InfoRow(
                            "Стан системи",
                            if (m?.lowMemory == true) "Нестача пам'яті!" else "Норма",
                            if (m?.lowMemory == true) Level.CRITICAL.color() else MaterialTheme.colorScheme.onSurface
                        )
                        InfoRow(
                            "Java heap застосунку",
                            m?.let { "${Units.bytes(it.appHeapUsedBytes)} / ${Units.bytes(it.appHeapMaxBytes)}" }
                                ?: "—")
                        InfoRow("Native heap", m?.let { Units.bytes(it.nativeHeapBytes) } ?: "—")
                        Text("Heap застосунку, %", style = MaterialTheme.typography.labelMedium)
                        Sparkline(
                            h.heap,
                            MaterialTheme.colorScheme.tertiary,
                            maxValue = 100f,
                            animate = animate
                        )
                    }
                ) {
                    SegmentBar(
                        listOf(
                            (m?.usedBytes ?: 0L).toFloat() to color,
                            (m?.availableBytes ?: 1L).toFloat() to color.copy(alpha = 0.25f)
                        ),
                        animate
                    )
                    Sparkline(
                        h.memory,
                        color,
                        Modifier.padding(top = 8.dp),
                        maxValue = 100f,
                        animate = animate
                    )
                }
            }

            // ---------------- Battery
            item {
                val b = s?.battery
                val level = b?.let { Thresholds.battery(it) } ?: Level.UNKNOWN
                val color = animatedLevelColor(level, animate)
                val charging = b?.status == ChargeStatus.CHARGING
                ResourceCard(
                    title = "Акумулятор",
                    icon = Icons.Filled.BatteryFull,
                    level = level,
                    headline = b?.let { "${it.levelPercent ?: "—"}% · ${it.status.title} · ${it.source.title}" }
                        ?: "—",
                    expanded = "bat" in expanded,
                    onToggle = { toggle("bat") },
                    animate = animate,
                    details = {
                        InfoRow("Напруга", b?.voltageMv?.let { "${f(it / 1000.0, 2)} В" } ?: "—")
                        InfoRow("Струм", b?.currentMa?.let { "$it мА" } ?: "не підтримується")
                        InfoRow("Залишок заряду", b?.chargeCounterMah?.let { "$it мА·год" } ?: "—")
                        InfoRow(
                            if (charging) "До повного" else "До розряду",
                            b?.minutesLeft()?.let { Units.duration(it) } ?: "—")
                        InfoRow("Стан", b?.health ?: "—")
                        InfoRow(
                            "Енергозбереження",
                            if (b?.powerSaveMode == true) "увімкнено" else "вимкнено"
                        )
                        Text("Температура, °C", style = MaterialTheme.typography.labelMedium)
                        Sparkline(h.temperature, color, animate = animate)
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BatteryGlyph(b?.levelPercent, charging, color, animate)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${b?.levelPercent ?: "—"}%",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = color
                            )
                            Text(
                                "Температура: ${f(b?.temperatureC)} °C",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Sparkline(h.battery, color, maxValue = 100f, animate = animate)
                        }
                    }
                }
            }

            // ---------------- Network
            item {
                val n = s?.network
                val level = n?.let { Thresholds.network(it) } ?: Level.UNKNOWN
                val color = animatedLevelColor(level, animate)
                ResourceCard(
                    title = "Мережа",
                    icon = Icons.Filled.NetworkCheck,
                    level = level,
                    headline = n?.let { it.transport.title + (if (it.validated) " · інтернет є" else " · без інтернету") + (if (it.metered) " · лімітована" else "") }
                        ?: "—",
                    expanded = "net" in expanded,
                    onToggle = { toggle("net") },
                    animate = animate,
                    details = {
                        InfoRow(
                            "Пропускна здатність ↓/↑",
                            n?.let { "${it.downstreamKbps?.let { k -> "${k / 1000} Мбіт/с" } ?: "—"} / ${it.upstreamKbps?.let { k -> "${k / 1000} Мбіт/с" } ?: "—"}" }
                                ?: "—")
                        InfoRow("Трафік застосунку ↓", Units.rate(n?.appRxBytesPerSec))
                        InfoRow("Трафік застосунку ↑", Units.rate(n?.appTxBytesPerSec))
                    }
                ) {
                    Row {
                        Text(
                            "↓ ${Units.rate(n?.rxBytesPerSec)}",
                            color = color,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "↑ ${Units.rate(n?.txBytesPerSec)}",
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Sparkline(h.rx, color, secondary = h.tx, animate = animate)
                }
            }

            // ---------------- Storage
            item {
                val st = s?.storage
                val level = st?.let { Thresholds.storage(it) } ?: Level.UNKNOWN
                val color = animatedLevelColor(level, animate)
                ResourceCard(
                    title = "Сховище",
                    icon = Icons.Filled.SdStorage,
                    level = level,
                    headline = st?.let {
                        "Вільно ${Units.bytes(it.availableBytes)} з ${
                            Units.bytes(
                                it.totalBytes
                            )
                        }"
                    } ?: "—",
                    expanded = "sto" in expanded,
                    onToggle = { toggle("sto") },
                    animate = animate,
                    details = {
                        InfoRow(
                            "Файли застосунку",
                            st?.appFilesBytes?.let { Units.bytes(it) } ?: "—")
                        InfoRow("Кеш застосунку", st?.appCacheBytes?.let { Units.bytes(it) } ?: "—")
                        Text(
                            "Розмір тек застосунку перераховується кожні 10 вимірів у фоновому потоці",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                ) {
                    val used = ((st?.totalBytes ?: 0) - (st?.availableBytes ?: 0)).toFloat()
                    SegmentBar(
                        listOf(
                            used to color,
                            (st?.availableBytes ?: 1L).toFloat() to color.copy(alpha = 0.25f)
                        ), animate
                    )
                    Text(
                        "Зайнято ${f(st?.usedPercent, 0)}%",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Вимірів: ${state.samples}. Натисніть на картку, щоб побачити деталі.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showSettings) {
        SettingsSheet(prefs, viewModel::updatePreferences, viewModel::clearHistory) {
            showSettings = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SettingsSheet(
    prefs: UiPreferences,
    onChange: ((UiPreferences) -> UiPreferences) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(
                "Налаштування",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Тема (зберігається між запусками)",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 12.dp)
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = prefs.theme == mode,
                        onClick = { onChange { it.copy(theme = mode) } },
                        label = { Text(mode.title) })
                }
            }
            val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Кольори з шпалер (Material You)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!dynamicSupported) Text(
                        "Потрібен Android 12+",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Switch(
                    checked = prefs.dynamicColor && dynamicSupported,
                    enabled = dynamicSupported,
                    onCheckedChange = { v -> onChange { it.copy(dynamicColor = v) } })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Анімації індикаторів",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = prefs.animations,
                    onCheckedChange = { v -> onChange { it.copy(animations = v) } })
            }
            Text(
                "Частота оновлення",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp)
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SamplingInterval.entries.forEach { interval ->
                    FilterChip(
                        selected = prefs.interval == interval,
                        onClick = { onChange { it.copy(interval = interval) } },
                        label = { Text(interval.title) })
                }
            }
            Text(
                "Рідше оновлення — менше навантаження на процесор і батарею",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(Modifier.padding(top = 8.dp, bottom = 24.dp)) {
                AssistChip(onClick = onClearHistory, label = { Text("Очистити історію графіків") })
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Готово") }
            }
        }
    }
}