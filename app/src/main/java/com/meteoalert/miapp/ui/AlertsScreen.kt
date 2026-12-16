package com.meteoalert.miapp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.Severity

@Composable
fun AlertsScreen(
    state: UiState, nowMs: Long, showNotifPrompt: Boolean,
    onToggleType: (AlertType) -> Unit, onClearFilter: () -> Unit,
    onSelect: (String?) -> Unit, onEnableNotifs: () -> Unit, onDismissPrompt: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snap = (state.data as? DataState.Success)?.snapshot
    val rows = AlertsLogic.rows(snap, state.filter)
    val types = AlertsLogic.availableTypes(snap)
    LazyColumn(
        modifier, contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { StatusBanner(state.data, nowMs) }
        if (state.data is DataState.Error) item { Button(onClick = onRetry) { Text("Reintentar") } }
        if (state.data is DataState.Loading) item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator() }
        }
        if (showNotifPrompt) item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Recibe avisos importantes", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Te avisaremos de alertas naranja y roja de la comunidad que elijas. Toca una comunidad para seguirla.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row {
                        Button(onClick = onEnableNotifs) { Text("Activar avisos") }
                        TextButton(onClick = onDismissPrompt) { Text("Ahora no") }
                    }
                }
            }
        }
        if (types.isNotEmpty()) item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = state.filter.isEmpty(), onClick = onClearFilter, label = { Text("Todas") }) }
                items(types) { t ->
                    FilterChip(
                        selected = t in state.filter, onClick = { onToggleType(t) },
                        label = { Text("${t.emoji} ${t.label}") },
                    )
                }
            }
        }
        if (snap != null && rows.none { it.alerts.isNotEmpty() }) item {
            Text("Sin avisos en las próximas 48 h", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp))
        }
        val reds = rows.count { it.maxSeverity == Severity.RED }
        if (reds > 0) item {
            Text("Alertas rojas ($reds)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
        }
        items(rows, key = { it.community.id }) { row ->
            val expanded = state.selectedId == row.community.id
            CommunityCard(row, expanded) { onSelect(if (expanded) null else row.community.id) }
        }
    }
}

@Composable
fun CommunityCard(row: CommunityRow, expanded: Boolean, onClick: () -> Unit) {
    val max = row.maxSeverity
    Card(
        Modifier.fillMaxWidth().clickable(onClickLabel = if (expanded) "Contraer" else "Ver detalle", role = Role.Button, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(row.community.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (row.alerts.isEmpty()) "Sin avisos" else row.alerts.joinToString(" ") { it.type.emoji },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics {
                            contentDescription = row.alerts.joinToString(", ") { it.type.label }.ifEmpty { "Sin avisos" }
                        },
                    )
                }
                if (max != null) SeverityBadge(max)
            }
            if (expanded) {
                if (row.alerts.isEmpty()) Text("No hay avisos previstos.", style = MaterialTheme.typography.bodyMedium)
                row.alerts.forEach { AlertDetail(it) }
            }
        }
    }
}
