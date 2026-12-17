package com.meteoalert.miapp.data

/** Fusión de avisos oficiales y calculados. Los oficiales mandan en severidad. */
object AlertMerger {
    /** Un aviso oficial de oleaje y uno de previsión a menos de esta distancia son la misma zona de mar. */
    const val SAME_SEA_KM = 150.0

    private fun km(la1: Double, lo1: Double, la2: Double, lo2: Double): Double {
        val dy = (la1 - la2) * 111.0
        val dx = (lo1 - lo2) * 111.0 * Math.cos(Math.toRadians((la1 + la2) / 2))
        return Math.hypot(dx, dy)
    }

    /**
     * - Mismo tipo en oficial y previsión: gana el oficial (la previsión se descarta).
     * - Previsión sin aviso oficial del mismo tipo: se conserva como FORECAST (con nota en el resumen), sin ROJO (un punto del modelo
     *   no justifica un "peligro extremo" que AEMET no ha emitido) y con la nota en el resumen.
     * - [official] null (fuente caída): la previsión se deja tal cual (modo degradado).
     */
    fun merge(
        forecast: Map<String, List<WeatherAlert>>,
        official: Map<String, List<WeatherAlert>>?,
    ): Map<String, List<WeatherAlert>> {
        val ids = forecast.keys + (official?.keys ?: emptySet())
        return ids.associateWith { id ->
            val f = forecast[id].orEmpty()
            if (official == null) return@associateWith f
            val o = official[id].orEmpty()
            val officialTypes = o.map { it.type }.toSet()
            val officialWaves = o.filter { it.type == AlertType.WAVES }
            // Oleaje: manda la oficial solo si cubre la MISMA zona de mar (<= SAME_SEA_KM); otra costa de la comunidad se conserva.
            fun coveredBySea(a: WeatherAlert) = officialWaves.any { w ->
                a.lat == null || w.lat == null || km(a.lat, a.lon!!, w.lat, w.lon!!) <= SAME_SEA_KM
            }
            val extra = f.filter { if (it.type == AlertType.WAVES) !coveredBySea(it) else it.type !in officialTypes }.map {
                // Rojo de previsión solo para UV (variable física); el resto lo da únicamente el aviso oficial.
                val sev = when {
                    it.severity == Severity.RED && it.type != AlertType.UV -> Severity.ORANGE
                    else -> it.severity
                }
                it.copy(severity = sev, summary = it.summary + " (previsión, sin aviso oficial)")
            }
            (o + extra).sortedWith(compareByDescending<WeatherAlert> { it.severity.ordinal }.thenBy { it.source.ordinal })
        }
    }
}

/** Por provincia: el aviso oficial de un tipo manda; los calculados de otros tipos se conservan. [official] null = degradado. */
fun mergeProvinces(forecast: Map<String, List<WeatherAlert>>, official: Map<String, List<WeatherAlert>>?): Map<String, List<WeatherAlert>> {
    if (official == null) return forecast
    return (forecast.keys + official.keys).associateWith { id ->
        val o = official[id].orEmpty()
        val types = o.map { it.type }.toSet()
        val extra = forecast[id].orEmpty().filter { it.type !in types }.map { it.copy(summary = it.summary + " (previsión, sin aviso oficial)") }
        (o + extra).sortedWith(compareByDescending<WeatherAlert> { it.severity.ordinal }.thenBy { it.source.ordinal })
    }.filterValues { it.isNotEmpty() }
}

/**
 * Combina una fuente de previsión con una oficial opcional. Si la oficial falla se sigue con la previsión;
 * si la previsión falla pero hay oficial, se devuelven solo los avisos oficiales; si fallan ambas, se lanza el error.
 */
class MergedAlertsFeed(
    private val forecast: AlertsFeed,
    private val official: AlertsFeed?,
) : AlertsFeed {
    override fun fetchAlerts(communities: List<Community>) = fetch(communities).byCommunity

    override fun fetch(communities: List<Community>): FeedResult {
        var forecastError: Exception? = null
        val f = try { forecast.fetchAlerts(communities) } catch (e: Exception) { forecastError = e; null }
        val o = try { official?.fetchAlerts(communities) } catch (e: Exception) { null }
        if (f == null && o == null) throw forecastError!!
        return FeedResult(AlertMerger.merge(f.orEmpty(), o), officialAvailable = o != null, byProvince = mergeProvinces(if (f != null) forecast.lastProvinces else emptyMap(), if (o != null) official?.lastProvinces else null))
    }
}
