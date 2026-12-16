package com.meteoalert.miapp.map

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sinh

/** Precipitación prevista en un punto de la rejilla: mm/h para +1 h, +2 h, +3 h. */
data class ForecastCell(val lat: Double, val lon: Double, val mm: List<Double>)

/** Rejilla regular de previsión (separación [stepDeg] grados) con hora base [baseTimeMs] (UTC ms). */
data class ForecastGrid(val baseTimeMs: Long, val stepDeg: Double, val cells: List<ForecastCell>) {
    val hours: Int get() = cells.minOfOrNull { it.mm.size } ?: 0
}

/** Escala de color de la lluvia prevista (parecida a la del radar): azul claro, verde, amarillo, naranja, rojo. <0,1 mm/h = casi transparente. */
object PrecipScale {
    private val stops = listOf(
        0.1 to 0xFF7EC8F5.toInt(), 0.5 to 0xFF3FA9F5.toInt(), 1.0 to 0xFF43A047.toInt(), 2.5 to 0xFF9CCC3C.toInt(),
        5.0 to 0xFFFDD835.toInt(), 10.0 to 0xFFFB8C00.toInt(), 20.0 to 0xFFD32F2F.toInt(), 40.0 to 0xFF8E24AA.toInt(),
    )

    /** ARGB; alfa 0 por debajo de 0,05 mm/h y sube suave hasta ~0,72 (no tapa el mapa base). */
    fun color(mm: Double): Int {
        if (mm.isNaN() || mm < 0.05) return 0
        val a = (((mm - 0.05) / 0.45).coerceIn(0.0, 1.0) * 0.72 * 255).toInt()
        return (a shl 24) or (rgb(mm) and 0xFFFFFF)
    }

    private fun rgb(mm: Double): Int {
        if (mm <= stops.first().first) return stops.first().second
        if (mm >= stops.last().first) return stops.last().second
        val i = stops.indexOfLast { it.first <= mm }
        val (t0, c0) = stops[i]; val (t1, c1) = stops[i + 1]
        val f = ((mm - t0) / (t1 - t0)).toFloat()
        fun ch(s: Int): Int { val a = c0 shr s and 0xFF; val b = c1 shr s and 0xFF; return (a + (b - a) * f).toInt() }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}

/** Muestreo bilineal de un fotograma ([hour] = 1..3) de la rejilla; fuera de la rejilla o sin celda = 0 mm. */
class ForecastField(grid: ForecastGrid, hour: Int) {
    private val step = grid.stepDeg
    private val vals = HashMap<Long, Double>()
    val minLat: Double; val maxLat: Double; val minLon: Double; val maxLon: Double

    init {
        var a = 90.0; var b = -90.0; var c = 180.0; var d = -180.0
        for (cell in grid.cells) {
            vals[key(idx(cell.lat), idx(cell.lon))] = cell.mm.getOrElse(hour - 1) { 0.0 }
            a = minOf(a, cell.lat); b = maxOf(b, cell.lat); c = minOf(c, cell.lon); d = maxOf(d, cell.lon)
        }
        minLat = a; maxLat = b; minLon = c; maxLon = d
    }

    private fun idx(deg: Double) = Math.round(deg / step).toInt()
    private fun key(i: Int, j: Int) = (i.toLong() shl 32) xor (j.toLong() and 0xFFFFFFFFL)
    private fun v(i: Int, j: Int) = vals[key(i, j)] ?: 0.0

