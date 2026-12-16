package com.meteoalert.miapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.R
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.map.CameraRequest
import com.meteoalert.miapp.map.CommunityAlert
import com.meteoalert.miapp.map.CommunityPicker
import com.meteoalert.miapp.map.MapRegion
import com.meteoalert.miapp.map.TempMarker
import com.meteoalert.miapp.map.WeatherMap
import com.meteoalert.miapp.ui.theme.heroBrush
import com.meteoalert.miapp.ui.theme.severityColors
import kotlin.math.roundToInt

@Composable
fun MapScreen(
    state: UiState, active: Boolean, showHint: Boolean, showOffline: Boolean,
    onRadar: (Boolean) -> Unit, onTemps: (Boolean) -> Unit, onAlerts: (Boolean) -> Unit,
    onSelect: (String?) -> Unit, onOpenDetails: (String) -> Unit,
    onDismissHint: () -> Unit, onDismissOffline: () -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp, bottomInset: Dp = 0.dp,
) {
    val snap = (state.data as? DataState.Success)?.snapshot
    val markers = remember(snap) {
        Communities.all.mapNotNull { c ->
            snap?.maxSeverity()?.get(c.id)?.let { CommunityAlert(c.id, c.name, c.lat, c.lon, it) }
        }
    }
    val temps = remember(state.temps) { state.temps.map { TempMarker(it.lat, it.lon, it.celsius) } }
    var camera by remember { mutableStateOf<CameraRequest?>(null) }
    var cameraToken by remember { mutableIntStateOf(0) }
    var barHeight by remember { mutableStateOf(0.dp) }
    var controlsHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val severity = remember(snap) { snap?.maxSeverity().orEmpty() }
    val topPad = topInset + 8.dp

    Box(modifier.fillMaxSize()) {
        WeatherMap(
            modifier = Modifier.fillMaxSize(),
            temps = temps, alerts = markers,
            showTemps = state.showTemps, showAlerts = state.showAlerts, showRadar = state.showRadar && active,
            onAlertClick = { onSelect(it.id) },
            selectedCommunityId = state.mapSelectedId, severityByCommunity = severity, onCommunitySelected = onSelect,
            topControlsHeight = controlsHeight, extraBottomInset = if (state.mapSelectedId != null) 150.dp else 0.dp,
            topInset = topPad, bottomInset = bottomInset, cameraRequest = camera, onBarHeight = { barHeight = it },
        )
        // Controles superiores: marca discreta, capas y regiones.
        Column(
            Modifier.align(Alignment.TopStart).padding(start = Dimens.screenH, end = Dimens.screenH, top = topPad).fillMaxWidth()
                .onSizeChanged { controlsHeight = with(density) { it.height.toDp() } + topPad + 8.dp },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.height(48.dp), contentAlignment = Alignment.CenterStart) { Glass(Modifier.heightIn(min = 32.dp)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(heroBrush()))
                    Text(
                        "METEOALERT", Modifier.padding(start = 8.dp), maxLines = 1, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            } }
            Glass(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    LayerChip(stringResource(R.string.layer_radar), Icons.Filled.Radar, state.showRadar, onRadar)
                    LayerChip(stringResource(R.string.layer_temp), Icons.Filled.Thermostat, state.showTemps, onTemps)
                    LayerChip(stringResource(R.string.layer_alerts), Icons.Filled.Warning, state.showAlerts, onAlerts)
                }
            }
            CommunityPicker(state.mapSelectedId, severity, onSelect, Modifier.fillMaxWidth())
            Glass(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    RegionChip(stringResource(R.string.region_spain)) { camera = CameraRequest(MapRegion.PENINSULA, ++cameraToken) }
                    RegionChip(stringResource(R.string.region_balearic)) { camera = CameraRequest(MapRegion.BALEARES, ++cameraToken) }
                    RegionChip(stringResource(R.string.region_canary)) { camera = CameraRequest(MapRegion.CANARIAS, ++cameraToken) }
                }
            }
        }

        // Zona inferior: sobre la barra de radar y la navegación (no tapa ubicación ni radar).
        val sel = state.mapSelectedId?.let { Communities.byId(it) }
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
            AnimatedVisibility(showHint && !showOffline && sel == null && snap != null, enter = fadeIn(), exit = fadeOut()) {
                Notice(Icons.Filled.TouchApp, stringResource(R.string.welcome_title), stringResource(R.string.map_hint), onDismiss = onDismissHint)
            }
            AnimatedVisibility(
                sel != null, enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it },
            ) {
                // Se conserva el último valor para que la animación de salida no pierda el contenido.
                val last = remember { mutableStateOf(sel) }
                if (sel != null) last.value = sel
                last.value?.let { c ->
                    val row = remember(snap, c.id) { AlertsLogic.rows(snap, emptySet()).firstOrNull { it.community.id == c.id } }
                    CommunitySheet(c.name, row, onClose = { onSelect(null) }, onDetails = { onOpenDetails(c.id) })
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

@Composable
private fun RowScope.LayerChip(label: String, icon: ImageVector, selected: Boolean, onChange: (Boolean) -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(50)).background(bg)
            .clickable { onChange(!selected) }.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = fg)
        Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RowScope.RegionChip(label: String, onClick: () -> Unit) {
    Row(
        Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(50)).clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Hoja inferior pequeña y arrastrable: arriba = ampliar, abajo = reducir / cerrar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommunitySheet(name: String, row: CommunityRow?, onClose: () -> Unit, onDetails: () -> Unit) {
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
                if (worst != null && sc != null) IconDisc(worst.type.icon(), sc.container, sc.onContainer, size = 36.dp)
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
                            Icon(it.icon(), null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(" ${it.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (expanded) Button(onDetails, Modifier.padding(end = 12.dp, top = 10.dp).fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.sheet_detail))
            }
        }
    }
}
