package com.meteoalert.miapp.data

/** Umbrales (amarillo, naranja, rojo). Orientativos; el feeds-agent los calibrará con avisos oficiales. */
object AlertRules {
    private fun sev(v: Double, y: Double, o: Double, r: Double, ascending: Boolean): Severity? {
        if (v.isNaN()) return null
        return if (ascending) when { v >= r -> Severity.RED; v >= o -> Severity.ORANGE; v >= y -> Severity.YELLOW; else -> null }
        else when { v <= r -> Severity.RED; v <= o -> Severity.ORANGE; v <= y -> Severity.YELLOW; else -> null }
    }

    private fun peak(values: List<Double>, times: List<String>, max: Boolean = true): Pair<Double, String>? {
        val idx = values.indices.filter { !values[it].isNaN() }
        if (idx.isEmpty()) return null
        val i = if (max) idx.maxBy { values[it] } else idx.minBy { values[it] }
        return values[i] to times.getOrElse(i) { "" }
    }

    fun evaluate(d: HourlyData): List<WeatherAlert> {
        val out = mutableListOf<WeatherAlert>()
        fun add(t: AlertType, v: Pair<Double, String>?, y: Double, o: Double, r: Double, asc: Boolean, fmt: (Double) -> String) {
            v ?: return
            sev(v.first, y, o, r, asc)?.let { out += WeatherAlert(t, it, fmt(v.first), v.second) }
        }
        add(AlertType.RAIN, peak(d.precipitation, d.times), 15.0, 30.0, 60.0, true) { "Hasta %.0f mm/h".format(it) }
        add(AlertType.HEAT, peak(d.temperature, d.times), 36.0, 39.0, 42.0, true) { "Máxima %.0f °C".format(it) }
        add(AlertType.COLD, peak(d.temperature, d.times, max = false), -5.0, -10.0, -15.0, false) { "Mínima %.0f °C".format(it) }
        add(AlertType.SNOW, peak(d.snowfall, d.times), 1.0, 2.0, 4.0, true) { "Hasta %.1f cm/h".format(it) }
        add(AlertType.WIND, peak(d.gusts, d.times), 70.0, 90.0, 120.0, true) { "Rachas de %.0f km/h".format(it) }
        add(AlertType.WAVES, peak(d.waveHeight, d.times), 3.0, 4.0, 6.0, true) { "Olas de %.1f m".format(it) }
        add(AlertType.DUST, peak(d.dust, d.times), 50.0, 100.0, 200.0, true) { "Polvo %.0f µg/m³".format(it) }
        add(AlertType.FOG, peak(d.visibility, d.times, max = false), 1000.0, 500.0, 200.0, false) { "Visibilidad %.0f m".format(it) }
        // Tormenta: códigos WMO 95 (tormenta), 96/99 (con granizo)
        val hits = d.weatherCode.indices.filter { d.weatherCode[it] >= 95.0 }
        if (hits.isNotEmpty()) {
            val worst = hits.maxBy { d.weatherCode[it] }
            val s = if (d.weatherCode[worst] >= 96.0) Severity.RED else Severity.ORANGE
            out += WeatherAlert(
                AlertType.STORM, s,
                if (s == Severity.RED) "Tormenta con granizo" else "Tormenta eléctrica",
                d.times.getOrElse(hits.first()) { "" },
            )
        }
        return out.sortedByDescending { it.severity.ordinal }
    }
}
