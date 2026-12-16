package com.meteoalert.miapp.data

import kotlin.math.max
import kotlin.math.min

/**
 * Reglas de alerta a partir de la PREVISIÓN horaria de un único punto (la capital de la comunidad).
 *
 * Diagnóstico (16-12-2026, datos reales en src/test/resources/fixtures): la regla antigua marcaba ROJO por
 * visibilidad <= 200 m en UNA hora cualquiera del modelo -> 6 comunidades en rojo por niebla, mientras que los
 * avisos oficiales (MeteoAlarm/AEMET) solo tenían niebla AMARILLA en Aragón y Cataluña y ningún rojo en España.
 *
 * Principios de la recalibración:
 *  1. Persistencia: la severidad se calcula con el valor SOSTENIDO durante [Rule.minHours] horas consecutivas
 *     (el mejor valor que se mantiene todas esas horas), no con un pico puntual.
 *  2. Un punto no es una comunidad: niebla, calima y tormenta (fenómenos locales/convectivos) tienen un tope
 *     de severidad ([Rule.cap]); el ROJO de previsión solo es posible en variables físicas extremas y persistentes.
 *     El rojo "real" lo da la fuente OFICIAL (ver [AlertMerger]).
 *  3. Umbrales alineados con Meteoalerta (AEMET) / MeteoAlarm. Los umbrales oficiales dependen de la zona; aquí
 *     se usan los valores genéricos de referencia (orientativos, a contrastar con el Plan Meteoalerta vigente):
 *       - Lluvia: 15/30/60 mm en 1 h y 40/80/120 mm en 12 h (amarillo/naranja/rojo).
 *       - Rachas de viento: 70/90/120 km/h.
 *       - Temperatura máxima: 36/39/42 °C (varía por zona; Madrid 36/39/44, Sevilla 40/44/47).
 *       - Temperatura mínima: -5/-10/-15 °C.
 *       - Nevada acumulada 24 h: 5/20/30 cm.
 *       - Fenómenos costeros (altura de ola): 4/6/8 m (Mediterráneo desde ~3 m; ver aviso oficial).
 *       - Calima (polvo, Open-Meteo, µg/m³): 100/250/500. No hay umbral oficial MeteoAlarm; criterio propio.
 *       - Niebla: visibilidad < 1000 m (amarillo); el oficial exige zona extensa y varias horas.
 */
object AlertRules {
    private class Rule(
        val type: AlertType,
        val y: Double, val o: Double, val r: Double,
        val asc: Boolean,
        /** Horas consecutivas que debe sostenerse el valor. */
        val minHours: Int,
        /** Severidad máxima que puede dar la previsión (un punto no justifica más). */
        val cap: Severity = Severity.RED,
    )

    private val HEAT = Rule(AlertType.HEAT, 36.0, 39.0, 42.0, true, 2)
    private val COLD = Rule(AlertType.COLD, -5.0, -10.0, -15.0, false, 2)
    private val WIND = Rule(AlertType.WIND, 70.0, 90.0, 120.0, true, 2)
    private val RAIN_1H = Rule(AlertType.RAIN, 15.0, 30.0, 60.0, true, 1)
    private val RAIN_12H = Rule(AlertType.RAIN, 40.0, 80.0, 120.0, true, 1)
    private val SNOW_24H = Rule(AlertType.SNOW, 5.0, 20.0, 30.0, true, 1)
    private val WAVES = Rule(AlertType.WAVES, 4.0, 6.0, 8.0, true, 3)
    private val DUST = Rule(AlertType.DUST, 100.0, 250.0, 500.0, true, 3, cap = Severity.ORANGE)
    private val FOG = Rule(AlertType.FOG, 1000.0, 500.0, 200.0, false, 3, cap = Severity.YELLOW)

    private fun sev(v: Double, rule: Rule): Severity? {
        if (v.isNaN()) return null
        val s = if (rule.asc) when {
            v >= rule.r -> Severity.RED; v >= rule.o -> Severity.ORANGE; v >= rule.y -> Severity.YELLOW; else -> null
        } else when {
            v <= rule.r -> Severity.RED; v <= rule.o -> Severity.ORANGE; v <= rule.y -> Severity.YELLOW; else -> null
        }
        return s?.let { if (it.ordinal > rule.cap.ordinal) rule.cap else it }
    }

    /** Mejor valor que se mantiene [k] horas seguidas (sin NaN) y dónde empieza esa ventana. */
    private fun sustained(v: List<Double>, k: Int, asc: Boolean): Pair<Double, Int>? {
        var best = Double.NaN
        var bi = -1
        for (s in 0..v.size - k) {
            var w = if (asc) Double.POSITIVE_INFINITY else Double.NEGATIVE_INFINITY
            var ok = true
            for (j in s until s + k) {
                if (v[j].isNaN()) { ok = false; break }
                w = if (asc) min(w, v[j]) else max(w, v[j])
            }
            if (ok && (bi < 0 || (if (asc) w > best else w < best))) { best = w; bi = s }
        }
        return if (bi < 0) null else best to bi
    }

