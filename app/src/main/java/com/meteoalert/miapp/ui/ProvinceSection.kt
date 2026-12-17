package com.meteoalert.miapp.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.data.Province
import com.meteoalert.miapp.data.WeatherAlert

/** Avisos calculados de una provincia (tras quitar los tipos ocultos). */
data class ProvinceRow(val province: Province, val alerts: List<WeatherAlert>) {
    val max get() = alerts.maxByOrNull { it.severity.ordinal }?.severity
}

/** Desplegable «Por provincia» dentro de la tarjeta de una comunidad. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProvinceSection(rows: List<ProvinceRow>, modifier: Modifier = Modifier) {
    if (rows.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    val with = rows.count { it.alerts.isNotEmpty() }
    Column(modifier.fillMaxWidth().animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Por provincia", style = MaterialTheme.typography.titleSmall)
                Text(
                    if (with == 0) "Sin avisos en ninguna provincia" else "$with de ${rows.size} con avisos",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Filled.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) rows.forEach { r ->
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(r.province.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    r.max?.let { SeverityBadge(it) }
                }
                if (r.alerts.isEmpty()) Text("Sin avisos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                r.alerts.forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TypeGlyph(a.type, MaterialTheme.colorScheme.onSurfaceVariant, 16.dp)
                        Text(a.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
    }
}
