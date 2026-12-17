package com.meteoalert.miapp.map

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.DpSize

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import com.meteoalert.miapp.R
import com.meteoalert.miapp.data.Severity
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.util.SimpleInvalidationHandler
import org.osmdroid.util.BoundingBox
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

// CARTO exige ya API key (devuelve teselas con marca de agua); Esri Canvas gris es sobrio y sin clave.
/** Tiempo (ms) que se muestra cada fotograma del radar. 700 ms x 1,6 = 1120 ms (60 % más lento). Cambiar aquí para ajustar. */
const val RADAR_FRAME_MS = 1120L

internal const val ATTRIBUTION = "Tiles © Esri — Esri, HERE, Garmin, © OpenStreetMap contributors"
internal class EsriGray(style: String) : OnlineTileSourceBase(
    "Esri_$style", 0, 16, 256, ".png", arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/$style/MapServer/tile/"), ATTRIBUTION,
) {
    override fun getTileURLString(i: Long) =
        "${baseUrl}${MapTileIndex.getZoom(i)}/${MapTileIndex.getY(i)}/${MapTileIndex.getX(i)}"
}
internal val CARTO_LIGHT by lazy { EsriGray("World_Light_Gray_Base") }
internal val CARTO_DARK by lazy { EsriGray("World_Dark_Gray_Base") }

/** España peninsular + Baleares + Canarias, y límite de desplazamiento. */
/** Canarias queda accesible desplazando el mapa (dentro de SCROLL_LIMIT). */
internal val SPAIN_VIEW = BoundingBox(44.0, 4.8, 35.6, -9.8)
internal val SCROLL_LIMIT = BoundingBox(58.0, 12.0, 22.0, -24.0)
internal const val MIN_ZOOM = 4.0
internal const val MAX_ZOOM = 13.0
/** Por encima de este zoom el radar (tiles nativos hasta z7) se ve demasiado borroso: se oculta. */
private const val RADAR_MAX_VISIBLE_ZOOM = 9.5
/** Zoom máximo al encuadrar una comunidad (Ceuta/Melilla son diminutas). */
internal const val COMMUNITY_MAX_ZOOM = 9.0

/**
 * Dibuja marcadores circulares con etiqueta en un único overlay (un solo draw, sin asignaciones por dot).
 * Tamaños en dp. [minSepDp]>0 activa declutter por distancia en pantalla: se pintan por orden de prioridad
 * y se omiten los que quedan a menos de esa separación de uno ya pintado o de un punto de [avoid].
 */
private class DotsOverlay(private val minSepDp: Float = 0f) : Overlay(), PointAvoider {
    class Dot(val lat: Double, val lon: Double, val color: Int, val label: String, val radiusDp: Float, val tag: String? = null, val pin: Boolean = false)

    var dots: List<Dot> = emptyList()
    var onTap: ((String) -> Unit)? = null
    var avoid: PointAvoider? = null
    override val avoidX: FloatArray get() = drawnX
    override val avoidY: FloatArray get() = drawnY
    override val avoidN: Int get() = drawnN
    private var drawnX = FloatArray(0)
    private var drawnY = FloatArray(0)
    private var drawnN = 0

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFFFFFFFF.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt(); textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val pt = android.graphics.Point()
    private val gp = GeoPoint(0.0, 0.0)
    private val path = android.graphics.Path()
    private val rect = android.graphics.RectF()

    private fun near(xs: FloatArray, ys: FloatArray, n: Int, x: Float, y: Float, sep: Float): Boolean {
        for (i in 0 until n) { val dx = xs[i] - x; val dy = ys[i] - y; if (dx * dx + dy * dy < sep * sep) return true }
        return false
    }

