package com.meteoalert.miapp.data

/** Fusión de avisos oficiales y calculados. Los oficiales mandan en severidad. */
object AlertMerger {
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
            val extra = f.filter { it.type !in officialTypes }.map {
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
        return FeedResult(AlertMerger.merge(f.orEmpty(), o), officialAvailable = o != null)
    }
}
