package com.meteoalert.miapp.data

import org.json.JSONObject
import kotlin.math.roundToInt

/** Cuánto coinciden los modelos con un aviso calculado (ECMWF, ICON-EU y GFS). */
enum class Confidence(val label: String) { HIGH("Muy probable"), MEDIUM("Probable"), LOW("Posible") }

/** Lluvia inminente en el punto: [minutes] hasta que empieza (0 = ya llueve) e intensidad máxima en mm/h. */
data class Nowcast(val minutes: Int, val mmPerHour: Double) {
    val intensity: String get() = when { mmPerHour < 2.5 -> "débil"; mmPerHour < 7.6 -> "moderada"; mmPerHour < 15 -> "fuerte"; else -> "muy fuerte" }
    val text: String get() = if (minutes == 0) "Está lloviendo ($intensity)" else "Lluvia $intensity en ~$minutes min"
}

data class LocalAlert(val alert: WeatherAlert, val confidence: Confidence?)

data class LocalResult(val lat: Double, val lon: Double, val alerts: List<LocalAlert>, val nowcast: Nowcast?, val fetchedAtMs: Long)

/** Parseo puro (testeable) de las respuestas del punto del usuario. */
object LocalParser {
    private val MODELS = listOf("ecmwf_ifs025", "icon_eu", "gfs_seamless")

    /** Primer tramo de 15 min con lluvia en los próximos 120 min; null si no llueve. */
    fun nowcast(body: String): Nowcast? {
        val a = JSONObject(body).optJSONObject("minutely_15")?.optJSONArray("precipitation") ?: return null
        val v = List(a.length()) { a.optDouble(it, 0.0).let { x -> if (x.isNaN()) 0.0 else x } }
        val first = v.indexOfFirst { it >= 0.1 }
        if (first < 0) return null
        return Nowcast(first * 15, (v.drop(first).take(4).maxOrNull() ?: 0.0) * 4)
    }

    /** Alertas del punto con la misma lógica que las comunidades (1 localización). */
    fun alerts(body: String): List<WeatherAlert> {
        val d = OpenMeteoParser.parseForecast(body, OpenMeteoBatch.PAST_HOURS, OpenMeteoBatch.HORIZON).first()
        return AlertRules.evaluate(d)
    }

    /** Nº de modelos (de los presentes) cuya propia evaluación contiene el mismo tipo de aviso. */
    fun agreement(body: String, base: HourlyData): Map<AlertType, Pair<Int, Int>> {
        val h = JSONObject(body).optJSONObject("hourly") ?: return emptyMap()
        val times = h.optJSONArray("time")?.let { a -> List(a.length()) { a.getString(it) } } ?: return emptyMap()
        fun ser(key: String): List<Double>? = h.optJSONArray(key)?.let { a -> List(a.length()) { if (a.isNull(it)) Double.NaN else a.optDouble(it) } }
        val per = MODELS.mapNotNull { m ->
            val p = ser("precipitation_$m"); val g = ser("wind_gusts_10m_$m")
            if (p == null && g == null) null
            else AlertRules.evaluate(HourlyData(times = times, precipitation = p ?: emptyList(), gusts = g ?: emptyList())).map { it.type }.toSet()
        }
        val out = mutableMapOf<AlertType, Pair<Int, Int>>()
        for (t in listOf(AlertType.RAIN, AlertType.WIND)) out[t] = per.count { t in it } to per.size
        return out
    }

    fun confidence(agree: Int, total: Int): Confidence? = when {
        total < 2 -> null
        agree >= total -> Confidence.HIGH
        agree * 2 >= total -> Confidence.MEDIUM
        else -> Confidence.LOW
    }
}

/**
 * Alertas en la ubicación del usuario. Coste: 1 localización de previsión (+ minutely_15), y solo si hay aviso de
 * lluvia/viento, 3 modelos de ese mismo punto para la confianza. Caché 15 min por celda de 0,05° (~5 km).
 */
class LocalAlertsFeed(
    private val http: HttpGetter = OkHttpGetter(),
    private val budget: () -> RequestBudget? = { RequestBudget.shared },
    private val clock: () -> Long = System::currentTimeMillis,
    private val ttlMs: Long = 15 * 60_000L,
) {
    private var cached: Pair<String, LocalResult>? = null

    private fun get(url: String, cost: Int): String {
        val b = budget(); b?.acquire(cost)
        return try { http.get(url).also { b?.record(cost) } } catch (e: FeedException) {
            if (e.error is FeedError.RateLimited) b?.rateLimited(); throw e
        }
    }

    @Synchronized
    fun fetch(lat: Double, lon: Double, force: Boolean = false): LocalResult {
        val la = (lat * 20).roundToInt() / 20.0; val lo = (lon * 20).roundToInt() / 20.0
        val key = "$la,$lo"
        cached?.let { (k, r) -> if (k == key && (!force || clock() - r.fetchedAtMs < 60_000) && clock() - r.fetchedAtMs < ttlMs * (budget()?.ttlFactor() ?: 1)) return r }
        val pt = listOf(Community("YOU", "Tu ubicación", la, lo))
        val body = get(OpenMeteoBatch.forecastUrl(pt) + "&minutely_15=precipitation&forecast_minutely_15=8", 2)
        val alerts = LocalParser.alerts(body)
        val now = runCatching { LocalParser.nowcast(body) }.getOrNull()
        val need = alerts.any { it.type == AlertType.RAIN || it.type == AlertType.WIND }
        val agree = if (need) runCatching {
            val m = get(
                "https://api.open-meteo.com/v1/forecast?latitude=$la&longitude=$lo&timezone=auto&forecast_days=2&wind_speed_unit=kmh" +
                    "&hourly=precipitation,wind_gusts_10m&models=ecmwf_ifs025,icon_eu,gfs_seamless", 3,
            )
            LocalParser.agreement(m, HourlyData(emptyList()))
        }.getOrNull() else null
        val res = LocalResult(
            la, lo,
            alerts.map { a -> LocalAlert(a, agree?.get(a.type)?.let { (n, t) -> LocalParser.confidence(n, t) }) },
            now, clock(),
        )
        cached = key to res
        return res
    }
}
