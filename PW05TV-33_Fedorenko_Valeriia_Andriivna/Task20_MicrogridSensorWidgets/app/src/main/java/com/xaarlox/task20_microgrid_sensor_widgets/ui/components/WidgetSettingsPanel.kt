package com.xaarlox.task20_microgrid_sensor_widgets.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task20_microgrid_sensor_widgets.domain.ColorOptions
import com.xaarlox.task20_microgrid_sensor_widgets.domain.MotionSensor
import com.xaarlox.task20_microgrid_sensor_widgets.domain.WidgetSettings
import com.xaarlox.task20_microgrid_sensor_widgets.domain.WidgetStyle
import java.util.Locale

/** Callbacks of the settings panel — grouped so as not to pass a dozen lambdas separately */
class WidgetSettingsActions(
    val onAccelColor: (Long) -> Unit,
    val onGyroColor: (Long) -> Unit,
    val onCompassColor: (Long) -> Unit,
    val onScale: (Float) -> Unit,
    val onSize: (Float) -> Unit,
    val onStrokeWidth: (Float) -> Unit,
    val onSmoothing: (Float) -> Unit,
    val onStyle: (WidgetStyle) -> Unit,
    val onToggleGrid: () -> Unit,
    val onToggleSensor: (MotionSensor) -> Unit,
    val onReset: () -> Unit
)

/** Customization of the components: colors, scale, size, line width, smoothing, style, visible sensors */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetSettingsPanel(
    settings: WidgetSettings,
    available: Set<MotionSensor>,
    actions: WidgetSettingsActions,
    modifier: Modifier = Modifier
) {
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Налаштування компонентів",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = actions.onReset) { Text("За замовчуванням") }
            }

            Caption("Сенсори на компасі")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MotionSensor.entries.forEach { sensor ->
                    val isAvailable = sensor in available
                    FilterChip(
                        selected = isAvailable && sensor in settings.visibleSensors,
                        onClick = { actions.onToggleSensor(sensor) },
                        enabled = isAvailable,
                        label = { Text(if (isAvailable) sensor.title else "${sensor.title} (немає)") }
                    )
                }
            }

            Caption("Колір вектора акселерометра")
            ColorRow(settings.accelColor, actions.onAccelColor)
            Caption("Колір вектора гіроскопа")
            ColorRow(settings.gyroColor, actions.onGyroColor)
            Caption("Колір стрілки півночі")
            ColorRow(settings.compassColor, actions.onCompassColor)

            LabeledSlider(
                "Масштаб векторів (чутливість)", "×${fmt(settings.scale)}",
                settings.scale, WidgetSettings.SCALE_RANGE, actions.onScale
            )
            LabeledSlider(
                "Розмір компаса", "${settings.sizeDp} dp",
                settings.sizeDp.toFloat(), WidgetSettings.SIZE_RANGE, actions.onSize
            )
            LabeledSlider(
                "Товщина ліній", "${fmt(settings.strokeWidthDp)} dp",
                settings.strokeWidthDp, WidgetSettings.STROKE_RANGE, actions.onStrokeWidth
            )
            LabeledSlider(
                "Згладжування (коефіцієнт фільтра)", fmt(settings.smoothing),
                settings.smoothing, WidgetSettings.SMOOTHING_RANGE, actions.onSmoothing
            )

            Caption("Стиль")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetStyle.entries.forEach { style ->
                    FilterChip(
                        selected = settings.style == style,
                        onClick = { actions.onStyle(style) },
                        label = { Text(style.title) }
                    )
                }
                FilterChip(
                    selected = settings.showGrid,
                    onClick = actions.onToggleGrid,
                    label = { Text("Сітка") })
            }
        }
    }
}

@Composable
private fun Caption(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Row of color swatches; the selected one has a thick border */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorRow(selected: Long, onSelect: (Long) -> Unit) {
    val border = MaterialTheme.colorScheme.onSurface
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ColorOptions.forEach { argb ->
            val isSelected = argb == selected
            Box(
                Modifier
                    .size(32.dp)
                    .background(Color(argb), CircleShape)
                    .border(
                        if (isSelected) BorderStroke(3.dp, border) else BorderStroke(
                            1.dp,
                            border.copy(alpha = 0.2f)
                        ),
                        CircleShape
                    )
                    .clickable { onSelect(argb) }
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row {
            Text(title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(
                valueText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

private fun fmt(value: Float): String = String.format(Locale.forLanguageTag("uk-UA"), "%.2f", value)