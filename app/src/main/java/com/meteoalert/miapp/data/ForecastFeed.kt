package com.meteoalert.miapp.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File

/** Una hora de previsión de una comunidad. [time] = «2026-12-17T14:00» (hora de Madrid). */
data class HourForecast(
    val time: String, val code: Int, val temp: Double, val precipProb: Int, val precipMm: Double,
    val windKmh: Double, val gustKmh: Double, val isDay: Boolean,
) {
    val hour: Int get() = time.substring(11, 13).toInt()
}

/** Un día de previsión. [date] = «2026-12-17». */
data class DayForecast(
    val date: String, val code: Int, val tMax: Double, val tMin: Double,
    val precipMm: Double, val precipProbMax: Int, val windMaxKmh: Double,
)

/** Previsión a 7 días de una comunidad: horas (7 x 24) y días. */
data class CommunityForecast(val id: String, val hours: List<HourForecast>, val days: List<DayForecast>) {
    /** Horas del día [dayIndex] (0..6), ordenadas. */
    fun hoursOf(dayIndex: Int): List<HourForecast> {
        val d = days.getOrNull(dayIndex)?.date ?: return emptyList()
        return hours.filter { it.time.startsWith(d) }
    }

    fun hourAt(dayIndex: Int, hour: Int): HourForecast? = hoursOf(dayIndex).firstOrNull { it.hour == hour }
}

data class ForecastSnapshot(val byCommunity: Map<String, CommunityForecast>, val fetchedAtMs: Long) {
    fun ageMs(nowMs: Long = System.currentTimeMillis()) = (nowMs - fetchedAtMs).coerceAtLeast(0)

    /** Días disponibles (fechas), tomados de la primera comunidad. */
    val dates: List<String> get() = byCommunity.values.firstOrNull()?.days?.map { it.date }.orEmpty()
}

sealed class ForecastResult {
    data class Success(val data: ForecastSnapshot, val fromCache: Boolean) : ForecastResult()
    data class Error(val error: FeedError, val cached: ForecastSnapshot?) : ForecastResult()
}

/** Parser puro de la respuesta multi-coordenada de Open-Meteo (array, mismo orden que las coordenadas pedidas). */
object ForecastParser {
    fun parse(body: String, communities: List<Community>): Map<String, CommunityForecast> = try {
        val t = body.trim()
        val locs = if (t.startsWith("[")) JSONArray(t).let { a -> List(a.length()) { a.getJSONObject(it) } } else listOf(JSONObject(t))
        if (locs.size != communities.size) throw FeedException(FeedError.Parse("${locs.size} puntos, esperados ${communities.size}"))
        communities.indices.associate { i -> communities[i].id to location(communities[i].id, locs[i]) }
    } catch (e: JSONException) {
        throw FeedException(FeedError.Parse(e.message ?: "json"), e)
    }

    private fun num(b: JSONObject, k: String, i: Int): Double =
        b.optJSONArray(k)?.let { if (i < it.length() && !it.isNull(i)) it.optDouble(i, Double.NaN) else Double.NaN } ?: Double.NaN

    private fun nz(v: Double) = if (v.isNaN()) 0.0 else v

    private fun location(id: String, o: JSONObject): CommunityForecast {
        val h = o.optJSONObject("hourly") ?: throw FeedException(FeedError.Parse("sin hourly"))
        val d = o.optJSONObject("daily") ?: throw FeedException(FeedError.Parse("sin daily"))
        val ht = h.optJSONArray("time") ?: throw FeedException(FeedError.Parse("sin hourly.time"))
        val dt = d.optJSONArray("time") ?: throw FeedException(FeedError.Parse("sin daily.time"))
        val hours = List(ht.length()) { i ->
            HourForecast(
                ht.getString(i), nz(num(h, "weather_code", i)).toInt(), num(h, "temperature_2m", i),
                nz(num(h, "precipitation_probability", i)).toInt(), nz(num(h, "precipitation", i)),
                nz(num(h, "wind_speed_10m", i)), nz(num(h, "wind_gusts_10m", i)), num(h, "is_day", i) >= 0.5,
            )
        }
        val days = List(dt.length()) { i ->
            DayForecast(
                dt.getString(i), nz(num(d, "weather_code", i)).toInt(), num(d, "temperature_2m_max", i), num(d, "temperature_2m_min", i),
                nz(num(d, "precipitation_sum", i)), nz(num(d, "precipitation_probability_max", i)).toInt(), nz(num(d, "wind_speed_10m_max", i)),
            )
        }
        if (hours.isEmpty() || days.isEmpty()) throw FeedException(FeedError.Parse("previsión vacía"))
        return CommunityForecast(id, hours, days)
    }
}

