package com.meteoalert.miapp.data

/** Temperatura actual en lote para una rejilla de puntos (una sola petición). */
class CurrentTemperatures(
    private val http: HttpGetter = OkHttpGetter(),
    private val points: List<Pair<Double, Double>> = ProvinceCapitals.all,
    private val ttlMs: Long = 10 * 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
) {
    private var cache: List<CurrentWeather>? = null
    private var at = 0L

    /** Bloqueante. Lanza FeedException; ante fallo, el llamador puede usar [lastKnown]. */
    @Synchronized
    fun fetchCurrent(force: Boolean = false): List<CurrentWeather> {
        cache?.let { if (!force && clock() - at < ttlMs) return it }
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${points.joinToString(",") { it.first.toString() }}" +
            "&longitude=${points.joinToString(",") { it.second.toString() }}" +
            "&current=temperature_2m,wind_speed_10m,weather_code&wind_speed_unit=kmh"
        val r = OpenMeteoParser.parseCurrent(withRetry(sleep = sleep) { http.get(url) })
        if (r.isEmpty()) throw FeedException(FeedError.Parse("sin datos actuales"))
        cache = r
        at = clock()
        return r
    }

    fun fetchTemperatures(force: Boolean = false): List<TempPoint> = fetchCurrent(force).map { it.toTempPoint() }

    @Synchronized
    fun lastKnown(): List<CurrentWeather>? = cache
}

/** Capitales de provincia (aprox.) y ciudades autónomas. */
object ProvinceCapitals {
    val all: List<Pair<Double, Double>> = listOf(
        42.85 to -2.67, 38.35 to -0.48, 36.84 to -2.46, 42.60 to -5.57, 40.66 to -4.70, 38.88 to -6.97,
        39.57 to 2.65, 41.39 to 2.17, 42.35 to -3.70, 39.47 to -6.37, 36.53 to -6.29, 39.99 to -0.04,
        43.46 to -3.81, 38.99 to -3.93, 37.89 to -4.78, 43.37 to -8.40, 40.07 to -2.13, 41.98 to 2.82,
        37.18 to -3.60, 40.63 to -3.17, 43.32 to -1.98, 37.26 to -6.95, 42.14 to -0.41, 37.78 to -3.79,
        28.12 to -15.43, 42.47 to -2.45, 41.62 to 0.62, 43.01 to -7.56, 40.42 to -3.70,
        36.72 to -4.42, 37.98 to -1.13, 42.82 to -1.64, 42.34 to -7.86, 43.36 to -5.85, 42.01 to -4.53,
        42.43 to -8.65, 40.95 to -5.66, 28.47 to -16.25, 40.34 to -1.11, 39.86 to -4.03, 39.47 to -0.38,
        41.65 to -4.72, 43.26 to -2.93, 41.50 to -5.75, 41.65 to -0.88, 35.89 to -5.32, 35.29 to -2.94,
    ).distinct()
}