    override fun draw(c: Canvas, map: MapView, shadow: Boolean) {
        if (shadow) return
        val dens = map.resources.displayMetrics.density
        stroke.strokeWidth = 1.5f * dens
        val proj = map.projection
        val bb = map.boundingBox.increaseByScale(1.2f)
        if (drawnX.size < dots.size) { drawnX = FloatArray(dots.size); drawnY = FloatArray(dots.size) }
        drawnN = 0
        val sep = minSepDp * dens
        val av = avoid
        for (d in dots) {
            if (d.lat > bb.latNorth || d.lat < bb.latSouth || d.lon > bb.lonEast || d.lon < bb.lonWest) continue
            gp.setCoords(d.lat, d.lon)
            proj.toPixels(gp, pt)
            val x = pt.x.toFloat()
            val y = pt.y.toFloat()
            if (sep > 0f && (near(drawnX, drawnY, drawnN, x, y, sep) ||
                    (av != null && near(av.avoidX, av.avoidY, av.avoidN, x, y, sep)))
            ) continue
            drawnX[drawnN] = x; drawnY[drawnN] = y; drawnN++
            val r = d.radiusDp * dens
            fill.color = d.color
            if (d.pin) {
                // Pin limpio: cabeza circular + punta hacia la coordenada.
                val cy = y - r * 1.5f
                path.rewind()
                path.moveTo(x, y)
                path.lineTo(x - r * 0.8f, cy + r * 0.6f)
                path.lineTo(x + r * 0.8f, cy + r * 0.6f)
                path.close()
                c.drawPath(path, fill)
                c.drawCircle(x, cy, r, fill)
                c.drawCircle(x, cy, r, stroke)
                text.color = if (d.color == 0xFFFBC02D.toInt()) 0xFF3E2F00.toInt() else 0xFFFFFFFF.toInt()
                text.textSize = r * 1.1f
                c.drawText(d.label, x, cy + text.textSize * 0.35f, text)
            } else if (d.label.isEmpty()) {
                c.drawCircle(x, y, r, fill)
                c.drawCircle(x, y, r, stroke)
            } else {
                // Etiqueta tipo píldora con color suave de la escala.
                text.textSize = r * 1.05f
                text.color = 0xFF1B1B1F.toInt()
                val w = text.measureText(d.label) / 2 + r * 0.55f
                val h = r * 0.85f
                rect.set(x - w, y - h, x + w, y + h)
                fill.color = (d.color and 0x00FFFFFF) or 0xE6000000.toInt()
                c.drawRoundRect(rect, h, h, fill)
                c.drawRoundRect(rect, h, h, stroke)
                c.drawText(d.label, x, y + text.textSize * 0.35f, text)
            }
        }
    }

