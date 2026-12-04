package com.xaarlox.task18_microgrid_notifications.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task18_microgrid_notifications.domain.AlertCategory
import com.xaarlox.task18_microgrid_notifications.domain.AlertStatus
import com.xaarlox.task18_microgrid_notifications.ui.theme.AlarmRed
import com.xaarlox.task18_microgrid_notifications.ui.theme.AlarmRedDark
import com.xaarlox.task18_microgrid_notifications.ui.theme.StatusOk
import com.xaarlox.task18_microgrid_notifications.ui.theme.StatusOkDark
import com.xaarlox.task18_microgrid_notifications.ui.theme.StatusWarn
import com.xaarlox.task18_microgrid_notifications.ui.theme.StatusWarnDark
import com.xaarlox.task18_microgrid_notifications.ui.theme.WindBlue
import com.xaarlox.task18_microgrid_notifications.ui.theme.WindBlueDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatTime(timeMs: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.forLanguageTag("uk-UA")).format(Date(timeMs))

@Composable
fun categoryColor(category: AlertCategory): Color {
    val dark = isSystemInDarkTheme()
    return when (category) {
        AlertCategory.CRITICAL -> if (dark) AlarmRedDark else AlarmRed
        AlertCategory.WARNING -> if (dark) StatusWarnDark else StatusWarn
        AlertCategory.REMINDER -> if (dark) WindBlueDark else WindBlue
        AlertCategory.STATUS -> if (dark) StatusOkDark else StatusOk
    }
}

@Composable
fun statusColor(status: AlertStatus): Color {
    val dark = isSystemInDarkTheme()
    return when (status) {
        AlertStatus.ACTIVE -> if (dark) AlarmRedDark else AlarmRed
        AlertStatus.SNOOZED -> if (dark) StatusWarnDark else StatusWarn
        AlertStatus.ACKNOWLEDGED -> if (dark) StatusOkDark else StatusOk
        AlertStatus.DISMISSED -> MaterialTheme.colorScheme.outline
    }
}

/** Small colored label: category or status */
@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelMedium,
        color = color
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
}