object ForecastUrl {
    const val HOURLY = "weather_code,temperature_2m,precipitation_probability,precipitation,wind_speed_10m,wind_gusts_10m,is_day"
    const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max"

    fun build(communities: List<Community>): String =
        "https://api.open-meteo.com/v1/forecast?latitude=${communities.joinToString(",") { it.lat.toString() }}" +
            "&longitude=${communities.joinToString(",") { it.lon.toString() }}&hourly=$HOURLY&daily=$DAILY" +
            "&forecast_days=7&timezone=Europe/Madrid&wind_speed_unit=kmh"
}

/**
 * Previsión a 7 días de todas las comunidades: UNA petición por refresco, sin reintentos (el plan gratuito está limitado
 * y un 429 no mejora insistiendo). Caché en memoria + disco (marca de tiempo + cuerpo crudo) con TTL 30 min.
 * Un refresco forzado no repite la petición antes de [minForceGapMs].
 */
class ForecastRepository(
    private val http: HttpGetter = OkHttpGetter(),
    private val communities: List<Community> = Communities.all,
    private val ttlMs: Long = 30 * 60_000L,
    private val minForceGapMs: Long = 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
    private val file: File? = null,
    private val budget: () -> RequestBudget? = { null },
) {
    @Volatile private var cache: ForecastSnapshot? = null
    private var diskLoaded = false
    private var lastAttemptMs = 0L

    @Synchronized
    fun lastKnown(): ForecastSnapshot? {
        if (cache == null && !diskLoaded) {
            diskLoaded = true
            cache = runCatching { loadDisk() }.getOrNull()
        }
        return cache
    }

    /** Bloqueante (Dispatchers.IO). */
    @Synchronized
    fun get(force: Boolean = false): ForecastResult {
        val c = lastKnown()
        val now = clock()
        if (c != null) {
            val b = budget()
            if (b != null && b.exhausted()) return ForecastResult.Success(c, fromCache = true)
            val fresh = now - c.fetchedAtMs < ttlMs * (b?.ttlFactor() ?: 1)
            val tooSoon = lastAttemptMs != 0L && now - lastAttemptMs < minForceGapMs
            if ((!force && fresh) || (force && tooSoon)) return ForecastResult.Success(c, fromCache = true)
        }
        lastAttemptMs = now
        return try {
            val b = budget()
            b?.acquire(communities.size)
            val body = try { http.get(ForecastUrl.build(communities)) } catch (e: FeedException) {
                if (e.error is FeedError.RateLimited) b?.rateLimited(); throw e
            }
            b?.record(communities.size)
            val snap = ForecastSnapshot(ForecastParser.parse(body, communities), now)
            cache = snap
            runCatching { saveDisk(body, now) }
            ForecastResult.Success(snap, fromCache = false)
        } catch (e: FeedException) {
            ForecastResult.Error(e.error, c)
        } catch (e: Exception) {
            ForecastResult.Error(FeedError.Network, c)
        }
    }

    private fun saveDisk(body: String, at: Long) {
        val f = file ?: return
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText("$at\n$body")
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    private fun loadDisk(): ForecastSnapshot? {
        val f = file?.takeIf { it.exists() } ?: return null
        val text = f.readText()
        val nl = text.indexOf('\n')
        if (nl < 0) return null
        return ForecastSnapshot(ForecastParser.parse(text.substring(nl + 1), communities), text.substring(0, nl).toLong())
    }
}
