package com.meteoalert.miapp.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.R

/** Icono de un tipo de alerta (mismo dibujo que el mapa) para usar en Compose. */
@Composable
fun AlertGlyph(typeKey: String, tint: Color, modifier: Modifier = Modifier.size(22.dp)) {
    val argb = tint.toArgb()
    Canvas(modifier) { drawIntoCanvas { AlertIcons.draw(it.nativeCanvas, typeKey, size.width / 2, size.height / 2, size.minDimension, argb) } }
}

/**
 * UN solo control de capas + leyenda: botón (para la barra superior) que abre una hoja con interruptores de
 * capas (radar, temperaturas, avisos) y de tipos de aviso (icono + nombre + interruptor; sirve de leyenda y filtro).
 * @param counts nº de comunidades con cada tipo (clave normalizada) para mostrar «3» junto al nombre
 * @param hiddenTypes tipos ocultos (claves normalizadas)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapLayersButton(
    showRadar: Boolean, showTemps: Boolean, showAlerts: Boolean,
    onRadar: (Boolean) -> Unit, onTemps: (Boolean) -> Unit, onAlerts: (Boolean) -> Unit,
    hiddenTypes: Set<String>, onHiddenTypes: (Set<String>) -> Unit,
    counts: Map<String, Int>,
    modifier: Modifier = Modifier,
    radarLabel: String = stringResource(R.string.layer_radar), tempsLabel: String = stringResource(R.string.layer_temps),
    alertsLabel: String = stringResource(R.string.layer_alerts),
) {
    var open by remember { mutableStateOf(false) }
    val desc = stringResource(R.string.layers_desc)
    Box(
        modifier.size(48.dp).clip(CircleShape).clickable { open = true }
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Layers, null, tint = MaterialTheme.colorScheme.primary)
        if (hiddenTypes.isNotEmpty() || !showRadar || !showTemps || !showAlerts) {
            Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
        }
    }
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
                SwitchRow(radarLabel, showRadar, onRadar)
                SwitchRow(tempsLabel, showTemps, onTemps)
                SwitchRow(alertsLabel, showAlerts, onAlerts)
                Text(stringResource(R.string.layers_types), Modifier.padding(start = 20.dp, top = 12.dp), style = MaterialTheme.typography.titleSmall)
                TypesGrid(hiddenTypes, onHiddenTypes, counts)
            }
        }
    }
}

/**
 * Cuadrícula de tipos de aviso (icono + nombre + recuento) con «Todos» / «Ninguno». Compartida por la hoja de capas del mapa
 * y el filtro de Alertas, para que ambos usen el mismo estado. [types] = tipos a mostrar.
 */
@Composable
fun TypesGrid(
    hiddenTypes: Set<String>, onHiddenTypes: (Set<String>) -> Unit, counts: Map<String, Int>,
    modifier: Modifier = Modifier, types: List<AlertIcons.Info> = AlertIcons.all,
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp), horizontalArrangement = Arrangement.End) {
            TextButton({ onHiddenTypes(emptySet()) }) { Text(stringResource(R.string.layers_all)) }
            TextButton({ onHiddenTypes(AlertIcons.all.map { it.key }.toSet()) }) { Text(stringResource(R.string.layers_none)) }
        }
        for (pair in types.chunked(2)) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (t in pair) TypeToggle(t, t.key !in hiddenTypes, counts[t.key] ?: 0, Modifier.weight(1f)) {
                onHiddenTypes(if (t.key in hiddenTypes) hiddenTypes - t.key else hiddenTypes + t.key)
            }
            if (pair.size == 1) Box(Modifier.weight(1f))
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { onChange(!checked) }.padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked, null)
    }
}

@Composable
private fun TypeToggle(t: AlertIcons.Info, on: Boolean, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val stateDesc = stringResource(if (on) R.string.type_visible else R.string.type_hidden)
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
            .semantics { contentDescription = t.label + stateDesc }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(if (on) cs.primary else cs.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) { AlertGlyph(t.key, if (on) cs.onPrimary else cs.onSurfaceVariant, Modifier.size(22.dp)) }
        Column(Modifier.weight(1f)) {
            Text(t.label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (on) cs.onSurface else cs.onSurfaceVariant)
            if (count > 0) Text(pluralStringResource(R.plurals.communities_short, count, count), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
        }
    }
}
