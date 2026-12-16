package com.meteoalert.miapp.data

/** Umbrales (amarillo, naranja, rojo). Orientativos; el feeds-agent los calibrará con avisos oficiales. */
object AlertRules {
    private fun sev(v: Double, y: Double, o: Double, r: Double, ascending: Boolean): Severity? {
        if (v.isNaN()) return null
        return if (ascending) when { v >= r -> Severity.RED; v >= o -> Severity.ORANGE; v >= y -> Severity.YELLOW; else -> null }
        else when { v <= r -> Severity.RED; v <= o -> Severity.ORANGE; v <= y -> Severity.YELLOW; else -> null }
    }

    private data class Peak(val value: Double, val i: Int)

    private fun peak(values: List<Double>, max: Boolean): Peak? {
        val idx = values.indices.filter { !values[it].isNaN() }
        if (idx.isEmpty()) return null
        val i = if (max) idx.maxBy { values[it] } else idx.minBy { values[it] }
        return Peak(values[i], i)
    }

    /** Extiende desde el pico mientras se siga superando el umbral amarillo. */
    private fun episode(values: List<Double>, from: Int, y: Double, asc: Boolean): Pair<Int, Int> {
        fun ok(i: Int) = values[i].let { !it.isNaN() && (if (asc) it >= y else it <= y) }
        var s = from; var e = from
        while (s > 0 && ok(s - 1)) s--
        while (e < values.lastIndex && ok(e + 1)) e++
        return s to e
    }

    fun evaluate(d: HourlyData): List<WeatherAlert> {
        val out = mutableListOf<WeatherAlert>()
        fun t(i: Int) = d.times.getOrElse(i) { "" }
        fun add(type: AlertType, values: List<Double>, y: Double, o: Double, r: Double, asc: Boolean, fmt: (Double) -> String) {
            val p = peak(values, asc) ?: return
            val sv = sev(p.value, y, o, r, asc) ?: return
            val (s, e) = episode(values, p.i, y, asc)
            out += WeatherAlert(type, sv, fmt(p.value), t(p.i), t(s), t(e))
        }
        add(AlertType.RAIN, d.precipitation, 15.0, 30.0, 60.0, true) { "Hasta %.0f mm/h".format(it) }
        add(AlertType.HEAT, d.temperature, 36.0, 39.0, 42.0, true) { "Máxima %.0f °C".format(it) }
        add(AlertType.COLD, d.temperature, -5.0, -10.0, -15.0, false) { "Mínima %.0f °C".format(it) }
        add(AlertType.SNOW, d.snowfall, 1.0, 2.0, 4.0, true) { "Hasta %.1f cm/h".format(it) }
        add(AlertType.WIND, d.gusts, 70.0, 90.0, 120.0, true) { "Rachas de %.0f km/h".format(it) }
        add(AlertType.WAVES, d.waveHeight, 3.0, 4.0, 6.0, true) { "Olas de %.1f m".format(it) }
        add(AlertType.DUST, d.dust, 50.0, 100.0, 200.0, true) { "Polvo %.0f µg/m³".format(it) }
        add(AlertType.FOG, d.visibility, 1000.0, 500.0, 200.0, false) { "Visibilidad %.0f m".format(it) }
        // Tormenta: códigos WMO 95 (tormenta), 96/99 (con granizo)
        val code = d.weatherCode
        val hits = code.indices.filter { !code[it].isNaN() && code[it] >= 95.0 }
        if (hits.isNotEmpty()) {
            val worst = hits.maxBy { code[it] }
            val s = if (code[worst] >= 96.0) Severity.RED else Severity.ORANGE
            val (st, en) = episode(code, worst, 95.0, true)
            out += WeatherAlert(
                AlertType.STORM, s,
                if (s == Severity.RED) "Tormenta con granizo" else "Tormenta eléctrica",
                t(worst), t(st), t(en),
            )
        }
        return out.sortedByDescending { it.severity.ordinal }
    }
}
