package com.meteoalert.miapp.data

enum class Severity(val label: String) { YELLOW("Precaución"), ORANGE("Peligro"), RED("Peligro extremo") }

enum class AlertType(val label: String, val emoji: String) {
    RAIN("Lluvias", "🌧️"), STORM("Tormentas", "⛈️"), HEAT("Calor", "🌡️"),
    FOG("Niebla", "🌫️"), WIND("Temporal", "💨"), WAVES("Oleaje", "🌊"),
    SNOW("Nieve", "❄️"), COLD("Frío extremo", "🥶"), DUST("Calima", "🏜️")
}

/** Origen del aviso: OFFICIAL (AEMET vía MeteoAlarm, manda en severidad) o FORECAST (calculado con Open-Meteo). */
enum class AlertSource { OFFICIAL, FORECAST }

data class WeatherAlert(
    val type: AlertType,
    val severity: Severity,
    val detail: String,
    /** Hora del pico. */
    val whenIso: String,
    /** Inicio/fin del episodio contiguo sobre el umbral amarillo. */
    val startIso: String = whenIso,
    val endIso: String = whenIso,
    val source: AlertSource = AlertSource.FORECAST,
    /** Una línea legible para la lista, p. ej. «Niebla densa, visibilidad mínima 80 m, de 02:00 a 09:00». */
    val summary: String = detail,
    /** Zonas oficiales afectadas (vacío en FORECAST). */
    val zones: List<String> = emptyList(),
) {
    val advice: List<String> get() = SafetyAdvice.forType(type)
}

/** Datos horarios ya extraídos de las APIs (NaN = sin dato). */
data class HourlyData(
    val times: List<String>,
    val temperature: List<Double> = emptyList(),
    val precipitation: List<Double> = emptyList(),
    val snowfall: List<Double> = emptyList(),
    val weatherCode: List<Double> = emptyList(),
    val gusts: List<Double> = emptyList(),
    val visibility: List<Double> = emptyList(),
    val waveHeight: List<Double> = emptyList(),
    val dust: List<Double> = emptyList(),
)
