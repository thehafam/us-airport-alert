package com.thehafam.airportalert.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thehafam.airportalert.model.AirportEvent
import com.thehafam.airportalert.model.AirportStatus
import com.thehafam.airportalert.model.Level
import com.thehafam.airportalert.ui.theme.color
import java.text.DateFormat
import java.util.Date

fun Level.label() = when (this) {
    Level.NORMAL -> "Normal"
    Level.DELAY -> "Delays"
    Level.GROUND_STOP -> "Ground Stop"
    Level.CLOSED -> "Closed"
}

private fun fmt(m: Int?) = when {
    m == null -> "?"
    m >= 60 -> "${m / 60}h ${m % 60}m"
    else -> "${m}m"
}

fun AirportEvent.describe(): String = when (type) {
    "GROUND_STOP" -> "Ground stop · $reason" + (endTime?.let { " · until $it" } ?: "")
    "GROUND_DELAY" -> "Ground delay avg ${fmt(avgMin)}, max ${fmt(maxMin)} · $reason"
    "DEPARTURE_DELAY", "ARRIVAL_DELAY" ->
        (if (type == "ARRIVAL_DELAY") "Arrival" else "Departure") +
            " delay ${fmt(minMin)}–${fmt(maxMin)}" + (trend?.let { " · ${it.lowercase()}" } ?: "")
    "CLOSURE" -> "Airport closed" + (reopen?.let { " until $it" } ?: "")
    else -> type
}

/** status == null → 아직 동기화 전 */
@Composable
fun StatusCard(code: String, status: AirportStatus?, onRemove: (() -> Unit)? = null) {
    val level = status?.level
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.size(12.dp).background(level?.color() ?: MaterialTheme.colorScheme.outline, CircleShape))
                Spacer(Modifier.width(10.dp))
                Text(code, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(level?.label() ?: "Loading…", style = MaterialTheme.typography.titleSmall, color = level?.color() ?: MaterialTheme.colorScheme.outline)
                Spacer(Modifier.weight(1f))
                if (onRemove != null) IconButton(onClick = onRemove) { Icon(Icons.Default.Close, "Remove $code") }
            }
            status?.let { s ->
                Text(s.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                s.events.forEach { Text("• ${it.describe()}", style = MaterialTheme.typography.bodyMedium) }
                Text(
                    "Updated ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(s.fetchedAt))}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}
