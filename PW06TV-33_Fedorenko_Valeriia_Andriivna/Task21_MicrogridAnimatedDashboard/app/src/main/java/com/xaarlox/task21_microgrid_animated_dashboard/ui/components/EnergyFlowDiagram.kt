package com.xaarlox.task21_microgrid_animated_dashboard.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Air
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xaarlox.task21_microgrid_animated_dashboard.domain.DashboardSnapshot
import com.xaarlox.task21_microgrid_animated_dashboard.domain.MicrogridConfig
import com.xaarlox.task21_microgrid_animated_dashboard.domain.OperatingMode
import com.xaarlox.task21_microgrid_animated_dashboard.ui.fmt
import com.xaarlox.task21_microgrid_animated_dashboard.ui.kw
import com.xaarlox.task21_microgrid_animated_dashboard.ui.signed
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.AlarmRed
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.AlarmRedDark
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.GoldenYellow
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.GoldenYellowDark
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.StatusLoad
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.StatusLoadDark
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.StatusOk
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.StatusOkDark
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.SunOrange
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.SunOrangeDark
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.WindBlue
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.WindBlueDark
import kotlin.math.abs
import kotlin.math.hypot

/** Nodes of the single-line diagram; positions are fractions of the canvas size */
enum class FlowNode(val title: String, val icon: ImageVector, val x: Float, val y: Float) {
    PV("СЕС", Icons.Filled.WbSunny, 0.14f, 0.2f),
    WIND("ВЕУ", Icons.Filled.Air, 0.14f, 0.8f),
    BUS("Шина", Icons.Filled.Hub, 0.5f, 0.5f),
    LOAD("Навантаження", Icons.Filled.Home, 0.86f, 0.2f),
    GRID("Мережа", Icons.Filled.ElectricalServices, 0.86f, 0.8f),
    BESS("BESS", Icons.Filled.BatteryChargingFull, 0.5f, 0.88f)
}

/** Edge between a node and the bus; positive power flows in the from → to direction */
private data class Edge(val from: FlowNode, val to: FlowNode, val powerKw: Double, val color: Color)

/**
 * Animated energy flow diagram.
 *  - Particles move along each line with a speed proportional to the power, their direction follows
 *    the sign of the power. Positions are integrated frame by frame with withFrameNanos, so changing
 *    the speed never makes particles jump (unlike `phase * speed`).
 *  - updateTransition on the operating mode animates several values in sync: bus color and
 *    alarm halo for a deficit.
 *  - Line width is animated with animateFloatAsState.
 *  - Tap on a node selects it; details appear with AnimatedVisibility / AnimatedContent.
 */
