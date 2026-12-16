package com.meteoalert.miapp.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Fuente pública sin clave: Open-Meteo (previsión + marino + calidad del aire/polvo). */
class OpenMeteoSource(
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build(),
) {
    private fun get(url: String): JSONObject? = try {
        client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (r.isSuccessful) JSONObject(r.body!!.string()) else null
        }
    } catch (e: Exception) { null }

    private fun JSONObject.series(key: String): List<Double> {
        val a = optJSONObject("hourly")?.optJSONArray(key) ?: return emptyList()
        return List(a.length()) { if (a.isNull(it)) Double.NaN else a.getDouble(it) }
    }

    /** Devuelve alertas, o null si falla la fuente principal (previsión). */
    fun fetchAlerts(lat: Double, lon: Double): List<WeatherAlert>? {
        val q = "latitude=$lat&longitude=$lon&forecast_days=2&timezone=auto"
        val f = get(
            "https://api.open-meteo.com/v1/forecast?$q&wind_speed_unit=kmh&hourly=" +
                "temperature_2m,precipitation,snowfall,weather_code,wind_gusts_10m,visibility",
        ) ?: return null
        val marine = get("https://marine-api.open-meteo.com/v1/marine?$q&hourly=wave_height")
        val air = get("https://air-quality-api.open-meteo.com/v1/air-quality?$q&hourly=dust")
        val times = f.optJSONObject("hourly")?.optJSONArray("time")
            ?.let { a -> List(a.length()) { a.getString(it) } } ?: return null
        return AlertRules.evaluate(
            HourlyData(
                times = times,
                temperature = f.series("temperature_2m"), precipitation = f.series("precipitation"),
                snowfall = f.series("snowfall"), weatherCode = f.series("weather_code"),
                gusts = f.series("wind_gusts_10m"), visibility = f.series("visibility"),
                waveHeight = marine?.series("wave_height") ?: emptyList(),
                dust = air?.series("dust") ?: emptyList(),
            ),
        )
    }
}
