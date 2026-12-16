package com.meteoalert.miapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

private fun Severity.color() = when (this) {
    Severity.YELLOW -> Color(0xFFF9A825)
    Severity.ORANGE -> Color(0xFFEF6C00)
    Severity.RED -> Color(0xFFC62828)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeteoApp(vm: MainViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(topBar = { TopAppBar(title = { Text("Meteoalert") }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OsmMap(s.lat, s.lon, onPick = vm::load, modifier = Modifier.weight(1f).fillMaxWidth())
            Column(Modifier.weight(1f).padding(12.dp)) {
                Text("Toca el mapa para elegir lugar", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                when {
                    s.loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    s.error -> Text("No se pudieron cargar los datos. Revisa la conexión.", color = MaterialTheme.colorScheme.error)
                    s.alerts.isEmpty() -> Text("✅ Sin alertas en las próximas 48 h", style = MaterialTheme.typography.titleMedium)
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(s.alerts) { AlertCard(it) }
                    }
                }
            }
        }
    }
}

@Composable
fun AlertCard(a: WeatherAlert) {
    Row(
        Modifier.fillMaxWidth()
            .background(a.severity.color().copy(alpha = 0.12f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(a.type.emoji, style = MaterialTheme.typography.headlineMedium)
        Column(Modifier.weight(1f)) {
            Text("${a.type.label} · ${a.severity.label}", style = MaterialTheme.typography.titleSmall, color = a.severity.color())
            Text(a.detail, style = MaterialTheme.typography.bodyMedium)
            Text(a.whenIso.replace('T', ' '), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun OsmMap(lat: Double, lon: Double, onPick: (Double, Double) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    remember { Configuration.getInstance().userAgentValue = ctx.packageName; true }
    val pick by rememberUpdatedState(onPick)
    AndroidView(
        modifier = modifier,
        factory = { c ->
            MapView(c).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(6.0)
                overlays.add(0, MapEventsOverlay(object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint): Boolean { pick(p.latitude, p.longitude); return true }
                    override fun longPressHelper(p: GeoPoint) = false
                }))
            }
        },
        update = { map ->
            val p = GeoPoint(lat, lon)
            map.overlays.removeAll { it is Marker }
            map.overlays.add(Marker(map).apply { position = p; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM) })
            map.controller.animateTo(p)
            map.invalidate()
        },
        onRelease = { it.onDetach() },
    )
}