@Composable
fun EnergyFlowDiagram(
    snapshot: DashboardSnapshot,
    selected: FlowNode?,
    onSelect: (FlowNode?) -> Unit,
    animate: Boolean,
    modifier: Modifier = Modifier,
    config: MicrogridConfig = MicrogridConfig()
) {
    val dark = isSystemInDarkTheme()
    val flows = snapshot.flows
    val pvColor = if (dark) SunOrangeDark else SunOrange
    val windColor = if (dark) WindBlueDark else WindBlue
    val loadColor = if (dark) StatusLoadDark else StatusLoad
    val okColor = if (dark) StatusOkDark else StatusOk
    val gridColor = if (dark) GoldenYellowDark else GoldenYellow
    val alarmColor = if (dark) AlarmRedDark else AlarmRed
    val idle = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val nodeFill = MaterialTheme.colorScheme.surface
    val textColor = MaterialTheme.colorScheme.onSurface

    val edges = listOf(
        Edge(FlowNode.PV, FlowNode.BUS, flows.pvKw, pvColor),
        Edge(FlowNode.WIND, FlowNode.BUS, flows.windKw, windColor),
        Edge(FlowNode.BUS, FlowNode.LOAD, flows.loadKw, loadColor),
        Edge(FlowNode.GRID, FlowNode.BUS, flows.gridKw, gridColor),
        Edge(FlowNode.BUS, FlowNode.BESS, flows.batteryKw, okColor)
    )
    val maxPower = maxOf(config.pvRatedKw, config.baseLoadKw * 1.5).toFloat()

    // --- Synchronized mode transition -------------------------------------------------------
    val transition = updateTransition(targetState = flows.mode, label = "mode")
    val busColor by transition.animateColor(
        transitionSpec = { tween(700) },
        label = "busColor"
    ) { mode ->
        when (mode) {
            OperatingMode.SELF_SUFFICIENT -> okColor
            OperatingMode.EXPORTING -> pvColor
            OperatingMode.IMPORTING -> gridColor
            OperatingMode.DEFICIT -> alarmColor
        }
    }
    val alarmHalo by transition.animateFloat(
        transitionSpec = { spring(stiffness = Spring.StiffnessLow) },
        label = "alarmHalo"
    ) { mode -> if (mode == OperatingMode.DEFICIT) 1f else 0f }

    // --- Particle phases, integrated per frame -------------------------------------------------
    val phases = remember { mutableStateListOf(0f, 0f, 0f, 0f, 0f) }
    val speeds by rememberUpdatedState(edges.map { (it.powerKw / maxPower).toFloat() * 0.9f })
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = (now - last) / 1e9f
                    speeds.forEachIndexed { i, v ->
                        // Sign of the speed = direction of the energy flow
                        phases[i] = ((phases[i] + v * dt) % 1f + 1f) % 1f
                    }
                }
                last = now
            }
        }
    }

    val widths = edges.map { e ->
        animateFloatAsState(
            targetValue = 3f + 9f * (abs(e.powerKw).toFloat() / maxPower).coerceIn(0f, 1f),
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = "width_${e.from}_${e.to}"
        )
    }
    val selection by animateFloatAsState(if (selected != null) 1f else 0f, label = "selection")

    val measurer = rememberTextMeasurer()
    val painters = FlowNode.entries.associateWith { rememberVectorPainter(it.icon) }
    val onSelectState by rememberUpdatedState(onSelect)

    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.35f)
                .pointerInput(Unit) {
                    detectTapGestures { tap ->
                        val hit = FlowNode.entries.minByOrNull {
                            hypot(tap.x - it.x * size.width, tap.y - it.y * size.height)
                        }
                        val distance = hit?.let {
                            hypot(
                                tap.x - it.x * size.width,
                                tap.y - it.y * size.height
                            )
                        }
                        onSelectState(if (distance != null && distance < size.width * 0.1f) hit else null)
                    }
                }
        ) {
            val nodeRadius = size.minDimension * 0.085f
            fun center(n: FlowNode) = Offset(n.x * size.width, n.y * size.height)

            // Lines and particles
            edges.forEachIndexed { i, e ->
                val start = center(e.from)
                val end = center(e.to)
                val active = abs(e.powerKw) > 0.1
                drawLine(
                    if (active) e.color.copy(alpha = 0.45f) else idle,
                    start, end, strokeWidth = widths[i].value, cap = StrokeCap.Round
                )
                if (active && animate) {
                    repeat(PARTICLES) { k ->
                        val t = (phases[i] + k.toFloat() / PARTICLES) % 1f
                        val p =
                            Offset(start.x + (end.x - start.x) * t, start.y + (end.y - start.y) * t)
                        drawCircle(e.color, widths[i].value * 0.55f + 2f, p)
                    }
                }
            }

            // Deficit halo around the bus (animated together with the bus color)
            if (alarmHalo > 0.01f) {
                drawCircle(
                    alarmColor.copy(alpha = 0.25f * alarmHalo),
                    nodeRadius * (1.4f + 0.6f * alarmHalo),
                    center(FlowNode.BUS)
                )
            }

            // Nodes
            FlowNode.entries.forEach { node ->
                val c = center(node)
                val isSelected = node == selected
                val ring = if (node == FlowNode.BUS) busColor else textColor.copy(alpha = 0.5f)
                drawCircle(nodeFill, nodeRadius, c)
                drawCircle(
                    ring,
                    nodeRadius,
                    c,
                    style = Stroke(if (node == FlowNode.BUS) 6f else 3f)
                )
                if (isSelected) {
                    drawCircle(
                        busColor,
                        nodeRadius * (1f + 0.25f * selection),
                        c,
                        style = Stroke(4f)
                    )
                }
                val iconSize = nodeRadius * 1.1f
                translate(c.x - iconSize / 2, c.y - iconSize / 2) {
                    with(painters.getValue(node)) {
                        draw(
                            Size(iconSize, iconSize),
                            colorFilter = ColorFilter.tint(if (node == FlowNode.BUS) busColor else textColor)
                        )
                    }
                }
                val label = measurer.measure(
                    "${node.title}\n${nodeValue(node, snapshot)}",
                    TextStyle(color = textColor, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                )
                val below = node.y < 0.5f || node == FlowNode.BUS
                val ty =
                    if (below) c.y + nodeRadius + 4f else c.y - nodeRadius - 4f - label.size.height
                drawText(label, topLeft = Offset(c.x - label.size.width / 2f, ty))
            }
        }

        // Mode title animated as a text swap
        AnimatedContent(
            targetState = flows.mode,
            transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(400)) },
            label = "modeTitle"
        ) { mode ->
            Text(
                "Режим: ${mode.title} · автономність ${fmt(flows.autonomyPercent, 0)}%",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = busColor
            )
        }

        AnimatedVisibility(
            visible = selected != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            AnimatedContent(
                targetState = selected,
                transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) },
                label = "nodeDetails"
            ) { node ->
                if (node != null) NodeDetails(node, snapshot, onClose = { onSelectState(null) })
            }
        }
    }
}

