package com.xaarlox.task21_microgrid_animated_dashboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task21_microgrid_animated_dashboard.domain.AxisPalette
import com.xaarlox.task21_microgrid_animated_dashboard.domain.DashboardSettings
import com.xaarlox.task21_microgrid_animated_dashboard.domain.ScaleMode
import com.xaarlox.task21_microgrid_animated_dashboard.ui.fmt

/** Display settings of the components: colors, scale, smoothing and visibility */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: DashboardSettings,
    onChange: ((DashboardSettings) -> DashboardSettings) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Налаштування компонентів",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text("Кольори осей X / Y / Z", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AxisPalette.entries.forEach { palette ->
                    FilterChip(
                        selected = settings.palette == palette,
                        onClick = { onChange { it.copy(palette = palette) } },
                        label = { Text(palette.title) },
                        leadingIcon = {
                            Row {
                                listOf(palette.x, palette.y, palette.z).forEach {
                                    Box(Modifier
                                        .size(10.dp)
                                        .background(Color(it), CircleShape))
                                }
                            }
                        }
                    )
                }
            }

            Text("Масштаб графіків", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScaleMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.scaleMode == mode,
                        onClick = { onChange { it.copy(scaleMode = mode) } },
                        label = { Text(mode.title) }
                    )
                }
            }
            val fixed = settings.scaleMode == ScaleMode.FIXED
            Text(
                "Акселерометр: ±${fmt(settings.accelScale)} м/с²",
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = settings.accelScale.toFloat(),
                onValueChange = { v -> onChange { it.copy(accelScale = v.toDouble()) } },
                valueRange = DashboardSettings.MIN_ACCEL_SCALE.toFloat()..DashboardSettings.MAX_ACCEL_SCALE.toFloat(),
                enabled = fixed
            )
            Text(
                "Гіроскоп: ±${fmt(settings.gyroScale)} рад/с",
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = settings.gyroScale.toFloat(),
                onValueChange = { v -> onChange { it.copy(gyroScale = v.toDouble()) } },
                valueRange = DashboardSettings.MIN_GYRO_SCALE.toFloat()..DashboardSettings.MAX_GYRO_SCALE.toFloat(),
                enabled = fixed
            )

            Text(
                "Згладжування сенсорів: ${fmt(settings.smoothing, 2)}",
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = settings.smoothing.toFloat(),
                onValueChange = { v -> onChange { it.copy(smoothing = v.toDouble()) } },
                valueRange = 0.05f..1f
            )

            SwitchRow("Графік акселерометра", settings.showAccel) { v ->
                onChange {
                    it.copy(
                        showAccel = v
                    )
                }
            }
            SwitchRow(
                "Графік гіроскопа",
                settings.showGyro
            ) { v -> onChange { it.copy(showGyro = v) } }
            SwitchRow("Анімація енергопотоків", settings.flowAnimation) { v ->
                onChange {
                    it.copy(
                        flowAnimation = v
                    )
                }
            }

            TextButton(onClick = onReset) { Text("Скинути налаштування") }
            Spacer(Modifier.padding(bottom = 16.dp))
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}