    /** Extiende desde [from] mientras se siga superando el umbral amarillo. */
    private fun episode(values: List<Double>, from: Int, y: Double, asc: Boolean): Pair<Int, Int> {
        fun ok(i: Int) = values[i].let { !it.isNaN() && (if (asc) it >= y else it <= y) }
        var s = from
        var e = from
        while (s > 0 && ok(s - 1)) s--
        while (e < values.lastIndex && ok(e + 1)) e++
        return s to e
    }

    /** Suma móvil de las [w] últimas horas (NaN cuenta 0). */
    private fun rolling(v: List<Double>, w: Int): List<Double> = v.indices.map { i ->
        (maxOf(0, i - w + 1)..i).sumOf { if (v[it].isNaN()) 0.0 else v[it] }
    }

    private fun make(
        d: HourlyData, type: AlertType, sv: Severity, title: String, detail: String, peak: Int, s: Int, e: Int,
    ): WeatherAlert {
        fun t(i: Int) = d.times.getOrElse(i) { "" }
        val shown = detail.replaceFirstChar { it.uppercase() }
        val inline = if (title.isBlank()) shown else detail.replaceFirstChar { it.lowercase() }
        return WeatherAlert(
            type, sv, shown, t(peak), t(s), t(e), AlertSource.FORECAST,
            AlertText.summary(title, inline, t(s), t(e)),
        )
    }

    private fun sustainedAlert(
        d: HourlyData, rule: Rule, values: List<Double>, title: (Double) -> String, fmt: (Double) -> String,
    ): WeatherAlert? {
        val (sv, at) = sustained(values, rule.minHours, rule.asc) ?: return null
        val severity = sev(sv, rule) ?: return null
        val (s, e) = episode(values, at, rule.y, rule.asc)
        val pi = (s..e).filter { !values[it].isNaN() }
            .let { r -> if (rule.asc) r.maxBy { values[it] } else r.minBy { values[it] } }
        return make(d, rule.type, severity, title(values[pi]), fmt(values[pi]), pi, s, e)
    }

    /** Acumulado en ventana móvil (lluvia 12 h, nieve 24 h). */
    private fun accumulatedAlert(
        d: HourlyData, rule: Rule, hourly: List<Double>, window: Int, title: String, fmt: (Double) -> String,
    ): WeatherAlert? {
        if (hourly.isEmpty()) return null
        val sums = rolling(hourly, window)
        val peak = sums.indices.maxBy { sums[it] }
        val sv = sev(sums[peak], rule) ?: return null
        val (_, e0) = episode(sums, peak, rule.y, true)
        fun wet(i: Int) = !hourly[i].isNaN() && hourly[i] > 0
        val start = (maxOf(0, peak - window + 1)..peak).firstOrNull { wet(it) } ?: peak
        val end = (peak..e0).lastOrNull { wet(it) } ?: peak
        return make(d, rule.type, sv, title, fmt(sums[peak]), peak, start, end)
    }

    fun evaluate(d: HourlyData): List<WeatherAlert> {
        val out = mutableListOf<WeatherAlert>()
        listOfNotNull(
            sustainedAlert(d, RAIN_1H, d.precipitation, { "Lluvia fuerte" }) { "hasta %.0f mm/h".format(it) },
            accumulatedAlert(d, RAIN_12H, d.precipitation, 12, "Lluvia persistente") { "%.0f mm en 12 h".format(it) },
        ).maxByOrNull { it.severity.ordinal }?.let { out += it }
        out += listOfNotNull(
            sustainedAlert(d, HEAT, d.temperature, { "Calor intenso" }) { "máxima %.0f °C".format(it) },
            sustainedAlert(d, COLD, d.temperature, { "Frío intenso" }) { "mínima %.0f °C".format(it) },
            accumulatedAlert(d, SNOW_24H, d.snowfall, 24, "Nevada") { "%.0f cm en 24 h".format(it) },
            sustainedAlert(d, WIND, d.gusts, { "Viento fuerte" }) { "rachas de %.0f km/h".format(it) },
            sustainedAlert(d, WAVES, d.waveHeight, { "Oleaje fuerte" }) { "olas de %.1f m".format(it) },
            sustainedAlert(d, DUST, d.dust, { "Calima" }) { "polvo %.0f µg/m³".format(it) },
            sustainedAlert(d, FOG, d.visibility, { if (it < 200) "Niebla densa" else "Niebla" }) {
                "visibilidad mínima %.0f m".format(it)
            },
            storm(d),
        )
        return out.sortedByDescending { it.severity.ordinal }
    }

    /**
     * Tormenta (WMO 95/96/99). Amarillo: tormenta puntual; naranja: granizo (96/99) o >= 3 h seguidas.
     * Nunca rojo desde previsión de un punto (el aviso rojo es solo oficial).
     */
    private fun storm(d: HourlyData): WeatherAlert? {
        val code = d.weatherCode
        val hits = code.indices.filter { !code[it].isNaN() && code[it] >= 95.0 }
        if (hits.isEmpty()) return null
        val worst = hits.maxBy { code[it] }
        val (st, en) = episode(code, worst, 95.0, true)
        val hail = code[worst] >= 96.0
        val s = if (hail || en - st + 1 >= 3) Severity.ORANGE else Severity.YELLOW
        val label = if (hail) "Tormenta con granizo" else "Tormenta eléctrica"
        return make(d, AlertType.STORM, s, "", label, worst, st, en)
    }
}
