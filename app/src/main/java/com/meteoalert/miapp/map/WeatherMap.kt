package com.meteoalert.miapp.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.location.LocationManager
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.util.SimpleInvalidationHandler
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.TilesOverlay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private class RainTileSource(val host: String, val path: String) :
    OnlineTileSourceBase("RV$path", 0, RadarFrames.MAX_ZOOM, 256, ".png", arrayOf(host)) {
    override fun getTileURLString(i: Long) =
        RadarFrames.tileUrl(host, path, MapTileIndex.getZoom(i), MapTileIndex.getX(i), MapTileIndex.getY(i))
}

/** Dibuja marcadores circulares con etiqueta en un único overlay (sin parpadeo, un solo draw). */
private class DotsOverlay : Overlay() {
    class Dot(val lat: Double, val lon: Double, val color: Int, val label: String, val radius: Float, val tag: String? = null)

    var dots: List<Dot> = emptyList()
    var onTap: ((String) -> Unit)? = null
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFFFFFFFF.toInt(); strokeWidth = 3f }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt(); textAlign = Paint.Align.CENTER; textSize = 30f; isFakeBoldText = true }
    private val pt = android.graphics.Point()

    override fun draw(c: Canvas, map: MapView, shadow: Boolean) {
        if (shadow) return
        val proj = map.projection
        val bb = map.boundingBox.increaseByScale(1.2f)
        for (d in dots) {
            if (d.lat > bb.latNorth || d.lat < bb.latSouth || d.lon > bb.lonEast || d.lon < bb.lonWest) continue
            proj.toPixels(GeoPoint(d.lat, d.lon), pt)
            fill.color = d.color
            c.drawCircle(pt.x.toFloat(), pt.y.toFloat(), d.radius, fill)
            c.drawCircle(pt.x.toFloat(), pt.y.toFloat(), d.radius, stroke)
            if (d.label.isNotEmpty()) c.drawText(d.label, pt.x.toFloat(), pt.y + 10f, text)
        }
    }

    override fun onSingleTapConfirmed(e: MotionEvent, map: MapView): Boolean {
        val cb = onTap ?: return false
        val proj = map.projection
        val hit = dots.filter { it.tag != null }.firstOrNull {
            proj.toPixels(GeoPoint(it.lat, it.lon), pt)
            val dx = pt.x - e.x
            val dy = pt.y - e.y
            dx * dx + dy * dy <= (it.radius + 16) * (it.radius + 16)
        } ?: return false
        cb(hit.tag!!)
        return true
    }
}

@SuppressLint("MissingPermission")
private fun lastCoarse(ctx: Context): GeoPoint? {
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val l = lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time } ?: return null
    return GeoPoint(l.latitude, l.longitude)
}

/**
 * Mapa meteorológico reutilizable (osmdroid).
 * @param temps marcadores de temperatura (capa opcional con [showTemps])
 * @param alerts alertas por comunidad; [onAlertClick] recibe el id
 * @param showRadar radar RainViewer animado (zoom nativo máx. 7; se reescala al acercar)
 * Ubicación: el botón pide ACCESS_COARSE_LOCATION en contexto al pulsarlo.
 */
