package com.meteoalert.miapp.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.map.CommunityAlert
import com.meteoalert.miapp.map.TempMarker
import com.meteoalert.miapp.map.WeatherMap

@Composable
fun MapScreen(
    state: UiState, nowMs: Long,
    onRadar: (Boolean) -> Unit, onTemps: (Boolean) -> Unit, onAlerts: (Boolean) -> Unit,
    onSelect: (String) -> Unit, onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snap = (state.data as? DataState.Success)?.snapshot
    val markers = remember(snap) {
        Communities.all.mapNotNull { c ->
            snap?.maxSeverity()?.get(c.id)?.let { CommunityAlert(c.id, c.name, c.lat, c.lon, it) }
        }
    }
    val temps = remember(state.temps) { state.temps.map { TempMarker(it.lat, it.lon, it.celsius) } }
    Box(modifier.fillMaxSize()) {
        WeatherMap(
            modifier = Modifier.fillMaxSize(),
            temps = temps, alerts = markers,
            showTemps = state.showTemps, showAlerts = state.showAlerts, showRadar = state.showRadar,
            onAlertClick = { onSelect(it.id) },
        )
        Column(Modifier.align(Alignment.TopStart).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f), shadowElevation = 4.dp,
            ) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    LayerChip("Radar", state.showRadar, onRadar)
                    LayerChip("Temp.", state.showTemps, onTemps)
                    LayerChip("Alertas", state.showAlerts, onAlerts)
                }
            }
            val d = state.data
            if (d !is DataState.Success || d.offlineError != null) StatusBanner(d, nowMs)
        }
        val sel = state.selectedId?.let { Communities.byId(it) }
        if (sel != null) {
            val row = AlertsLogic.rows(snap, emptySet()).firstOrNull { it.community.id == sel.id }
            Card(Modifier.align(Alignment.BottomCenter).padding(8.dp).padding(bottom = if (state.showRadar) 62.dp else 0.dp).fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(sel.name, style = MaterialTheme.typography.titleMedium)
                    val max = row?.maxSeverity
                    if (row == null || max == null) {
                        Text("Sin avisos en las próximas 48 h", style = MaterialTheme.typography.bodyLarge)
                    } else {
                        SeverityBadge(max)
                        Text(row.alerts.joinToString(" · ") { "${it.type.emoji} ${it.type.label}" }, style = MaterialTheme.typography.bodyLarge)
                    }
                    Button(onClick = onOpenDetails) { Text("Ver detalle y consejos") }
                }
            }
        }
    }
}

@Composable
private fun LayerChip(label: String, selected: Boolean, onChange: (Boolean) -> Unit) {
    FilterChip(selected = selected, onClick = { onChange(!selected) }, label = { Text(label) })
}
