package com.meteoalert.miapp.map

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.meteoalert.miapp.ui.theme.LocalDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

/**
 * Mapa propio de la pestaña Previsión: mismas teselas y contornos de comunidades que el mapa principal,
 * con un chip (icono + temperatura) por comunidad. [selectedId] = comunidad resaltada y encuadrada (null = toda España).
 */
@Composable
fun ForecastMap(
    chips: List<ForecastChip>, selectedId: String?, onCommunity: (String?) -> Unit, modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val dark = LocalDarkTheme.current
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
        }
    }
    val communities = remember { CommunitiesOverlay() }
    val chipsOverlay = remember { ForecastChipsOverlay() }
    DisposableEffect(map) {
        map.overlays.add(communities); map.overlays.add(chipsOverlay)
        map.onResume()
        onDispose { map.onPause(); map.onDetach() }
    }
    LaunchedEffect(dark) { map.setTileSource(if (dark) CARTO_DARK else CARTO_LIGHT) }

    var shapes by remember { mutableStateOf(CommunityShapesLoader.cached()) }
    LaunchedEffect(Unit) { shapes = shapes ?: withContext(Dispatchers.IO) { CommunityShapesLoader.load(ctx) } }

    val onCommunityNow by rememberUpdatedState(onCommunity)
    communities.shapes = shapes.orEmpty()
    communities.selectedId = selectedId?.let { com.meteoalert.miapp.data.ForecastPoints.communityOf(it) }
    communities.dark = dark
    communities.onTap = { id -> onCommunityNow(id) }
    chipsOverlay.selectedId = selectedId
    chipsOverlay.forceGroup = selectedId?.let { com.meteoalert.miapp.data.ForecastPoints.communityOf(it) }
    chipsOverlay.dark = dark
    chipsOverlay.onTap = { id -> onCommunityNow(id) }

    // Los chips se colocan con el ancla dentro del contorno de su comunidad.
    val anchored = remember(chips, shapes) {
        chips.map { ch ->
            val sh = shapes?.firstOrNull { it.id == ch.id }
            if (sh == null || sh.contains(ch.lat, ch.lon)) ch else ch.copy(lat = sh.bounds.centerLat, lon = sh.bounds.centerLon)
        }
    }
    chipsOverlay.chips = anchored
    LaunchedEffect(anchored, selectedId, shapes, dark) { map.invalidate() }

    val spain = remember { GeoBounds(SPAIN_VIEW.latNorth, SPAIN_VIEW.lonEast, SPAIN_VIEW.latSouth, SPAIN_VIEW.lonWest) }
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    LaunchedEffect(selectedId, shapes, map.width, map.height) {
        if (map.width == 0 || map.height == 0) return@LaunchedEffect
        val prov = selectedId?.let { com.meteoalert.miapp.data.Provinces.byId(it) }
        if (prov != null) { map.controller.animateTo(GeoPoint(prov.lat, prov.lon), 8.5, 600L); return@LaunchedEffect }
        val sh = selectedId?.let { id -> shapes?.firstOrNull { it.id == id } }
        val b = sh?.bounds ?: spain
        val fit = CameraMath.fit(
            b, map.width, map.height, 0f, 0f, 16f * density,
            org.osmdroid.util.TileSystem.getTileSize().toDouble(), MIN_ZOOM, if (sh != null) COMMUNITY_MAX_ZOOM else MAX_ZOOM,
        )
        map.controller.animateTo(GeoPoint(fit.lat, fit.lon), fit.zoom, 600L)
    }

    AndroidView(factory = { map }, modifier = modifier.fillMaxSize())
}
