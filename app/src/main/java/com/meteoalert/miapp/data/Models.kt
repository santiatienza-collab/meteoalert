package com.meteoalert.miapp.data

enum class Severity(val label: String) { YELLOW("Precaución"), ORANGE("Peligro"), RED("Peligro extremo") }

enum class AlertType(val label: String, val emoji: String) {
    RAIN("Lluvias", "🌧️"), STORM("Tormentas", "⛈️"), HEAT("Calor", "🌡️"),
    FOG("Niebla", "🌫️"), WIND("Temporal", "💨"), WAVES("Oleaje", "🌊"),
    SNOW("Nieve", "❄️"), COLD("Frío extremo", "🥶"), DUST("Calima", "🏜️")
}

data class WeatherAlert(
    val type: AlertType,
    val severity: Severity,
    val detail: String,
    val whenIso: String,
)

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