    override fun onSingleTapConfirmed(e: MotionEvent, map: MapView): Boolean {
        val cb = onTap ?: return false
        val dens = map.resources.displayMetrics.density
        val proj = map.projection
        // El último dibujado queda encima: tiene prioridad al tocar.
        val hit = dots.filter { it.tag != null }.lastOrNull {
            proj.toPixels(GeoPoint(it.lat, it.lon), pt)
            val dx = pt.x - e.x
            val dy = pt.y - (if (it.pin) it.radiusDp * 1.5f * dens else 0f) - e.y
            val r = (it.radiusDp + 10) * dens
            dx * dx + dy * dy <= r * r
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
 * @param temps marcadores de temperatura (capa opcional con [showTemps]); con zoom bajo se muestran menos
 * @param alerts alertas por comunidad; [onAlertClick] recibe el id. Tienen prioridad: las temperaturas no las tapan
 * @param showRadar radar RainViewer animado (tiles nativos hasta z7; se reescala hasta z9.5 y se oculta más allá)
 * Ubicación: el botón pide ACCESS_COARSE_LOCATION en contexto al pulsarlo.
 * @param bottomInset alto reservado abajo por otros elementos (no usado por el mapa, sí por la barra de radar)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherMap(
    modifier: Modifier = Modifier,
    temps: List<TempMarker> = emptyList(),
    alerts: List<CommunityAlert> = emptyList(),
    showTemps: Boolean = true,
    showAlerts: Boolean = true,
    showRadar: Boolean = true,
    onAlertClick: (CommunityAlert) -> Unit = {},
    /** Alertas por tipo con icono (sustituyen al pin «!» de severidad máxima; vacío = pines antiguos). */
    mapAlerts: List<MapAlert> = emptyList(),
    /** Avisos por provincia de la comunidad seleccionada (grupos «PROV:…»): sustituyen al pin de la comunidad. */
    provinceAlerts: List<MapAlert> = emptyList(),
    /** Tipos ocultos (claves normalizadas de [AlertIcons.normalize]). */
    hiddenAlertTypes: Set<String> = emptySet(),
    /** Espacio reservado arriba (barra de estado + controles) para el botón de ubicación. */
    topInset: androidx.compose.ui.unit.Dp = 0.dp,
    /** Espacio reservado abajo (barra de navegación flotante): la barra de radar se coloca encima. */
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    cameraRequest: CameraRequest? = null,
    /** Capa de comunidades (relleno por severidad + contorno). Tocar dentro de una comunidad la selecciona. */
    showCommunities: Boolean = true,
    /** Comunidad seleccionada (control externo); null = vista general. Cambiarla encuadra la cámara con animación. */
    selectedCommunityId: String? = null,
    /** Severidad máxima por comunidad (null/ausente = sin aviso). Si está vacío se deduce de [alerts]. */
    severityByCommunity: Map<String, Severity?> = emptyMap(),
    /** Toque dentro de una comunidad (id) o fuera de todas (null). El llamador decide si actualiza [selectedCommunityId]. */
    onCommunitySelected: (String?) -> Unit = {},
    /** Geometrías ya cargadas; null = el mapa las carga una vez en segundo plano desde assets/ccaa.geojson. */
    communityShapes: List<CommunityShape>? = null,
    /** Alto (dp desde el borde superior del mapa) ocupado por controles: el encuadre deja libre la vista bajo ellos. */
    topControlsHeight: androidx.compose.ui.unit.Dp = 0.dp,
    /** Alto (dp) extra tapado abajo (p. ej. hoja de comunidad) al encuadrar una comunidad. */
    extraBottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    /** Alto total (dp) que ocupa la barra de radar, para que otros elementos se apilen encima. */
    onBarHeight: (androidx.compose.ui.unit.Dp) -> Unit = {},
    /** Ms por fotograma del radar (ver [RADAR_FRAME_MS]). */
    radarFrameMs: Long = RADAR_FRAME_MS,
    /** Previsión de lluvia (+1..+3 h) que se añade tras el radar real en la línea de tiempo; null = solo radar. */
    forecast: ForecastGrid? = null,
) {
    val ctx = LocalContext.current
    var zoom by remember { mutableStateOf(5.0) }
    val dark = com.meteoalert.miapp.ui.theme.LocalDarkTheme.current
    val map = remember {
        Configuration.getInstance().userAgentValue = ctx.packageName
        MapView(ctx).apply {
            setTileSource(if (dark) CARTO_DARK else CARTO_LIGHT)
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            minZoomLevel = MIN_ZOOM
            maxZoomLevel = MAX_ZOOM
            setScrollableAreaLimitDouble(SCROLL_LIMIT)
            zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(5.0)
            controller.setCenter(GeoPoint(36.0, -6.0))
            addMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?) = false
                override fun onZoom(event: ZoomEvent?): Boolean { zoom = zoomLevelDouble; return false }
            })
        }
    }
    val communitiesOverlay = remember { CommunitiesOverlay() }
    val glyphOverlay = remember { AlertGlyphsOverlay() }
    val alertOverlay = remember { DotsOverlay() }
    val tempOverlay = remember { DotsOverlay(minSepDp = 34f).also { it.avoid = alertOverlay } }
    val meOverlay = remember { DotsOverlay() }
    val forecastOverlay = remember { ForecastOverlay() }

    DisposableEffect(map) {
        // Alertas antes que temperaturas: las temperaturas evitan los puntos de alerta ya pintados.
        map.overlays.add(0, forecastOverlay); map.overlays.add(communitiesOverlay); map.overlays.add(glyphOverlay); map.overlays.add(alertOverlay); map.overlays.add(tempOverlay); map.overlays.add(meOverlay)
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }

