package com.meteoalert.miapp.data

/** Fuente intercambiable de alertas por comunidad (Open-Meteo, AEMET...). Lanza FeedException. */
interface AlertsFeed {
    fun fetchAlerts(communities: List<Community>): Map<String, List<WeatherAlert>>

    /** Igual que [fetchAlerts] pero indicando si incluye avisos oficiales. */
    fun fetch(communities: List<Community>): FeedResult = FeedResult(fetchAlerts(communities))
}

/** Open-Meteo en lote: 1 forecast + 1 marine + 1 air-quality para todas las comunidades. */
class OpenMeteoAlertsFeed(
    private val http: HttpGetter = OkHttpGetter(),
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
) : AlertsFeed {
    private fun get(url: String) = withRetry(sleep = sleep) { http.get(url) }

    override fun fetchAlerts(communities: List<Community>): Map<String, List<WeatherAlert>> {
        if (communities.isEmpty()) return emptyMap()
        val base = get(OpenMeteoBatch.forecastUrl(communities))
        // Fuentes opcionales: si fallan, se evalúa sin ellas.
        val marine = runCatching { get(OpenMeteoBatch.marineUrl()) }.getOrNull()
        val air = runCatching { get(OpenMeteoBatch.airUrl(communities)) }.getOrNull()
        val data = OpenMeteoBatch.assemble(base, marine, air, communities)
        if (data.size != communities.size) {
            throw FeedException(FeedError.Parse("${data.size} puntos, esperados ${communities.size}"))
        }
        return communities.indices.associate { i -> communities[i].id to AlertRules.evaluate(data[i]) }
    }
}

/** Alertas de todas las comunidades con caché en memoria (TTL) y fallback offline. */
class AlertsRepository(
    private val feed: AlertsFeed = MergedAlertsFeed(OpenMeteoAlertsFeed(), MeteoAlarmFeed()),
    private val communities: List<Community> = Communities.all,
    private val ttlMs: Long = 10 * 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Caché en disco para el modo offline tras reiniciar la app (ver [FileAlertsStore]). */
    private val store: AlertsStore? = null,
) {
    @Volatile private var cache: AlertsSnapshot? = null
    private var diskLoaded = false

    /** Última captura conocida (memoria o disco), sin hacer red. Útil para pintar al arrancar. */
    @Synchronized
    fun lastKnown(): AlertsSnapshot? {
        if (cache == null && !diskLoaded) {
            diskLoaded = true
            cache = runCatching { store?.load() }.getOrNull()
        }
        return cache
    }

    /** Bloqueante: llamar desde Dispatchers.IO. [force] ignora el TTL. */
    @Synchronized
    fun getAlerts(force: Boolean = false): AlertsResult {
        val c = lastKnown()
        if (!force && c != null && clock() - c.fetchedAtMs < ttlMs) return AlertsResult.Success(c, fromCache = true)
        return try {
            val r = feed.fetch(communities)
            val snap = AlertsSnapshot(r.byCommunity, clock(), r.officialAvailable)
            cache = snap
            runCatching { store?.save(snap) }
            AlertsResult.Success(snap, fromCache = false)
        } catch (e: FeedException) {
            AlertsResult.Error(e.error, c)
        } catch (e: Exception) {
            AlertsResult.Error(FeedError.Network, c)
        }
    }
}
