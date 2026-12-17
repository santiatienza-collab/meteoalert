package com.meteoalert.miapp.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Parseo puro (testeable) de respuestas Open-Meteo. Una o varias coordenadas (objeto o array). */
object OpenMeteoParser {
    private fun locations(body: String): List<JSONObject> = try {
        val t = body.trim()
        if (t.startsWith("[")) JSONArray(t).let { a -> List(a.length()) { a.getJSONObject(it) } }
        else listOf(JSONObject(t))
    } catch (e: JSONException) {
        throw FeedException(FeedError.Parse(e.message ?: "json"), e)
    }

    private fun JSONObject.series(block: String, key: String): List<Double> {
        val a = optJSONObject(block)?.optJSONArray(key) ?: return emptyList()
        return List(a.length()) { if (a.isNull(it)) Double.NaN else a.optDouble(it, Double.NaN) }
    }

    private fun JSONObject.series(key: String) = series("hourly", key)

    private fun JSONObject.strings(block: String): List<String> {
        val a = optJSONObject(block)?.optJSONArray("time") ?: return emptyList()
        return List(a.length()) { a.optString(it) }
    }

    private fun JSONObject.times() = strings("hourly")

    /**
     * Previsión: un HourlyData por localización (en el orden pedido).
     * [pastHours] = horas previas a la 1.ª hora "de interés" (past_days=3 -> 72); se separan en
     * [HourlyData.pastPrecipitation]. [horizon] > 0 recorta la previsión horaria a esas horas (48), el resto de
     * días solo se usa vía diario.
     */
    fun parseForecast(body: String, pastHours: Int = 0, horizon: Int = 0): List<HourlyData> = locations(body).map { o ->
        val all = o.times()
        if (all.isEmpty()) throw FeedException(FeedError.Parse("sin hourly.time"))
        val from = pastHours.coerceIn(0, all.size - 1)
        val to = if (horizon > 0) minOf(all.size, from + horizon) else all.size
        fun s(key: String): List<Double> = o.series(key).let { if (it.isEmpty()) it else it.subList(minOf(from, it.size), minOf(to, it.size)) }
        val rawPrecip = o.series("precipitation")
        HourlyData(
            times = all.subList(from, to),
            temperature = s("temperature_2m"), precipitation = s("precipitation"),
            snowfall = s("snowfall"), weatherCode = s("weather_code"),
            gusts = s("wind_gusts_10m"), visibility = s("visibility"),
            humidity = s("relative_humidity_2m"), apparent = s("apparent_temperature"),
            uv = s("uv_index"), cape = s("cape"), liftedIndex = s("lifted_index"),
            pastPrecipitation = if (from > 0 && rawPrecip.size >= from) rawPrecip.subList(0, from) else emptyList(),
            dailyTimes = o.strings("daily"),
            dailyTmax = o.series("daily", "temperature_2m_max"), dailyTmin = o.series("daily", "temperature_2m_min"),
        )
    }

    /** Serie auxiliar (marine/air) por localización; vacía si no hay datos. */
    fun parseSeries(body: String, key: String): List<List<Double>> = locations(body).map { it.series(key) }

    /** Coordenadas (lat, lon) devueltas por la API para cada localización (marine: celda de mar más cercana). */
    fun coordinates(body: String): List<Pair<Double, Double>> = locations(body).map { it.optDouble("latitude") to it.optDouble("longitude") }

    fun parseCurrent(body: String): List<CurrentWeather> = locations(body).mapNotNull { o ->
        val c = o.optJSONObject("current") ?: return@mapNotNull null
        if (c.isNull("temperature_2m")) return@mapNotNull null
        val t = c.optDouble("temperature_2m", Double.NaN)
        if (t.isNaN() || t < -90 || t > 60) return@mapNotNull null // validación de rango
        CurrentWeather(
            o.optDouble("latitude"), o.optDouble("longitude"), t,
            c.optDouble("wind_speed_10m", Double.NaN), c.optInt("weather_code", -1),
        )
    }
}

/** URLs de lote (1 petición por API para todas las comunidades) y ensamblado de las series auxiliares. */
object OpenMeteoBatch {
    const val PAST_HOURS = 72
    const val HORIZON = 48

    private fun q(cs: List<Community>) =
        "latitude=${cs.joinToString(",") { it.lat.toString() }}&longitude=${cs.joinToString(",") { it.lon.toString() }}&timezone=auto"

