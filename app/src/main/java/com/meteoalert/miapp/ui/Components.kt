package com.meteoalert.miapp.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert
import com.meteoalert.miapp.ui.theme.severityColors

fun Severity.icon(): ImageVector = if (this == Severity.YELLOW) Icons.Filled.Info else Icons.Filled.Warning

/** Etiqueta de severidad: icono + texto (no depende solo del color). */
@Composable
fun SeverityBadge(s: Severity, modifier: Modifier = Modifier) {
    val c = severityColors(s)
    Surface(
        modifier = modifier.semantics { contentDescription = "Nivel ${s.label}" },
        color = c.container, contentColor = c.onContainer, shape = RoundedCornerShape(50),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(s.icon(), contentDescription = null, Modifier.size(16.dp))
            Text(" ${s.label}", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Aviso de estado de los datos: cargando/error/sin conexión + antigüedad. */
@Composable
fun StatusBanner(data: DataState, nowMs: Long, modifier: Modifier = Modifier) {
    val (text, isProblem) = when (data) {
        DataState.Loading -> "Cargando avisos…" to false
        is DataState.Error -> "No se pudieron cargar los datos: ${data.error.message}" to true
        is DataState.Success -> {
            val age = AlertsLogic.ageLabel(AlertsLogic.ageMinutes(nowMs, data.snapshot.fetchedAtMs))
            if (data.offlineError != null) "Sin conexión: datos guardados, $age" to true
            else age.replaceFirstChar { it.uppercase() } to false
        }
    }
    Surface(
        modifier = modifier,
        color = if (isProblem) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (isProblem) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
    }
}

/** Detalle de una alerta: tipo, nivel, horario y consejos. */
@Composable
fun AlertDetail(a: WeatherAlert, modifier: Modifier = Modifier) {
    val c = severityColors(a.severity)
    Card(
        modifier.fillMaxWidth().animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = c.container, contentColor = c.onContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(a.type.emoji, style = MaterialTheme.typography.titleLarge)
                Column(Modifier.weight(1f)) {
                    Text(a.type.label, style = MaterialTheme.typography.titleMedium)
                    Text("${a.severity.label} · ${AlertsLogic.formatRange(a)}", style = MaterialTheme.typography.labelLarge)
                }
            }
            Text(a.detail, style = MaterialTheme.typography.bodyLarge)
            Text("Qué hacer", style = MaterialTheme.typography.labelLarge)
            a.advice.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
