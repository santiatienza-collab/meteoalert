package com.meteoalert.miapp.data

/** Temperatura actual en un punto (para pintar en el mapa). */
data class TempPoint(val lat: Double, val lon: Double, val celsius: Double)

/** Observación actual completa. */
data class CurrentWeather(
    val lat: Double, val lon: Double,
    val celsius: Double, val windKmh: Double, val weatherCode: Int,
) {
    fun toTempPoint() = TempPoint(lat, lon, celsius)
}

/** Errores tipados de las fuentes. */
sealed class FeedError(val message: String) {
    object Network : FeedError("Sin conexión con el servicio")
    object Timeout : FeedError("Tiempo de espera agotado")
    object RateLimited : FeedError("Demasiadas peticiones")
    class Http(val code: Int) : FeedError("Error del servidor ($code)")
    class Parse(detail: String) : FeedError("Datos no válidos: $detail")
}

class FeedException(val error: FeedError, cause: Throwable? = null) : Exception(error.message, cause)

/** Alertas de todas las comunidades en un instante. */
data class AlertsSnapshot(
    val byCommunity: Map<String, List<WeatherAlert>>,
    val fetchedAtMs: Long,
    /** true si los avisos OFICIALES (AEMET/MeteoAlarm) se obtuvieron en esta captura. */
    val officialAvailable: Boolean = false,
    /** Avisos calculados por provincia (id «COM/Provincia»), solo en comunidades con varias provincias. */
    val byProvince: Map<String, List<WeatherAlert>> = emptyMap(),
) {
    /** Edad de los datos en ms (para "actualizado hace X"). */
    fun ageMs(nowMs: Long = System.currentTimeMillis()): Long = (nowMs - fetchedAtMs).coerceAtLeast(0)

    fun alertsFor(id: String): List<WeatherAlert> = byCommunity[id].orEmpty()

    /** Severidad máxima por comunidad (null = sin alertas). */
    fun maxSeverity(): Map<String, Severity?> =
        byCommunity.mapValues { (_, l) -> l.maxByOrNull { it.severity.ordinal }?.severity }
}

sealed class AlertsResult {
    data class Success(val data: AlertsSnapshot, val fromCache: Boolean) : AlertsResult()

    /** [cached] = últimos datos conocidos (modo offline), si existen. */
    data class Error(val error: FeedError, val cached: AlertsSnapshot?) : AlertsResult()
}

/** Resultado de una fuente: alertas por comunidad + si incluye avisos oficiales. */
data class FeedResult(
    val byCommunity: Map<String, List<WeatherAlert>>, val officialAvailable: Boolean = false,
    val byProvince: Map<String, List<WeatherAlert>> = emptyMap(),
)
