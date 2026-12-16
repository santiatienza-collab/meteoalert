package com.meteoalert.miapp.map

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class RadarFrame(val time: Long, val path: String, val nowcast: Boolean)
data class RadarIndex(val host: String, val frames: List<RadarFrame>)

/** RainViewer (sin clave). Verificado con curl: tiles solo hasta zoom 7 (z>=8 devuelve placeholder); nowcast hoy vacío. */
object RadarFrames {
    const val MAX_ZOOM = 7
    private const val URL = "https://api.rainviewer.com/public/weather-maps.json"
    private val client by lazy { OkHttpClient() }

    fun parse(json: String): RadarIndex {
        val o = JSONObject(json)
        val radar = o.getJSONObject("radar")
        fun list(k: String, now: Boolean): List<RadarFrame> {
            val a = radar.optJSONArray(k) ?: return emptyList()
            return (0 until a.length()).map {
                val f = a.getJSONObject(it)
                RadarFrame(f.getLong("time"), f.getString("path"), now)
            }
        }
        return RadarIndex(o.getString("host"), list("past", false) + list("nowcast", true))
    }

    fun tileUrl(host: String, path: String, z: Int, x: Int, y: Int) = "$host$path/256/$z/$x/$y/2/1_1.png"

    /** Llamar fuera del hilo principal. null si falla. */
    fun fetch(): RadarIndex? = runCatching {
        client.newCall(Request.Builder().url(URL).build()).execute().use { r ->
            if (r.isSuccessful) parse(r.body!!.string()) else null
        }
    }.getOrNull()
}
