package com.meteoalert.miapp.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.Province
import com.meteoalert.miapp.data.WeatherAlert

/** Avisos de una provincia (tras quitar los tipos ocultos). */
data class ProvinceRow(val province: Province, val alerts: List<WeatherAlert>) {
    val max get() = alerts.maxByOrNull { it.severity.ordinal }?.severity
}

/** Tipos de aviso que el desglose por provincia ya cubre (la tarjeta de comunidad no los repite). */
fun List<ProvinceRow>.coveredTypes(): Set<AlertType> = flatMap { r -> r.alerts.map { it.type } }.toSet()

/**
 * Desglose «Por provincia»: una línea por aviso (tipo, nivel, horario y zonas AEMET) y, aparte, las provincias sin avisos
 * en una sola línea. Después, UN solo «Qué hacer» con los consejos (sin repetir) de los tipos presentes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProvinceSection(rows: List<ProvinceRow>, modifier: Modifier = Modifier) {
    if (rows.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(true) }
    val with = rows.filter { it.alerts.isNotEmpty() }
    val without = rows.filter { it.alerts.isEmpty() }
    Column(modifier.fillMaxWidth().animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Por provincia", style = MaterialTheme.typography.titleSmall)
                Text(
                    if (with.isEmpty()) "Sin avisos en ninguna provincia" else "${with.size} de ${rows.size} con avisos",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Filled.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) {
            with.forEach { r ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(r.province.name, style = MaterialTheme.typography.titleSmall)
                    r.alerts.forEach { a ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            TypeGlyph(a.type, MaterialTheme.colorScheme.onSurfaceVariant, 20.dp, Modifier.padding(top = 2.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                                    Text(a.type.label, style = MaterialTheme.typography.bodyMedium)
                                    SeverityBadge(a.severity)
                                    SourceBadge(a.source)
                                }
                                Text(
                                    AlertsLogic.formatRange(a) + if (a.zones.isNotEmpty()) " · " + a.zones.joinToString(", ") else "",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
            if (without.isNotEmpty()) Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.CheckCircle, null, Modifier.size(16.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Sin avisos: " + without.joinToString(", ") { it.province.name },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val advice = with.flatMap { it.alerts }.map { it.type }.distinct().flatMap { t -> com.meteoalert.miapp.data.SafetyAdvice.forType(t) }.distinct()
            if (advice.isNotEmpty()) {
                Text(
                    androidx.compose.ui.res.stringResource(com.meteoalert.miapp.R.string.what_to_do).uppercase(),
                    Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                advice.forEach {
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CheckCircle, null, Modifier.padding(top = 3.dp).size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
