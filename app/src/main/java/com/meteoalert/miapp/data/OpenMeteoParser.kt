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

    private fun JSONObject.series(key: String): List<Double> {
        val a = optJSONObject("hourly")?.optJSONArray(key) ?: return emptyList()
        return List(a.length()) { if (a.isNull(it)) Double.NaN else a.optDouble(it, Double.NaN) }
    }

    private fun JSONObject.times(): List<String> {
        val a = optJSONObject("hourly")?.optJSONArray("time") ?: return emptyList()
        return List(a.length()) { a.optString(it) }
    }

    /** Previsión: un HourlyData por localización (en el orden pedido). */
    fun parseForecast(body: String): List<HourlyData> = locations(body).map { o ->
        val times = o.times()
        if (times.isEmpty()) throw FeedException(FeedError.Parse("sin hourly.time"))
        HourlyData(
            times = times,
            temperature = o.series("temperature_2m"), precipitation = o.series("precipitation"),
            snowfall = o.series("snowfall"), weatherCode = o.series("weather_code"),
            gusts = o.series("wind_gusts_10m"), visibility = o.series("visibility"),
        )
    }

    /** Serie auxiliar (marine/air) por localización; vacía si no hay datos. */
    fun parseSeries(body: String, key: String): List<List<Double>> = locations(body).map { it.series(key) }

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
