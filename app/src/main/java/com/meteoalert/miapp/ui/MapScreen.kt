package com.meteoalert.miapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.R
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.map.AlertGrouping
import com.meteoalert.miapp.map.CommunityAlert
import com.meteoalert.miapp.map.CommunityPicker
import com.meteoalert.miapp.map.DebugAlerts
import com.meteoalert.miapp.map.MapLayersButton
import com.meteoalert.miapp.map.TempMarker
import com.meteoalert.miapp.map.WeatherMap
import com.meteoalert.miapp.ui.theme.severityColors
import kotlin.math.roundToInt

/**
 * Pestaña Mapa. La comunidad seleccionada vive en el ViewModel ([UiState.selectedId]): tocarla en el mapa, en la lista de
 * Alertas o en el selector es lo mismo. La hoja resumen ofrece «Ver avisos» ([onOpenAlerts]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MapScreen(
    state: UiState, active: Boolean, showWelcome: Boolean, showOffline: Boolean, radarFrameMs: Long,
    onRadar: (Boolean) -> Unit, onTemps: (Boolean) -> Unit, onAlerts: (Boolean) -> Unit,
    onHiddenTypes: (Set<String>) -> Unit, onSelect: (String?) -> Unit, onOpenAlerts: (String) -> Unit,
    onDismissWelcome: () -> Unit, onDismissOffline: () -> Unit, onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp, bottomInset: Dp = 0.dp,
) {
    val snap = (state.data as? DataState.Success)?.snapshot
    val ctx = LocalContext.current
    var demo by remember { mutableStateOf(false) }
    val hidden = state.hiddenTypes
    val mapAlerts = remember(snap, demo) { if (demo) DebugAlerts.samples else AlertsLogic.mapAlerts(snap) }
    // Severidad por comunidad SIN los tipos ocultos: el relleno y los pines reflejan solo lo visible.
    val severity = remember(snap, demo, hidden) {
        if (demo) AlertGrouping.group(DebugAlerts.samples, hidden).associate { it.communityId to it.maxSeverity }
        else AlertsLogic.severityMap(snap, hidden)
    }
    val markers = remember(severity, demo) {
        if (demo) emptyList() else Communities.all.mapNotNull { c ->
            severity[c.id]?.let { CommunityAlert(c.id, c.name, c.lat, c.lon, it) }
        }
    }
    val provinceAlerts = remember(snap, state.selectedId, demo) { if (demo) emptyList() else AlertsLogic.provinceMapAlerts(snap, state.selectedId) }
    val counts = remember(mapAlerts) { AlertGrouping.counts(mapAlerts) }
    val temps = remember(state.temps) { state.temps.map { TempMarker(it.lat, it.lon, it.celsius) } }
    var barHeight by remember { mutableStateOf(0.dp) }
    var controlsHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val topPad = topInset + 4.dp
    val titleRowH = 48.dp

    Box(modifier.fillMaxSize()) {
        WeatherMap(
            modifier = Modifier.fillMaxSize(),
            temps = temps, alerts = markers,
            showTemps = state.showTemps, showAlerts = state.showAlerts, showRadar = state.showRadar && active,
            onAlertClick = { onSelect(it.id) }, mapAlerts = mapAlerts, provinceAlerts = provinceAlerts, hiddenAlertTypes = hidden,
            selectedCommunityId = state.selectedId, severityByCommunity = severity, onCommunitySelected = onSelect,
            topControlsHeight = controlsHeight, extraBottomInset = if (state.selectedId != null) 150.dp else 0.dp,
            topInset = topPad + titleRowH + 6.dp, bottomInset = bottomInset, onBarHeight = { barHeight = it },
            radarFrameMs = radarFrameMs,
            forecast = null, // la previsión se quitó de la barra de radar
        )
        // Controles superiores: título + Opciones, y UNA barra fina (comunidad | capas y tipos de aviso).
        Column(
            Modifier.align(Alignment.TopStart).padding(start = Dimens.screenH, end = Dimens.screenH, top = topPad).fillMaxWidth()
                .onSizeChanged { controlsHeight = with(density) { it.height.toDp() } + topPad + 8.dp },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(titleRowH), verticalAlignment = Alignment.CenterVertically) {
                // Pastilla translúcida: el título se lee con contraste AA sobre cualquier mapa, claro u oscuro.
                Surface(
                    shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)), shadowElevation = 4.dp,
                ) {
                    ScreenTitle(
                        MaterialTheme.colorScheme.onSurface,
                        Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            .combinedClickable(onClick = {}, onLongClick = { if (DebugAlerts.available(ctx)) demo = !demo }),
                    )
                }
                Box(Modifier.weight(1f))
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f), shadowElevation = 4.dp) {
                    SettingsButton(onSettings, tint = MaterialTheme.colorScheme.onSurface)
                }
            }
            Row(Modifier.fillMaxWidth().padding(end = 56.dp)) {
                Glass(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        CommunityPicker(state.selectedId, severity, onSelect, Modifier.weight(1f), embedded = true)
                        Box(Modifier.width(1.dp).height(24.dp).background(MaterialTheme.colorScheme.outlineVariant))
                        MapLayersButton(state.showRadar, state.showTemps, state.showAlerts, onRadar, onTemps, onAlerts, hidden, onHiddenTypes, counts)
                    }
                }
            }
        }

        // Zona inferior: sobre la barra de radar y la navegación (no tapa ubicación ni radar).
        val sel = state.selectedId?.let { Communities.byId(it) }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = bottomInset + barHeight + 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AnimatedVisibility(showOffline && sel == null, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
                Notice(
                    Icons.Filled.CloudOff, stringResource(R.string.offline_banner), "", onDismiss = onDismissOffline,
                    container = MaterialTheme.colorScheme.errorContainer, content = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            AnimatedVisibility(showWelcome && !showOffline && sel == null && snap != null, enter = fadeIn(), exit = fadeOut()) {
                Notice(Icons.Filled.TouchApp, stringResource(R.string.welcome_title), stringResource(R.string.welcome_body), onDismiss = onDismissWelcome)
            }
            AnimatedVisibility(
                sel != null, enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it },
            ) {
                // Se conserva el último valor para que la animación de salida no pierda el contenido.
                val last = remember { mutableStateOf(sel) }
                if (sel != null) last.value = sel
                last.value?.let { c ->
                    val row = remember(snap, c.id, hidden) { AlertsLogic.rows(snap, hidden, c.id).firstOrNull() }
                    CommunitySheet(c.name, row, AlertsLogic.provinceRows(snap, hidden, c.id), onClose = { onSelect(null) }, onOpenAlerts = { onOpenAlerts(c.id) })
                }
            }
        }
    }
}

@Composable
private fun Glass(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        shadowElevation = 6.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        content = content,
    )
}

/** Hoja inferior pequeña y arrastrable: arriba = ampliar, abajo = reducir / cerrar. Siempre con «Ver avisos». */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommunitySheet(name: String, row: CommunityRow?, provinces: List<ProvinceRow>, onClose: () -> Unit, onOpenAlerts: () -> Unit) {
    var expanded by remember(name) { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }
    val worst = row?.alerts?.firstOrNull()
    val sc = worst?.let { severityColors(it.severity) }
    Surface(
        Modifier.fillMaxWidth()
            .offset { IntOffset(0, drag.coerceAtLeast(0f).roundToInt()) }
            .draggable(
                rememberDraggableState { drag += it }, Orientation.Vertical,
                onDragStopped = { v ->
                    when {
                        drag < -40f || v < -900f -> expanded = true
                        drag > 40f || v > 900f -> if (expanded) expanded = false else onClose()
                    }
                    drag = 0f
                },
            ),
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 10.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.animateContentSize().padding(start = 16.dp, end = 4.dp, bottom = 12.dp)) {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp, end = 12.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outlineVariant))
            }
            Row(Modifier.clickable { expanded = !expanded }, verticalAlignment = Alignment.CenterVertically) {
                if (worst != null && sc != null) TypeDisc(worst.type, sc.container, sc.onContainer, size = 40.dp)
                Column(Modifier.weight(1f).padding(start = if (worst != null) 12.dp else 0.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        worst?.summary ?: stringResource(R.string.no_alerts_48), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (expanded) 3 else 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                CloseButton(onClose)
            }
            if (worst != null) {
                FlowRow(Modifier.padding(end = 12.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SeverityBadge(worst.severity)
                    SourceBadge(worst.source)
                    if (expanded) row.alerts.map { it.type }.distinct().forEach {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TypeGlyph(it, MaterialTheme.colorScheme.onSurfaceVariant, 16.dp)
                            Text(" ${it.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            val withAlerts = provinces.filter { it.alerts.isNotEmpty() }
            if (expanded && withAlerts.isNotEmpty()) Column(Modifier.padding(end = 12.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Por provincia", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                withAlerts.forEach { r ->
                    Text(
                        r.province.name + ": " + r.alerts.joinToString(", ") { it.type.label + " (" + it.severity.label + ")" },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Button(onOpenAlerts, Modifier.padding(end = 12.dp, top = 10.dp).fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.view_alerts))
            }
        }
    }
}