private const val PARTICLES = 4

private fun nodeValue(node: FlowNode, s: DashboardSnapshot): String = when (node) {
    FlowNode.PV -> kw(s.flows.pvKw)
    FlowNode.WIND -> kw(s.flows.windKw)
    FlowNode.BUS -> "${fmt(s.flows.autonomyPercent, 0)}%"
    FlowNode.LOAD -> kw(s.flows.loadKw)
    FlowNode.GRID -> kw(abs(s.flows.gridKw))
    FlowNode.BESS -> "${fmt(s.flows.socPercent, 0)}%"
}

@Composable
private fun NodeDetails(node: FlowNode, s: DashboardSnapshot, onClose: () -> Unit) {
    val lines: List<String> = when (node) {
        FlowNode.PV -> listOf(
            "Потужність: ${kw(s.flows.pvKw)} з ${kw(s.trackerKw)} можливих",
            "Нахил ${fmt(s.panel.tiltDeg, 0)}°, азимут ${fmt(s.panel.azimuthDeg, 0)}°",
            "Сонце: висота ${fmt(s.sun.elevationDeg, 0)}°, азимут ${fmt(s.sun.azimuthDeg, 0)}°",
            "Прозорість неба: ${fmt(s.weather.cloudFactor * 100, 0)}%"
        )

        FlowNode.WIND -> listOf(
            "Потужність: ${kw(s.flows.windKw)}",
            "Швидкість вітру: ${fmt(s.weather.windSpeedMs)} м/с"
        )

        FlowNode.BUS -> listOf(
            "Генерація: ${kw(s.flows.generationKw)}",
            "Обмеження ВДЕ: ${kw(s.flows.curtailedKw)}",
            "Непокрите навантаження: ${kw(s.flows.unservedKw)}"
        )

        FlowNode.LOAD -> listOf("Споживання: ${kw(s.flows.loadKw)}")
        FlowNode.GRID -> listOf("Обмін: ${signed(s.flows.gridKw, "імпорт", "експорт")}")
        FlowNode.BESS -> listOf(
            "Заряд: ${fmt(s.flows.socPercent)}%",
            "Потужність: ${signed(s.flows.batteryKw, "заряд", "розряд")}"
        )
    }
    Surface(
        onClick = onClose,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row {
                Text(
                    node.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(8.dp))
                Text("(натисніть, щоб закрити)", style = MaterialTheme.typography.labelSmall)
            }
            lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}