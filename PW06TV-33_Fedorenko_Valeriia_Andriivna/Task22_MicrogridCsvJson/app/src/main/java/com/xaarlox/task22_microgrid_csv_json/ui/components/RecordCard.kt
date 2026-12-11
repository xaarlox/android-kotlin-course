package com.xaarlox.task22_microgrid_csv_json.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xaarlox.task22_microgrid_csv_json.domain.DateTimes
import com.xaarlox.task22_microgrid_csv_json.domain.EnergyRecord
import com.xaarlox.task22_microgrid_csv_json.domain.RecordStatus
import com.xaarlox.task22_microgrid_csv_json.ui.color
import com.xaarlox.task22_microgrid_csv_json.ui.fmt

@Composable
fun RecordCard(
    record: EnergyRecord,
    dates: DateTimes,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Colored stripe = source type
            Box(
                Modifier
                    .width(6.dp)
                    .height(72.dp)
                    .background(
                        record.sourceType.color(),
                        RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
                    )
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${record.sourceType.shortTitle} · ${record.sourceName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    if (record.status != RecordStatus.NORMAL) StatusBadge(record.status)
                }
                Text(
                    dates.display(record.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${fmt(record.powerKw)} кВт · ${fmt(record.energyKwh)} кВт·год" +
                            (record.voltageV?.let { " · ${fmt(it, 0)} В" } ?: "") +
                            (record.frequencyHz?.let { " · ${fmt(it, 2)} Гц" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (record.note.isNotBlank()) {
                    Text(
                        record.note,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "Редагувати"
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Видалити"
                )
            }
        }
    }
}

@Composable
fun StatusBadge(status: RecordStatus) {
    Surface(shape = RoundedCornerShape(8.dp), color = status.color().copy(alpha = 0.18f)) {
        Text(
            status.title,
            color = status.color(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}