@Composable
fun WeatherMap(
    modifier: Modifier = Modifier,
    temps: List<TempMarker> = emptyList(),
    alerts: List<CommunityAlert> = emptyList(),
    showTemps: Boolean = true,
    showAlerts: Boolean = true,
    showRadar: Boolean = true,
    initialCenter: GeoPoint = GeoPoint(40.2, -3.7),
    initialZoom: Double = 6.0,
    onAlertClick: (CommunityAlert) -> Unit = {},
) {
    val ctx = LocalContext.current
    val map = remember {
        Configuration.getInstance().userAgentValue = ctx.packageName
        MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            controller.setZoom(initialZoom)
            controller.setCenter(initialCenter)
        }
    }
    val tempOverlay = remember { DotsOverlay() }
    val alertOverlay = remember { DotsOverlay() }
    val meOverlay = remember { DotsOverlay() }

    DisposableEffect(map) {
        map.overlays.add(tempOverlay); map.overlays.add(alertOverlay); map.overlays.add(meOverlay)
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }

    // Capas de puntos: se recalculan solo cuando cambian los datos.
    LaunchedEffect(temps, showTemps) {
        tempOverlay.dots = if (showTemps) temps.map {
            DotsOverlay.Dot(it.lat, it.lon, TempScale.color(it.celsius), "${Math.round(it.celsius)}°", 30f)
        } else emptyList()
        map.invalidate()
    }
    LaunchedEffect(alerts, showAlerts) {
        val byId = alerts.associateBy { it.id }
        alertOverlay.dots = if (showAlerts) alerts.map {
            DotsOverlay.Dot(it.lat, it.lon, severityColor(it.severity), "!", 26f, it.id)
        } else emptyList()
        alertOverlay.onTap = { id -> byId[id]?.let(onAlertClick) }
        map.invalidate()
    }

    // Radar
    var frames by remember { mutableStateOf<RadarIndex?>(null) }
    var failed by remember { mutableStateOf(false) }
    var idx by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    var opacity by remember { mutableFloatStateOf(0.7f) }
    val overlays = remember { mutableMapOf<String, TilesOverlay>() }

    LaunchedEffect(showRadar) {
        if (!showRadar) return@LaunchedEffect
        while (true) {
            val r = withContext(Dispatchers.IO) { RadarFrames.fetch() }
            if (r != null && r.frames.isNotEmpty()) {
                if (frames?.frames?.lastOrNull()?.path != r.frames.last().path) {
                    frames = r
                    idx = (r.frames.indexOfLast { !it.nowcast }).coerceAtLeast(0)
                }
                failed = false
            } else if (frames == null) failed = true
            delay(5 * 60_000L)
        }
    }
    LaunchedEffect(playing, frames, showRadar) {
        val n = frames?.frames?.size ?: 0
        while (playing && showRadar && n > 1) {
            delay(700)
            idx = (idx + 1) % n
        }
    }
    LaunchedEffect(frames, idx, opacity, showRadar) {
        val f = frames
        if (f == null || !showRadar) {
            overlays.values.forEach { it.isEnabled = false }
            map.invalidate(); return@LaunchedEffect
        }
        val cur = f.frames.getOrNull(idx)
        // Elimina frames caducados
        val valid = f.frames.map { it.path }.toSet()
        overlays.keys.filter { it !in valid }.forEach { map.overlays.remove(overlays.remove(it)) }
        for (fr in f.frames) {
            val ov = overlays.getOrPut(fr.path) {
                val provider = MapTileProviderBasic(ctx, RainTileSource(f.host, fr.path))
                provider.setTileRequestCompleteHandler(SimpleInvalidationHandler(map))
                TilesOverlay(provider, ctx).apply {
                    loadingBackgroundColor = 0
                    loadingLineColor = 0
                    isEnabled = false
                    map.overlays.add(0, this) // bajo los marcadores
                }
            }
            ov.isEnabled = fr.path == cur?.path
            if (ov.isEnabled) ov.setColorFilter(
                android.graphics.PorterDuffColorFilter(
                    ((opacity * 255).toInt() shl 24) or 0xFFFFFF, android.graphics.PorterDuff.Mode.DST_IN,
                ),
            )
        }
        map.invalidate()
    }

    // Ubicación
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) goToMe(ctx, map, meOverlay)
    }

    Box(modifier.fillMaxSize()) {
        AndroidView(factory = { map }, modifier = Modifier.fillMaxSize())

        FloatingActionButton(
            onClick = {
                val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                    ctx, Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (granted) goToMe(ctx, map, meOverlay) else launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
        ) { Text("Mi ubicación", modifier = Modifier.padding(horizontal = 12.dp)) }

        if (showRadar) {
            Card(Modifier.align(Alignment.BottomCenter).padding(12.dp)) {
                Column(Modifier.padding(12.dp)) {
                    val f = frames
                    if (f == null) {
                        Text(if (failed) "Radar no disponible" else "Cargando radar…")
                    } else {
                        val cur = f.frames.getOrNull(idx)
                        val t = cur?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.time * 1000)) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { playing = !playing }) { Text(if (playing) "⏸" else "▶") }
                            Text("Radar $t" + if (cur?.nowcast == true) " (previsión)" else "")
                        }
                        Slider(
                            value = idx.toFloat(),
                            onValueChange = { playing = false; idx = it.toInt() },
                            valueRange = 0f..(f.frames.size - 1).coerceAtLeast(1).toFloat(),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Opacidad")
                            Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.2f..1f)
                        }
                    }
                }
            }
        }
    }
}

private fun goToMe(ctx: Context, map: MapView, me: DotsOverlay) {
    val p = lastCoarse(ctx) ?: return
    me.dots = listOf(DotsOverlay.Dot(p.latitude, p.longitude, 0xFF1976D2.toInt(), "", 14f))
    map.controller.animateTo(p, 9.0, 800L)
    map.invalidate()
}
