package com.meteoalert.miapp.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Persistencia de la última captura (modo offline tras reiniciar). */
interface AlertsStore {
    fun load(): AlertsSnapshot?
    fun save(snapshot: AlertsSnapshot)
}

/** Serialización JSON versionada de [AlertsSnapshot]. Pura (testeable). */
object AlertsJson {
    private const val VERSION = 1

    fun toJson(s: AlertsSnapshot): String = JSONObject().apply {
        put("v", VERSION)
        put("fetchedAtMs", s.fetchedAtMs)
        put("official", s.officialAvailable)
        put("alerts", mapToJson(s.byCommunity))
        put("provinces", mapToJson(s.byProvince))
    }.toString()

    private fun mapToJson(map: Map<String, List<WeatherAlert>>) = JSONObject().also { m ->
        map.forEach { (id, list) ->
            m.put(id, JSONArray().also { a ->
                list.forEach { w ->
                    a.put(JSONObject().apply {
                        put("type", w.type.name); put("sev", w.severity.name); put("detail", w.detail)
                        put("when", w.whenIso); put("start", w.startIso); put("end", w.endIso)
                        put("source", w.source.name); put("summary", w.summary)
                        put("zones", JSONArray(w.zones))
                        w.roadNote?.let { put("road", it) }
                        w.lat?.let { put("lat", it) }; w.lon?.let { put("lon", it) }
                        w.place?.let { put("place", it) }
                    })
                }
            })
        }
    }

    /** null si el contenido está corrupto o es de otra versión (se ignora la caché, no se rompe la app). */
    fun fromJson(text: String): AlertsSnapshot? = try {
        val o = JSONObject(text)
        if (o.optInt("v") != VERSION) null else {
            AlertsSnapshot(
                mapFromJson(o.getJSONObject("alerts")), o.getLong("fetchedAtMs"), o.optBoolean("official"),
                o.optJSONObject("provinces")?.let { mapFromJson(it) } ?: emptyMap(),
            )
        }
    } catch (e: Exception) {
        null
    }

    private fun mapFromJson(m: JSONObject): Map<String, List<WeatherAlert>> =
        m.keys().asSequence().associateWith { id ->
                val a = m.getJSONArray(id)
                (0 until a.length()).mapNotNull { i ->
                    val w = a.getJSONObject(i)
                    val tn = w.optString("type").let { if (it == "SNOW" || it == "COLD" || it == "ICE") "SNOW_COLD" else it }
                    val type = AlertType.values().firstOrNull { it.name == tn }
                    val sev = Severity.values().firstOrNull { it.name == w.optString("sev") }
                    if (type == null || sev == null) null else {
                        val z = w.optJSONArray("zones")
                        WeatherAlert(
                            type, sev, w.optString("detail"), w.optString("when"), w.optString("start"), w.optString("end"),
                            AlertSource.values().firstOrNull { it.name == w.optString("source") } ?: AlertSource.FORECAST,
                            w.optString("summary", w.optString("detail")),
                            z?.let { zz -> List(zz.length()) { zz.optString(it) } } ?: emptyList(),
                            if (w.has("road")) w.optString("road") else null,
                            if (w.has("lat")) w.optDouble("lat") else null, if (w.has("lon")) w.optDouble("lon") else null,
                            if (w.has("place")) w.optString("place") else null,
                        )
                    }
                }
        }
}

/** Archivo JSON (p. ej. File(context.cacheDir, "alerts.json")). Escritura atómica (tmp + rename). */
class FileAlertsStore(private val file: File) : AlertsStore {
    override fun load(): AlertsSnapshot? =
        if (!file.exists()) null else runCatching { AlertsJson.fromJson(file.readText()) }.getOrNull()

    override fun save(snapshot: AlertsSnapshot) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(AlertsJson.toJson(snapshot))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }
}
