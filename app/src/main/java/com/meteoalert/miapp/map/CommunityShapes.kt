package com.meteoalert.miapp.map

import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.min
import kotlin.math.sin

/** Caja geográfica (grados). Lógica pura, sin dependencias de Android. */
data class GeoBounds(val north: Double, val east: Double, val south: Double, val west: Double) {
    val centerLat get() = (north + south) / 2
    val centerLon get() = (east + west) / 2
    fun intersects(o: GeoBounds) = !(o.west > east || o.east < west || o.south > north || o.north < south)
    fun contains(lat: Double, lon: Double) = lat <= north && lat >= south && lon <= east && lon >= west

    /** Caja ampliada para incluir [pts] (lat, lon) con [margin] grados de aire alrededor de ellos. */
    fun including(pts: List<Pair<Double, Double>>, margin: Double = 0.0): GeoBounds {
        var n = north; var e = east; var s = south; var w = west
        for ((la, lo) in pts) { n = maxOf(n, la + margin); s = minOf(s, la - margin); e = maxOf(e, lo + margin); w = minOf(w, lo - margin) }
        return GeoBounds(n, e, s, w)
    }
}

/**
 * Geometría de una comunidad. [polygons]: cada polígono es una lista de anillos (el primero exterior, el resto huecos);
 * cada anillo es un array plano [lon0, lat0, lon1, lat1, ...].
 */
class CommunityShape(val id: String, val polygons: List<List<DoubleArray>>) {
    val bounds: GeoBounds = run {
        var n = -90.0; var s = 90.0; var e = -180.0; var w = 180.0
        for (p in polygons) for (r in p) {
            var i = 0
            while (i < r.size) {
                val lon = r[i]; val lat = r[i + 1]
                if (lat > n) n = lat; if (lat < s) s = lat; if (lon > e) e = lon; if (lon < w) w = lon
                i += 2
            }
        }
        GeoBounds(n, e, s, w)
    }

    val vertexCount: Int get() = polygons.sumOf { p -> p.sumOf { it.size / 2 } }

    /** Punto dentro de la comunidad (regla par-impar, respeta huecos). */
    fun contains(lat: Double, lon: Double): Boolean {
        if (!bounds.contains(lat, lon)) return false
        for (p in polygons) {
            var inside = false
            for (r in p) if (ringContains(r, lat, lon)) inside = !inside
            if (inside) return true
        }
        return false
    }

    private fun ringContains(r: DoubleArray, lat: Double, lon: Double): Boolean {
        var inside = false
        var j = r.size - 2
        var i = 0
        while (i < r.size) {
            val xi = r[i]; val yi = r[i + 1]; val xj = r[j]; val yj = r[j + 1]
            if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) inside = !inside
            j = i
            i += 2
        }
        return inside
    }
}

object CommunityShapes {
    /** Parsea un FeatureCollection GeoJSON (Polygon/MultiPolygon) con `properties.id`. Features sin id se ignoran. */
    fun parse(json: String): List<CommunityShape> {
        val feats = JSONObject(json).getJSONArray("features")
        val out = ArrayList<CommunityShape>(feats.length())
        for (k in 0 until feats.length()) {
            val f = feats.getJSONObject(k)
            val id = f.optJSONObject("properties")?.optString("id").orEmpty()
            if (id.isEmpty()) continue
            val g = f.getJSONObject("geometry")
            val c = g.getJSONArray("coordinates")
            val polys = if (g.getString("type") == "Polygon") listOf(c) else (0 until c.length()).map { c.getJSONArray(it) }
            val parsed = polys.map { poly ->
                (0 until poly.length()).map { ri ->
                    val ring = poly.getJSONArray(ri)
                    val a = DoubleArray(ring.length() * 2)
                    for (i in 0 until ring.length()) {
                        val pt = ring.getJSONArray(i)
                        a[2 * i] = pt.getDouble(0); a[2 * i + 1] = pt.getDouble(1)
                    }
                    a
                }
            }
            out += CommunityShape(id, parsed)
        }
        return out
    }

    /** Id de la comunidad que contiene el punto (null si mar/fuera). */
    fun hit(shapes: List<CommunityShape>, lat: Double, lon: Double): String? =
        shapes.firstOrNull { it.contains(lat, lon) }?.id
}

/** Resultado de encuadrar: centro y zoom. */
data class CameraFit(val lat: Double, val lon: Double, val zoom: Double)

/** Cálculo de encuadre Mercator descontando zonas tapadas por controles (arriba/abajo). */
object CameraMath {
    private fun mercY(lat: Double): Double {
        val s = sin(Math.toRadians(lat.coerceIn(-85.05, 85.05)))
        return 0.5 - ln((1 + s) / (1 - s)) / (4 * PI)
    }

    private fun latFromY(y: Double): Double = Math.toDegrees(atan(kotlin.math.sinh((0.5 - y) * 2 * PI)))

    /**
     * Encaja [b] en el área visible (viewW x viewH px) dejando [topPx]/[bottomPx] tapados y [marginPx] de aire.
     * [tileSize] = tamaño de tesela en px (zoom z => mundo = tileSize * 2^z px).
     */
    fun fit(
        b: GeoBounds, viewW: Int, viewH: Int, topPx: Float, bottomPx: Float, marginPx: Float,
        tileSize: Double, minZoom: Double, maxZoom: Double,
    ): CameraFit {
        val availW = (viewW - 2 * marginPx).coerceAtLeast(1f)
        val availH = (viewH - topPx - bottomPx - 2 * marginPx).coerceAtLeast(1f)
        val lonFrac = (b.east - b.west).coerceAtLeast(1e-6) / 360.0
        val yFrac = (mercY(b.south) - mercY(b.north)).coerceAtLeast(1e-6)
        val zx = log2(availW / (lonFrac * tileSize))
        val zy = log2(availH / (yFrac * tileSize))
        val z = min(zx, zy).coerceIn(minZoom, maxZoom)
        val world = tileSize * Math.pow(2.0, z)
        // Fila deseada del centro de la caja vs. centro de la pantalla.
        val desiredRow = topPx + (viewH - topPx - bottomPx) / 2.0
        val yCenter = (mercY(b.north) + mercY(b.south)) / 2 - (desiredRow - viewH / 2.0) / world
        return CameraFit(latFromY(yCenter), b.centerLon, z)
    }

    /** Comprobación auxiliar para tests: la caja cabe a ese zoom. */
    fun widthPx(b: GeoBounds, zoom: Double, tileSize: Double) = abs(b.east - b.west) / 360.0 * tileSize * Math.pow(2.0, zoom)
}

/** Carga única (caché de proceso) de assets/ccaa.geojson. Llamar fuera del hilo principal. */
object CommunityShapesLoader {
    @Volatile private var cache: List<CommunityShape>? = null
    fun cached(): List<CommunityShape>? = cache
    fun load(ctx: android.content.Context): List<CommunityShape> = cache ?: synchronized(this) {
        cache ?: CommunityShapes.parse(ctx.assets.open("ccaa.geojson").bufferedReader().use { it.readText() }).also { cache = it }
    }
}