    LaunchedEffect(dark) { map.setTileSource(if (dark) CARTO_DARK else CARTO_LIGHT) }

    // Comunidades: carga única en segundo plano (caché de proceso), sin tocar el hilo principal.
    var shapes by remember { mutableStateOf(communityShapes ?: CommunityShapesLoader.cached()) }
    LaunchedEffect(communityShapes) {
        shapes = communityShapes ?: CommunityShapesLoader.cached()
            ?: withContext(Dispatchers.IO) { CommunityShapesLoader.load(ctx) }
    }
    val sevMap = remember(severityByCommunity, alerts) {
        if (severityByCommunity.isNotEmpty()) severityByCommunity else alerts.associate { it.id to it.severity }
    }
    val onCommunitySelectedNow by rememberUpdatedState(onCommunitySelected)
    var userTouched by remember { mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val topControlsPx = with(density) { topControlsHeight.toPx() }
    var barPx by remember { mutableStateOf(0f) }
    val topNow by rememberUpdatedState(topControlsPx)
    val bottomNow by rememberUpdatedState(barPx + with(density) { bottomInset.toPx() })
    val extraNow by rememberUpdatedState(with(density) { extraBottomInset.toPx() })

    /** Encuadra [b] dejando libre lo tapado por controles; [extra] suma píxeles tapados abajo. */
    fun frame(b: GeoBounds, animate: Boolean, extra: Float, maxZoom: Double) {
        if (map.width == 0 || map.height == 0) return
        val fit = CameraMath.fit(
            b, map.width, map.height, topNow, bottomNow + extra, 16f * density.density,
            org.osmdroid.util.TileSystem.getTileSize().toDouble(), MIN_ZOOM, maxZoom,
        )
        val p = GeoPoint(fit.lat, fit.lon)
        if (animate) map.controller.animateTo(p, fit.zoom, 700L) else { map.controller.setZoom(fit.zoom); map.controller.setCenter(p) }
    }
    val spainBounds = remember { GeoBounds(SPAIN_VIEW.latNorth, SPAIN_VIEW.lonEast, SPAIN_VIEW.latSouth, SPAIN_VIEW.lonWest) }

    // Encuadre inicial (sin animación) hasta que el usuario toque el mapa; se repite si cambia la altura de los controles.
    LaunchedEffect(topControlsPx, barPx, map.width, map.height) {
        if (!userTouched && map.width > 0) frame(spainBounds, false, 0f, MAX_ZOOM)
    }

    communitiesOverlay.shapes = if (showCommunities) shapes.orEmpty() else emptyList()
    communitiesOverlay.severity = sevMap
    communitiesOverlay.selectedId = selectedCommunityId
    communitiesOverlay.dark = dark
    communitiesOverlay.onTap = { id -> onCommunitySelectedNow(id) }
    communitiesOverlay.onUserTouch = { userTouched = true }
    LaunchedEffect(shapes, sevMap, selectedCommunityId, showCommunities, dark) { map.invalidate() }

    // Iconos de alerta por tipo: agrupación y anclas (punto de la comunidad que cae dentro de su contorno).
    val useGlyphs = mapAlerts.isNotEmpty()
    // Marinos siempre en el mar: sin lat/lon (o en tierra) se usa el punto de CoastalFallback de su comunidad.
    val resolvedAlerts = remember(mapAlerts, shapes) { MarineAlerts.resolve(mapAlerts, shapes) }
    val alertsNow by rememberUpdatedState(alerts)
    val onAlertClickNow by rememberUpdatedState(onAlertClick)
    LaunchedEffect(resolvedAlerts, provinceAlerts, hiddenAlertTypes, showAlerts, selectedCommunityId, shapes, topControlsPx, barPx, bottomInset) {
        val (land0, sea) = AlertGrouping.split(resolvedAlerts, hiddenAlertTypes)
        val prov = AlertGrouping.group(provinceAlerts, hiddenAlertTypes)
        // Con una comunidad seleccionada se ven sus provincias en lugar de su pin único (el mapa general no se satura).
        val land = if (prov.isEmpty()) land0 else land0.filter { it.communityId != selectedCommunityId } + prov
        glyphOverlay.groups = if (showAlerts) land else emptyList()
        glyphOverlay.marine = if (showAlerts) sea else emptyList()
        glyphOverlay.anchors = com.meteoalert.miapp.data.Provinces.all.associate { "PROV:" + it.id to (it.lat to it.lon) } + com.meteoalert.miapp.data.Communities.all.associate { c ->
            val sh = shapes?.firstOrNull { it.id == c.id }
            val p = if (sh == null || sh.contains(c.lat, c.lon)) c.lat to c.lon else sh.bounds.centerLat to sh.bounds.centerLon
            c.id to p
        }
        glyphOverlay.selectedId = selectedCommunityId
        glyphOverlay.topSafePx = topNow
        glyphOverlay.bottomSafePx = bottomNow
        glyphOverlay.onTap = { id ->
            val a = alertsNow.firstOrNull { it.id == id }
            if (id.startsWith("PROV:")) Unit else if (a != null) onAlertClickNow(a) else onCommunitySelectedNow(id)
        }
        tempOverlay.avoid = if (useGlyphs) glyphOverlay else alertOverlay
        map.invalidate()
    }

    // Cámara: seguir la selección (externa o por toque). Al deseleccionar vuelve a la vista general.
    var lastSelected by remember { mutableStateOf<String?>(null) }
    val selectedSea = remember(resolvedAlerts, hiddenAlertTypes, showAlerts, selectedCommunityId) {
        if (!showAlerts || selectedCommunityId == null) emptyList()
        else AlertGrouping.split(resolvedAlerts.filter { it.communityId == selectedCommunityId }, hiddenAlertTypes).second.map { it.lat!! to it.lon!! }
    }
    LaunchedEffect(selectedCommunityId, shapes, selectedSea) {
        val id = selectedCommunityId
        val sh = id?.let { i -> shapes?.firstOrNull { it.id == i } }
        if (id != null && sh != null) {
            userTouched = true
            // El encuadre incluye los puntos de mar de la comunidad (con un margen), para no perder los avisos marinos.
            frame(sh.bounds.including(selectedSea, 0.25), true, extraNow, COMMUNITY_MAX_ZOOM)
        } else if (id == null && lastSelected != null) {
            frame(spainBounds, true, 0f, MAX_ZOOM)
        }
        lastSelected = id
    }

    // Capas de puntos: se recalculan solo cuando cambian los datos.
    LaunchedEffect(temps, showTemps) {
        // Prioridad: temperaturas más extremas primero.
        tempOverlay.dots = if (showTemps) temps.sortedByDescending { Math.abs(it.celsius - 15) }.map {
            DotsOverlay.Dot(it.lat, it.lon, TempScale.color(it.celsius), "${Math.round(it.celsius)}°", 10f)
        } else emptyList()
        map.invalidate()
    }
    LaunchedEffect(alerts, showAlerts, useGlyphs) {
        val byId = alerts.associateBy { it.id }
        // Se pintan de menor a mayor severidad: la roja queda encima.
        alertOverlay.dots = if (showAlerts && !useGlyphs) alerts.sortedBy { it.severity.ordinal }.map {
            DotsOverlay.Dot(it.lat, it.lon, severityColor(it.severity), "!", 9f, it.id, pin = true)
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
    val radarVisible = showRadar && zoom <= RADAR_MAX_VISIBLE_ZOOM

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
    // Línea de tiempo unificada: radar real (pasado) + previsión (+1..+3 h).
    val timeline = remember(frames, forecast) {
        frames?.let { ix -> Timeline.build(ix.frames.map { it.time * 1000 }, forecast, ix.frames.indexOfFirst { it.nowcast }.let { if (it < 0) ix.frames.size else it }) }
    }
    val lastIdx = ((timeline?.frames?.size ?: 1) - 1).coerceAtLeast(0)
    val idxC = idx.coerceIn(0, lastIdx)
    val curFrame = timeline?.frames?.getOrNull(idxC)
    LaunchedEffect(forecast) {
        val g = forecast
        val r = if (g == null) emptyMap() else withContext(Dispatchers.Default) {
            (1..g.hours.coerceAtMost(3)).mapNotNull { h -> ForecastRaster.render(g, h)?.let { h to it } }.toMap()
        }
        forecastOverlay.setRasters(r)
        map.invalidate()
    }
    LaunchedEffect(curFrame, opacity) {
        forecastOverlay.hour = if (curFrame?.forecast == true) curFrame.hour else 0
        forecastOverlay.opacity = opacity.coerceAtLeast(0.5f)
        map.invalidate()
    }
    LaunchedEffect(playing, timeline, radarVisible, radarFrameMs) {
        val n = timeline?.frames?.size ?: 0
        while (playing && (radarVisible || timeline?.hasForecast == true) && n > 1) {
            delay(radarFrameMs)
            idx = (idx + 1) % n
        }
    }
    LaunchedEffect(frames, idx, opacity, radarVisible) {
        val f = frames
        if (f == null || !radarVisible) {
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
            // Los 2 fotogramas siguientes se mantienen activos y transparentes: así sus teselas ya están cargadas al llegar
            // (sin huecos al reproducir) y se piden de forma escalonada, no las 13 a la vez (RainViewer responde 429).
            val isCur = fr.path == cur?.path
            val ahead = idx + 1 until minOf(idx + 3, f.frames.size)
            val preload = !isCur && f.frames.indexOf(fr) in ahead
            ov.isEnabled = isCur || preload
            if (ov.isEnabled) ov.setColorFilter(
                android.graphics.PorterDuffColorFilter(
                    (((if (isCur) opacity else 0f) * 255).toInt() shl 24) or 0xFFFFFF, android.graphics.PorterDuff.Mode.DST_IN,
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

        // Controles "glass": superficie redondeada semitransparente con el color del tema.
        val glass = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        var opacityOpen by remember { mutableStateOf(false) }
        val barH = if (showRadar) (if (opacityOpen) 88.dp else 48.dp) else 0.dp
        LaunchedEffect(barH) { onBarHeight(if (showRadar) barH + 16.dp else 0.dp); barPx = if (showRadar) (barH + 16.dp).value * density.density else 0f }
        LaunchedEffect(cameraRequest) {
            cameraRequest?.let { r ->
                userTouched = true
                frame(GeoBounds(r.region.north, r.region.east, r.region.south, r.region.west), true, 0f, MAX_ZOOM)
            }
        }
        Surface(
            onClick = {
                val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                    ctx, Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (granted) goToMe(ctx, map, meOverlay) else launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = topInset).size(48.dp),
            shape = CircleShape, color = glass, shadowElevation = 4.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.MyLocation, contentDescription = stringResource(R.string.my_location), tint = MaterialTheme.colorScheme.primary)
            }
        }

        Text(
            ATTRIBUTION, fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = bottomInset + barH + 20.dp),
        )

        if (showRadar) {
            Surface(
                Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 8.dp).fillMaxWidth()
                    .animateContentSize(),
                shape = RoundedCornerShape(22.dp), color = glass, contentColor = MaterialTheme.colorScheme.onSurface, shadowElevation = 4.dp,
            ) {
                val f = frames
                if (f == null) {
                    Box(Modifier.height(48.dp), contentAlignment = Alignment.CenterStart) {
                        Text(stringResource(if (failed) R.string.radar_unavailable else R.string.radar_loading), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    val tl = timeline ?: Timeline.build(emptyList(), null)
                    val cur = f.frames.getOrNull(idxC)
                    val isFc = curFrame?.forecast == true
                    val t = curFrame?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.timeMs)) }
                    val opacityDesc = stringResource(R.string.radar_opacity_desc)
                    val thin = remember { MutableInteractionSource() }
                    val col = MaterialTheme.colorScheme.primary
                    Column {
                        Row(Modifier.height(48.dp).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).clickable { playing = !playing },
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(Modifier.size(16.dp)) {
                                    if (playing) {
                                        val w = size.width * 0.3f
                                        drawRoundRect(col, Offset(size.width * 0.1f, 0f), Size(w, size.height), CornerRadius(2f))
                                        drawRoundRect(col, Offset(size.width * 0.6f, 0f), Size(w, size.height), CornerRadius(2f))
                                    } else {
                                        val p = Path().apply {
                                            moveTo(size.width * 0.1f, 0f); lineTo(size.width, size.height / 2); lineTo(size.width * 0.1f, size.height); close()
                                        }
                                        drawPath(p, col)
                                    }
                                }
                            }
                            Text(
                                if (isFc || radarVisible) t.orEmpty() + if (cur?.nowcast == true) "*" else "" else stringResource(R.string.radar_zoom_out),
                                style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 6.dp, end = if (isFc) 4.dp else 6.dp),
                            )
                            if (isFc) {
                                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer) {
                                    Text(stringResource(R.string.radar_forecast), fontSize = 10.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                            }
                            val nowLabel = stringResource(R.string.radar_now)
                            val tickCol = MaterialTheme.colorScheme.onSurface
                            Box(Modifier.weight(1f).height(48.dp)) {
                                Slider(
                                    value = idxC.toFloat(),
                                    onValueChange = { playing = false; idx = Math.round(it) },
                                    valueRange = 0f..lastIdx.coerceAtLeast(1).toFloat(),
                                    modifier = Modifier.fillMaxWidth().height(32.dp).align(Alignment.Center),
                                    thumb = { SliderDefaults.Thumb(thin, thumbSize = DpSize(14.dp, 14.dp)) },
                                    track = { st -> SliderDefaults.Track(st, Modifier.height(4.dp), thumbTrackGapSize = 0.dp, trackInsideCornerSize = 0.dp, drawStopIndicator = null) },
                                )
                                if (tl.hasForecast && lastIdx > 0) {
                                    // Muesca «Ahora» entre el tramo real y el de previsión (la pista va de 7 dp a W-7 dp).
                                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                                        val x = 7.dp + (maxWidth - 14.dp) * (tl.nowIndex.toFloat() / lastIdx)
                                        Canvas(Modifier.fillMaxSize()) {
                                            val px = x.toPx()
                                            drawLine(tickCol.copy(alpha = 0.8f), Offset(px, size.height * 0.5f - 8.dp.toPx()), Offset(px, size.height * 0.5f + 8.dp.toPx()), 1.5.dp.toPx())
                                        }
                                        Text(nowLabel, fontSize = 8.sp, color = tickCol.copy(alpha = 0.8f), modifier = Modifier.offset(x = x - 12.dp, y = 1.dp).width(24.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1)
                                    }
                                }
                            }
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).clickable { opacityOpen = !opacityOpen }
                                    .semantics { contentDescription = opacityDesc },
                                contentAlignment = Alignment.Center,
                            ) { Text(if (opacityOpen) "▾" else "◐", fontSize = 18.sp) }
                        }
                        if (opacityOpen) {
                            Row(Modifier.height(40.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.radar_opacity, (opacity * 100).toInt()), style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = opacity, onValueChange = { opacity = it }, valueRange = 0.2f..1f,
                                    modifier = Modifier.weight(1f).height(28.dp).padding(start = 8.dp),
                                    thumb = { SliderDefaults.Thumb(thin, thumbSize = DpSize(14.dp, 14.dp)) },
                                    track = { st -> SliderDefaults.Track(st, Modifier.height(4.dp), thumbTrackGapSize = 0.dp, trackInsideCornerSize = 0.dp, drawStopIndicator = null) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun goToMe(ctx: Context, map: MapView, me: DotsOverlay) {
    val p = lastCoarse(ctx) ?: return
    me.dots = listOf(DotsOverlay.Dot(p.latitude, p.longitude, 0xFF1976D2.toInt(), "", 7f))
    map.controller.animateTo(p, 9.0, 800L)
    map.invalidate()
}
