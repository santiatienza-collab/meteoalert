package com.meteoalert.miapp.data

enum class Severity(val label: String) { YELLOW("Precaución"), ORANGE("Peligro"), RED("Peligro extremo") }

/**
 * Tipos de alerta. Los 9 primeros son los originales (WIND antes se llamaba «Temporal»; ahora «Viento»).
 * Los nuevos se añaden AL FINAL para no alterar el orden existente.
 * Fuente: O = aviso oficial (MeteoAlarm/AEMET), M = modelo (Open-Meteo); ver [AlertRules] y [MeteoAlarm.typeOf].
 */
enum class AlertType(val label: String, val emoji: String) {
    RAIN("Lluvias", "🌧️"), STORM("Tormentas", "⛈️"), HEAT("Calor", "🌡️"),
    FOG("Niebla", "🌫️"), WIND("Viento", "💨"), WAVES("Oleaje", "🌊"),
    /** Nieve + frío extremo + hielo en carretera (este último va en [WeatherAlert.roadNote]). Fusionados por petición. */
    SNOW_COLD("Nieve y frío", "❄️"), DUST("Calima", "🏜️"),

    /** M: heladas (Tmin <= 0 °C sostenida), distinta del frío extremo. */
    FROST("Heladas", "🧣"),
    /** M: >= 3 días seguidos con máxima sobre el umbral. */
    HEATWAVE("Ola de calor", "♨️"),
    /** M: sensación térmica extrema (apparent_temperature). */
    FEELS_LIKE("Sensación extrema", "🥵"),
    /** M: granizo (WMO 96/99 con inestabilidad). */
    HAIL("Granizo", "🌨️"),
    /** M: índice UV alto/muy alto/extremo. */
    UV("UV alto", "🕶️"),
    /** M: calidad del aire mala (EAQI europeo). */
    AIR("Calidad del aire", "😷"),
    /** M estimado + O: incendios forestales. El aviso oficial siempre manda. */
    FIRE("Incendios", "🔥"),
    /** M estimado (lluvia acumulada 24-48 h) + O: inundación. */
    FLOOD("Inundaciones", "🏞️"),
    /** M: mar de fondo (swell alto y de periodo largo). */
    SWELL("Mar de fondo", "🌐"),
    /** O: solo desde aviso oficial; no se calcula. */
    AVALANCHE("Aludes", "🏔️"),
    /** O: tipos de aviso MeteoAlarm sin categoría propia. */
    OTHER("Otros avisos", "⚠️"),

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
    /**
     * Nota sobre carreteras (alertas SNOW_COLD). ESTIMACIÓN de la zona con modelo meteorológico, no el estado
     * real de vías concretas; remite a la DGT. null si no aplica.
     */
    val roadNote: String? = null,
    /** Ubicación del fenómeno si no es el centro de la comunidad (oleaje/mar de fondo: punto en el MAR). */
    val lat: Double? = null,
    val lon: Double? = null,
    /** Zona concreta dentro de la comunidad (p. ej. «Málaga»); null = toda la comunidad. */
    val place: String? = null,
) {
    val advice: List<String> get() = SafetyAdvice.forType(type)
}

/** Datos horarios ya extraídos de las APIs (NaN = sin dato). Las series vacías = fuente no disponible. */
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
    val humidity: List<Double> = emptyList(),
    val apparent: List<Double> = emptyList(),
    val uv: List<Double> = emptyList(),
    val cape: List<Double> = emptyList(),
    val liftedIndex: List<Double> = emptyList(),
    val aqi: List<Double> = emptyList(),
    val pm25: List<Double> = emptyList(),
    val pm10: List<Double> = emptyList(),
    val ozone: List<Double> = emptyList(),
    val swellHeight: List<Double> = emptyList(),
    val swellPeriod: List<Double> = emptyList(),
    /** Precipitación horaria de las horas PREVIAS a times[0] (más antigua primero), p. ej. 72 h. */
    val pastPrecipitation: List<Double> = emptyList(),
    /** Diario (incluye días pasados): fechas "yyyy-MM-dd", máximas y mínimas. */
    val dailyTimes: List<String> = emptyList(),
    val dailyTmax: List<Double> = emptyList(),
    val dailyTmin: List<Double> = emptyList(),
    /** Punto de mar (celda de la API marine) donde se mide el oleaje. */
    val seaLat: Double? = null,
    val seaLon: Double? = null,
    /** Otras costas de la misma comunidad (p. ej. Andalucía Mediterráneo si la principal es Atlántico), cada una con su punto. */
    val extraSea: List<SeaCoast> = emptyList(),
)

/** Serie de mar de una costa adicional de la comunidad. */
data class SeaCoast(
    val lat: Double, val lon: Double,
    val waveHeight: List<Double>, val swellHeight: List<Double>, val swellPeriod: List<Double>,
)