    fun valueAt(lat: Double, lon: Double): Double {
        val fy = lat / step; val fx = lon / step
        val i0 = floor(fy).toInt(); val j0 = floor(fx).toInt()
        val ty = fy - i0; val tx = fx - j0
        val top = v(i0, j0) * (1 - tx) + v(i0, j0 + 1) * tx
        val bot = v(i0 + 1, j0) * (1 - tx) + v(i0 + 1, j0 + 1) * tx
        return top * (1 - ty) + bot * ty
    }
}

/** Mercator normalizado (0 = norte, 1 = sur) para que el ráster coincida con la proyección del mapa. */
internal object Merc {
    fun y(lat: Double): Double { val s = sin(Math.toRadians(lat.coerceIn(-85.05, 85.05))); return 0.5 - ln((1 + s) / (1 - s)) / (4 * PI) }
    fun lat(y: Double): Double = Math.toDegrees(atan(sinh((0.5 - y) * 2 * PI)))
}

/** Ráster ARGB suavizado de un fotograma: cubre la rejilla + 1 paso de margen (los bordes se desvanecen). */
class ForecastRaster(val width: Int, val height: Int, val pixels: IntArray, val north: Double, val south: Double, val west: Double, val east: Double) {
    companion object {
        /** [pxPerStep] píxeles por celda (interpolación bilineal => sin aspecto de cuadrícula). null si no hay datos para esa hora. */
        fun render(grid: ForecastGrid, hour: Int, pxPerStep: Int = 14): ForecastRaster? {
            if (grid.cells.isEmpty() || hour < 1 || hour > grid.hours) return null
            val f = ForecastField(grid, hour)
            val s = grid.stepDeg
            val n = f.maxLat + s; val so = f.minLat - s; val w = f.minLon - s; val e = f.maxLon + s
            val cols = (ceil((e - w) / s).toInt() * pxPerStep).coerceIn(2, 640)
            val rows = (ceil((n - so) / s).toInt() * pxPerStep).coerceIn(2, 640)
            val yN = Merc.y(n); val yS = Merc.y(so)
            val px = IntArray(cols * rows)
            for (r in 0 until rows) {
                val lat = Merc.lat(yN + (yS - yN) * (r + 0.5) / rows)
                for (c in 0 until cols) px[r * cols + c] = PrecipScale.color(f.valueAt(lat, w + (e - w) * (c + 0.5) / cols))
            }
            return ForecastRaster(cols, rows, px, n, so, w, e)
        }
    }
}

/** Fotograma de la línea de tiempo unificada ([radarIndex] válido si no es previsión; [hour] 1..3 si lo es). */
data class TimelineFrame(val timeMs: Long, val forecast: Boolean, val radarIndex: Int, val hour: Int)

/** Línea de tiempo: frames de radar real (pasado) + frames de previsión (+1 h..+3 h). [nowIndex] = último frame real. */
class Timeline(val frames: List<TimelineFrame>, val nowIndex: Int) {
    val hasForecast get() = frames.any { it.forecast }

    companion object {
        /** [radarTimesMs]: instantes de los frames de radar ordenados. [nowcastFrom]: índice del primer frame nowcast (o size si no hay). */
        fun build(radarTimesMs: List<Long>, grid: ForecastGrid?, nowcastFrom: Int = radarTimesMs.size): Timeline {
            val real = radarTimesMs.mapIndexed { i, t -> TimelineFrame(t, false, i, 0) }
            val now = (nowcastFrom - 1).coerceIn(0, (real.size - 1).coerceAtLeast(0))
            val fc = if (grid == null) emptyList() else (1..grid.hours.coerceAtMost(3)).map {
                TimelineFrame(grid.baseTimeMs + it * 3_600_000L, true, -1, it)
            }
            return Timeline(real + fc, now)
        }
    }
}

/** Rejilla sintética (solo debug/tests): un frente de lluvia que avanza hacia el este sobre la península. */
object ForecastDemo {
    fun front(baseTimeMs: Long, step: Double = 0.5): ForecastGrid {
        val cells = ArrayList<ForecastCell>()
        var i = Math.round(35.5 / step).toInt()
        while (i * step <= 44.0) {
            var j = Math.round(-10.0 / step).toInt()
            while (j * step <= 4.5) {
                val lat = i * step; val lon = j * step
                val mm = (1..3).map { h ->
                    val d = lon - (-8.0 + h * 3.0 + (lat - 40) * 0.3)
                    val core = Math.exp(-((lat - 39.5) * (lat - 39.5)) / 12.0)
                    (Math.exp(-d * d / 2.5) * (3 + 10 * core) - 0.2).coerceAtLeast(0.0)
                }
                cells += ForecastCell(lat, lon, mm)
                j++
            }
            i++
        }
        return ForecastGrid(baseTimeMs, step, cells)
    }
}