    fun forecastUrl(cs: List<Community>) = "https://api.open-meteo.com/v1/forecast?${q(cs)}&forecast_days=5&past_days=3" +
        "&wind_speed_unit=kmh&hourly=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,snowfall," +
        "weather_code,wind_gusts_10m,visibility,uv_index,cape,lifted_index&daily=temperature_2m_max,temperature_2m_min"

    /** Una petición con TODOS los puntos de mar de [SeaPoints] (34), no con las capitales. */
    fun marineUrl(): String {
        val p = SeaPoints.flat.map { it.second }
        return "https://marine-api.open-meteo.com/v1/marine?latitude=${p.joinToString(",") { it.first.toString() }}" +
            "&longitude=${p.joinToString(",") { it.second.toString() }}&timezone=auto&forecast_days=2" +
                "&hourly=wave_height,wave_period,swell_wave_height,swell_wave_period"
    }

    fun airUrl(cs: List<Community>) = "https://air-quality-api.open-meteo.com/v1/air-quality?${q(cs)}&forecast_days=2" +
        "&hourly=dust,european_aqi,pm2_5,pm10,ozone"

    /**
     * Une previsión + marine + aire (los dos últimos opcionales: null o JSON roto -> se evalúa sin ellos).
     * El oleaje de cada comunidad costera sale del punto de mar de [SeaPoints] con la ola más alta (pico de
     * wave_height); su celda (lat/lon devueltas por la API) se guarda en seaLat/seaLon.
     */
    fun assemble(
        forecastBody: String, marineBody: String?, airBody: String?, communities: List<Community> = Communities.all,
        /** Índice de la localización de aire que corresponde a cada punto (null = mismo índice). */
        airIndex: List<Int>? = null,
    ): List<HourlyData> {
        val base = OpenMeteoParser.parseForecast(forecastBody, PAST_HOURS, HORIZON)
        fun ser(body: String?, key: String) = body?.let { runCatching { OpenMeteoParser.parseSeries(it, key) }.getOrNull() }
        val dust = ser(airBody, "dust"); val aqi = ser(airBody, "european_aqi")
        val pm25 = ser(airBody, "pm2_5"); val pm10 = ser(airBody, "pm10"); val o3 = ser(airBody, "ozone")
        val wh = ser(marineBody, "wave_height"); val sh = ser(marineBody, "swell_wave_height"); val sp = ser(marineBody, "swell_wave_period")
        val cells = marineBody?.let { runCatching { OpenMeteoParser.coordinates(it) }.getOrNull() }
        val seaOk = wh != null && sh != null && sp != null && cells != null && wh.size == SeaPoints.flat.size
        return base.mapIndexed { i, h ->
            val ai = airIndex?.getOrNull(i) ?: i
            var out = h.copy(
                dust = dust?.getOrNull(ai).orEmpty(), aqi = aqi?.getOrNull(ai).orEmpty(), pm25 = pm25?.getOrNull(ai).orEmpty(),
                pm10 = pm10?.getOrNull(ai).orEmpty(), ozone = o3?.getOrNull(ai).orEmpty(),
            )
            val id = communities.getOrNull(i)?.id
            if (seaOk && id != null) {
                val idx = SeaPoints.flat.indices.filter { SeaPoints.flat[it].first == id }
                fun peak(k: Int) = wh!![k].filter { !it.isNaN() }.maxOrNull() ?: -1.0
                // Peor punto de CADA costa de la comunidad; la de mayor ola va en los campos principales, el resto en extraSea.
                val worstPerCoast = idx.withIndex().groupBy { SeaPoints.coast(id, it.index) }.values
                    .mapNotNull { g -> g.map { it.value }.maxByOrNull(::peak) }
                    .filter { wh!![it].any { v -> !v.isNaN() } }
                    .sortedByDescending(::peak)
                if (worstPerCoast.isNotEmpty()) {
                    val w = worstPerCoast.first()
                    out = out.copy(
                        waveHeight = wh!![w], swellHeight = sh!![w], swellPeriod = sp!![w],
                        seaLat = cells!![w].first, seaLon = cells[w].second,
                        extraSea = worstPerCoast.drop(1).map { SeaCoast(cells[it].first, cells[it].second, wh[it], sh[it], sp[it]) },
                    )
                }
            }
            out
        }
    }
}
