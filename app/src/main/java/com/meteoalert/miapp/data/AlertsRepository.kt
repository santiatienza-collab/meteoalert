package com.meteoalert.miapp.data

/** Fuente intercambiable de alertas por comunidad (Open-Meteo, AEMET...). Lanza FeedException. */
interface AlertsFeed {
    fun fetchAlerts(communities: List<Community>): Map<String, List<WeatherAlert>>

    /** Avisos por provincia de la última captura (vacío si la fuente no los calcula). */
    val lastProvinces: Map<String, List<WeatherAlert>> get() = emptyMap()

    /** Igual que [fetchAlerts] pero indicando si incluye avisos oficiales. */
    fun fetch(communities: List<Community>): FeedResult = FeedResult(fetchAlerts(communities))
}

/** Open-Meteo en lote: 1 forecast + 1 marine + 1 air-quality para todas las comunidades. */
class OpenMeteoAlertsFeed(
    private val http: HttpGetter = OkHttpGetter(),
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
    /** Puntos de muestreo por comunidad (vacío = solo el centroide de cada comunidad). */
    private val zones: List<Zone> = Zones.all,
    private val budget: () -> RequestBudget? = { RequestBudget.shared },
) : AlertsFeed {
    @Volatile override var lastProvinces: Map<String, List<WeatherAlert>> = emptyMap()
        private set

    private fun get(url: String, cost: Int): String {
        budget()?.acquire(cost)
        return try { withRetry(sleep = sleep) { http.get(url) }.also { budget()?.record(cost) } }
        catch (e: FeedException) { if (e.error is FeedError.RateLimited) budget()?.rateLimited(); throw e }
    }

    override fun fetchAlerts(communities: List<Community>): Map<String, List<WeatherAlert>> {
        if (communities.isEmpty()) return emptyMap()
        val ids = communities.map { it.id }.toSet()
        val pts: List<Zone> = zones.filter { it.community in ids }.let { z ->
            // Comunidades sin zonas definidas conservan su centroide.
            z + communities.filter { c -> z.none { it.community == c.id } }.map { Zone(it.id, it.id, it.name, it.lat, it.lon) }
        }.ifEmpty { communities.map { Zone(it.id, it.id, it.name, it.lat, it.lon) } }
        val single = pts.size == communities.size
        val points = pts.map { Community(it.community, it.name, it.lat, it.lon) }
        val base = get(OpenMeteoBatch.forecastUrl(points), points.size)
        // Fuentes opcionales: si fallan, se evalúa sin ellas. Mar y polvo no necesitan tanta densidad.
        val marine = runCatching { get(OpenMeteoBatch.marineUrl(), SeaPoints.flat.size) }.getOrNull()
        val airComm = communities.filter { c -> points.any { it.id == c.id } }
        val air = runCatching { get(OpenMeteoBatch.airUrl(airComm), airComm.size) }.getOrNull()
        val airIndex = points.map { p -> airComm.indexOfFirst { it.id == p.id } }
        val data = OpenMeteoBatch.assemble(base, marine, air, points, airIndex)
        if (data.size != points.size) {
            throw FeedException(FeedError.Parse("${data.size} puntos, esperados ${points.size}"))
        }
        lastProvinces = if (single) emptyMap() else provinceAlerts(pts, data)
        if (single) return communities.indices.associate { i -> communities[i].id to AlertRules.evaluate(data[i]) }
        return communities.associate { c ->
            val found = pts.indices.filter { pts[it].community == c.id }
            val multi = found.size > 1
            val all = found.flatMap { i ->
                AlertRules.evaluate(data[i]).map { if (multi && it.type != AlertType.WAVES) it.copy(place = pts[i].name, summary = "${it.summary} · ${pts[i].name}") else it }
            }
            // Un aviso por tipo (y por punto de mar): el más grave; empate -> el que dura más.
            c.id to all.groupBy { Triple(it.type, it.lat, it.lon) }.values.map { g ->
                g.maxWith(compareBy<WeatherAlert> { it.severity.ordinal }.thenBy { it.endIso })
            }.sortedByDescending { it.severity.ordinal }
        }
    }
}

/** Peor aviso de cada tipo por provincia (comunidades con varias). Sin oleaje (es de la costa); el rojo calculado se limita a naranja. */
internal fun provinceAlerts(pts: List<Zone>, data: List<HourlyData>): Map<String, List<WeatherAlert>> {
    val ids = pts.map { it.provinceId }
    return Provinces.all.associate { p ->
        val idx = ids.indices.filter { ids[it] == p.id }
        val all = idx.flatMap { i -> AlertRules.evaluate(data[i]).filter { it.type != AlertType.WAVES } }
        p.id to all.groupBy { it.type }.values.map { g ->
            g.maxWith(compareBy<WeatherAlert> { it.severity.ordinal }.thenBy { it.endIso })
        }.map {
            if (it.severity == Severity.RED && it.type != AlertType.UV) it.copy(severity = Severity.ORANGE) else it
        }.sortedByDescending { it.severity.ordinal }
    }.filterValues { it.isNotEmpty() }
}

/** Alertas de todas las comunidades con caché en memoria (TTL) y fallback offline. */
class AlertsRepository(
    private val feed: AlertsFeed = MergedAlertsFeed(OpenMeteoAlertsFeed(), MeteoAlarmFeed()),
    private val communities: List<Community> = Communities.all,
    private val ttlMs: Long = 10 * 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Caché en disco para el modo offline tras reiniciar la app (ver [FileAlertsStore]). */
    private val store: AlertsStore? = null,
    private val budget: () -> RequestBudget? = { null },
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
        val b = budget()
        val age = if (c != null) clock() - c.fetchedAtMs else 0L
        // Con presupuesto agotado (o 429 reciente) se sirve siempre la caché; si se está gastando, TTL más largo.
        if (c != null && b != null && b.exhausted()) return AlertsResult.Success(c, fromCache = true)
        if (!force && c != null && age < ttlMs * (b?.ttlFactor() ?: 1)) return AlertsResult.Success(c, fromCache = true)
        return try {
            val r = feed.fetch(communities)
            val snap = AlertsSnapshot(r.byCommunity, clock(), r.officialAvailable, r.byProvince)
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
