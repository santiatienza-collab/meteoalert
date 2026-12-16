package com.meteoalert.miapp.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import kotlin.math.roundToInt

/** Precipitación prevista (mm/h) de una celda de la rejilla para +1 h, +2 h y +3 h respecto a [PrecipForecast.baseTimeMs]. */
data class PrecipCell(val lat: Double, val lon: Double, val mm: List<Double>)

/** [baseTimeMs] = hora en punto actual (epoch ms); mm[0] es la hora siguiente. [stepDeg] = paso de la rejilla peninsular. */
data class PrecipForecast(val baseTimeMs: Long, val stepDeg: Double, val cells: List<PrecipCell>)

/** Rejilla regular: península + Baleares (paso 0,75°) y Canarias aparte (paso 0,5°). Open-Meteo ajusta cada punto a su celda. */
object PrecipGrid {
    const val STEP = 0.75
    const val CANARY_STEP = 0.5
    const val CHUNK = 150 // límite verificado con curl: 400 ubicaciones por GET responden 200; se trocea por prudencia
    const val HOURS = 3

    private fun axis(from: Double, to: Double, step: Double): List<Double> {
        val n = ((to - from) / step + 1e-9).toInt()
        return (0..n).map { ((from + it * step) * 100).roundToInt() / 100.0 }
    }

    val points: List<Pair<Double, Double>> by lazy {
        val pen = axis(35.8, 43.9, STEP).flatMap { la -> axis(-9.6, 4.5, STEP).map { la to it } }
        val can = axis(27.5, 29.5, CANARY_STEP).flatMap { la -> axis(-18.3, -13.3, CANARY_STEP).map { la to it } }
        pen + can
    }

    fun urls(): List<String> = points.chunked(CHUNK).map { p ->
        "https://api.open-meteo.com/v1/forecast?latitude=${p.joinToString(",") { "%.2f".format(java.util.Locale.ROOT, it.first) }}" +
            "&longitude=${p.joinToString(",") { "%.2f".format(java.util.Locale.ROOT, it.second) }}" +
            "&hourly=precipitation&forecast_hours=5&timeformat=unixtime&timezone=UTC"
    }
}

object PrecipForecastParser {
    /** Cuerpo multi-coordenada (array) o de un punto (objeto). Toma las 3 horas posteriores a [nowMs]; NaN/null -> 0. */
    fun parse(body: String, nowMs: Long): List<PrecipCell> {
        val arr = try {
            if (body.trimStart().startsWith("[")) JSONArray(body) else JSONArray().put(JSONObject(body))
        } catch (e: JSONException) {
            throw FeedException(FeedError.Parse(e.message ?: "json"), e)
        }
        val base = baseHour(nowMs)
        return (0 until arr.length()).map { i ->
            val o = arr.optJSONObject(i) ?: throw FeedException(FeedError.Parse("celda $i"))
            val h = o.optJSONObject("hourly") ?: throw FeedException(FeedError.Parse("sin hourly"))
            val t = h.optJSONArray("time") ?: throw FeedException(FeedError.Parse("sin time"))
            val p = h.optJSONArray("precipitation") ?: throw FeedException(FeedError.Parse("sin precipitation"))
            val mm = (1..PrecipGrid.HOURS).map { k ->
                val idx = (0 until t.length()).firstOrNull { t.optLong(it) * 1000 == base + k * HOUR }
                val v = idx?.let { if (p.isNull(it)) Double.NaN else p.optDouble(it, Double.NaN) } ?: Double.NaN
                if (v.isNaN() || v < 0) 0.0 else v
            }
            PrecipCell(o.optDouble("latitude"), o.optDouble("longitude"), mm)
        }
    }

    const val HOUR = 3_600_000L
    fun baseHour(nowMs: Long) = nowMs - Math.floorMod(nowMs, HOUR)
}

/** Previsión de lluvia a 3 h sobre una rejilla. Bloqueante (IO). Caché en memoria con TTL; ante fallo devuelve la última válida. */
class PrecipForecastFeed(
    private val http: HttpGetter = OkHttpGetter(callTimeoutSeconds = 20),
    private val clock: () -> Long = System::currentTimeMillis,
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
    private val ttlMs: Long = 15 * 60_000L,
    private val urls: List<String> = PrecipGrid.urls(),
) {
    private var cached: PrecipForecast? = null
    private var fetchedAt = 0L

    @Synchronized
    fun fetch(force: Boolean = false): PrecipForecast? {
        val now = clock()
        cached?.let { if (!force && now - fetchedAt < ttlMs) return it }
        return try {
            val cells = urls.flatMap { u -> PrecipForecastParser.parse(withRetry(sleep = sleep) { http.get(u) }, now) }
            PrecipForecast(PrecipForecastParser.baseHour(now), PrecipGrid.STEP, cells).also { cached = it; fetchedAt = now }
        } catch (e: FeedException) {
            cached // sin red: última previsión conocida (puede ser null)
        }
    }
}
