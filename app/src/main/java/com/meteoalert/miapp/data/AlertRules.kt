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
    private val COLD = Rule(AlertType.SNOW_COLD, -5.0, -10.0, -15.0, false, 2)
    private val WIND = Rule(AlertType.WIND, 70.0, 90.0, 120.0, true, 2)
    private val RAIN_1H = Rule(AlertType.RAIN, 15.0, 30.0, 60.0, true, 1)
    private val RAIN_12H = Rule(AlertType.RAIN, 40.0, 80.0, 120.0, true, 1)
    private val SNOW_24H = Rule(AlertType.SNOW_COLD, 5.0, 20.0, 30.0, true, 1)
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

    private fun List<Double>.at(i: Int): Double = getOrElse(i) { Double.NaN }

    private val FROST = Rule(AlertType.FROST, 0.0, -3.0, -8.0, false, 3, cap = Severity.ORANGE)
    private val FEELS_HOT = Rule(AlertType.FEELS_LIKE, 40.0, 44.0, 48.0, true, 3, cap = Severity.ORANGE)
    private val FEELS_COLD = Rule(AlertType.FEELS_LIKE, -10.0, -15.0, -20.0, false, 3, cap = Severity.ORANGE)
    /** UV: 6-7 alto, 8-10 muy alto, 11+ extremo (OMS). Variable física sin efecto local: el rojo se conserva. */
    private val UV = Rule(AlertType.UV, 6.0, 8.0, 11.0, true, 2)
    /** EAQI europeo: 60-79 mala, 80-99 muy mala, >= 100 extremadamente mala. */
    private val AIR = Rule(AlertType.AIR, 60.0, 80.0, 100.0, true, 3, cap = Severity.ORANGE)
    private val SWELL = Rule(AlertType.SWELL, 2.0, 3.5, 5.0, true, 3, cap = Severity.ORANGE)
    private val FIRE = Rule(AlertType.FIRE, 1.0, 2.0, 3.0, true, 3, cap = Severity.ORANGE)
    private val FLOOD_24H = Rule(AlertType.FLOOD, 70.0, 120.0, 200.0, true, 1, cap = Severity.ORANGE)
    private val FLOOD_48H = Rule(AlertType.FLOOD, 100.0, 180.0, 300.0, true, 1, cap = Severity.ORANGE)

    /** Periodo mínimo (s) para considerar mar de fondo (swell) y no simple oleaje local. */
    private const val SWELL_MIN_PERIOD = 12.0

    fun evaluate(d: HourlyData): List<WeatherAlert> {
        val out = mutableListOf<WeatherAlert>()
        listOfNotNull(
            sustainedAlert(d, RAIN_1H, d.precipitation, { "Lluvia fuerte" }) { "hasta %.0f mm/h".format(it) },
            accumulatedAlert(d, RAIN_12H, d.precipitation, 12, "Lluvia persistente") { "%.0f mm en 12 h".format(it) },
        ).maxByOrNull { it.severity.ordinal }?.let { out += it }
        val heat = sustainedAlert(d, HEAT, d.temperature, { "Calor intenso" }) { "máxima %.0f °C".format(it) }
        val cold = sustainedAlert(d, COLD, d.temperature, { "Frío intenso" }) { "mínima %.0f °C".format(it) }
        val ice = ice(d)
        val snow = accumulatedAlert(d, SNOW_24H, d.snowfall, 24, "Nevada") { "%.0f cm en 24 h".format(it) }
        val snowCold = snowCold(snow, cold, ice)
        out += listOfNotNull(
            heat, snowCold,
            sustainedAlert(d, WIND, d.gusts, { "Viento fuerte" }) { "rachas de %.0f km/h".format(it) },
            sustainedAlert(d, DUST, d.dust, { "Calima" }) { "polvo %.0f µg/m³".format(it) },
            sustainedAlert(d, FOG, d.visibility, { if (it < 200) "Niebla densa" else "Niebla" }) {
                "visibilidad mínima %.0f m".format(it)
            },
            storm(d),
            hail(d),
        )
        // Nuevas alertas de modelo. Las que se solapan con frío/calor intensos se omiten para no duplicar.
        if (snowCold == null) sustainedAlert(d, FROST, d.temperature, { "Helada" }) { "mínima %.0f °C".format(it) }?.let { out += it }
        if (heat == null && snowCold == null) {
            (sustainedAlert(d, FEELS_HOT, d.apparent, { "Sensación térmica extrema" }) { "sensación de %.0f °C".format(it) }
                ?: sustainedAlert(d, FEELS_COLD, d.apparent, { "Sensación térmica extrema" }) { "sensación de %.0f °C".format(it) })
                ?.let { out += it }
        }
        out += listOfNotNull(
            heatwave(d), uv(d), air(d), fire(d), flood(d),
        )
        // Oleaje/mar de fondo: ubicación en el punto de MAR que devolvió la API marine (una alerta por costa).
        fun sea(x: HourlyData, lat: Double?, lon: Double?) = listOfNotNull(
            sustainedAlert(x, WAVES, x.waveHeight, { "Oleaje fuerte" }) { "olas de %.1f m".format(it) },
            sustainedAlert(x, SWELL, swellSeries(x), { "Mar de fondo" }) {
                "olas de fondo de %.1f m y periodo largo (>= %.0f s)".format(it, SWELL_MIN_PERIOD)
            },
        ).map { if (lat != null) it.copy(lat = lat, lon = lon) else it }
        val located = out + sea(d, d.seaLat, d.seaLon) + d.extraSea.flatMap { c ->
            sea(d.copy(waveHeight = c.waveHeight, swellHeight = c.swellHeight, swellPeriod = c.swellPeriod), c.lat, c.lon)
        }
        return located.sortedByDescending { it.severity.ordinal }
    }

    /**
     * Fusiona nieve acumulada, frío intenso y hielo en carretera en UN aviso «Nieve y frío»: severidad = la mayor
     * de los componentes, resumen con las causas, y `roadNote` (estimación + DGT) con el rango del episodio de hielo.
     * Evita avisos casi duplicados por comunidad (las heladas simples solo salen si no hay ninguno de estos).
     */
    private fun snowCold(snow: WeatherAlert?, cold: WeatherAlert?, ice: WeatherAlert?): WeatherAlert? {
        val parts = listOfNotNull(
            snow?.let { "nieve: ${it.detail.replaceFirstChar { c -> c.lowercase() }}" },
            cold?.let { "frío intenso: ${it.detail.replaceFirstChar { c -> c.lowercase() }}" },
            ice?.let { "hielo en carreteras: ${it.detail.replaceFirstChar { c -> c.lowercase() }}" },
        )
        if (parts.isEmpty()) return null
        val comps = listOfNotNull(snow, cold, ice)
        val top = comps.maxBy { it.severity.ordinal } // en empate manda el primero: nieve > frío > hielo
        val start = comps.minOf { it.startIso }
        val end = comps.maxOf { it.endIso }
        val detail = parts.joinToString("; ").replaceFirstChar { it.uppercase() }
        val rs = ice?.startIso ?: start
        val re = ice?.endIso ?: end
        return WeatherAlert(
            AlertType.SNOW_COLD, top.severity, detail, top.whenIso, start, end, AlertSource.FORECAST,
            AlertText.summary("Nieve y frío", parts.joinToString("; "), start, end),
            roadNote = AlertText.roadNote(rs, re, snow = snow != null, ice = true),
        )
    }

    private fun swellSeries(d: HourlyData): List<Double> = d.swellHeight.indices.map { i ->
        val p = d.swellPeriod.at(i)
        if (p.isNaN() || p < SWELL_MIN_PERIOD) Double.NaN else d.swellHeight[i]
    }

    /**
     * Tormenta (WMO 95/96/99). Amarillo: tormenta puntual; naranja: granizo (96/99), >= 3 h seguidas o inestabilidad
     * fuerte (CAPE >= 2000 J/kg con índice de ascenso <= -4: «Tormenta severa»). Nunca rojo desde previsión de un punto.
     */
    private fun storm(d: HourlyData): WeatherAlert? {
        val code = d.weatherCode
        val hits = code.indices.filter { !code[it].isNaN() && code[it] >= 95.0 }
        if (hits.isEmpty()) return null
        val worst = hits.maxBy { code[it] }
        val (st, en) = episode(code, worst, 95.0, true)
        val hail = code[worst] >= 96.0
        val unstable = hits.any { d.cape.at(it) >= 2000.0 } && hits.any { d.liftedIndex.at(it) <= -4.0 }
        val s = if (hail || unstable || en - st + 1 >= 3) Severity.ORANGE else Severity.YELLOW
        val label = when {
            hail -> "Tormenta con granizo"
            unstable -> "Tormenta severa"
            else -> "Tormenta eléctrica"
        }
        return make(d, AlertType.STORM, s, "", label, worst, st, en)
    }

    /** Granizo: códigos 96/99. Amarillo; naranja con 99 o CAPE >= 2000 J/kg. Tope naranja. */
    private fun hail(d: HourlyData): WeatherAlert? {
        val code = d.weatherCode
        val hits = code.indices.filter { !code[it].isNaN() && code[it] >= 96.0 }
        if (hits.isEmpty()) return null
        val worst = hits.maxBy { code[it] }
        val (st, en) = episode(code, worst, 96.0, true)
        val strong = code[worst] >= 99.0 || hits.any { d.cape.at(it) >= 2000.0 }
        return make(
            d, AlertType.HAIL, if (strong) Severity.ORANGE else Severity.YELLOW, "Granizo",
            if (strong) "granizo fuerte previsto" else "posible granizo", worst, st, en,
        )
    }

    /** Nivel horario de riesgo de hielo/nieve en calzada: 0 sin riesgo, 1 posible, 2 alto (ver [ice]). */
    private fun iceLevels(d: HourlyData): List<Int> {
        val off = d.pastPrecipitation.size
        val wet = d.pastPrecipitation + d.precipitation
        val snow24 = if (d.snowfall.isEmpty()) emptyList() else rolling(d.snowfall, 24)
        return d.times.indices.map { i ->
            val t = d.temperature.at(i)
            if (t.isNaN()) return@map 0
            val code = d.weatherCode.at(i)
            val snow = snow24.at(i).let { if (it.isNaN()) 0.0 else it }
            val freezingRain = code == 56.0 || code == 57.0 || code == 66.0 || code == 67.0
            val recentWet = (i - 5..i).any { j ->
                wet.at(off + j).let { !it.isNaN() && it > 0.1 } || d.snowfall.at(j).let { !it.isNaN() && it > 0.0 }
            }
            val snowCode = code in 71.0..77.0 || code == 85.0 || code == 86.0 || code == 48.0
            when {
                freezingRain && t <= 2.0 -> 2
                snow >= 5.0 && t <= 0.0 -> 2
                t in -4.0..2.0 && (recentWet || snowCode) -> 1
                t <= 0.0 && d.humidity.at(i) >= 90.0 -> 1
                snow >= 1.0 && t <= 2.0 -> 1
                else -> 0
            }
        }
    }

    /**
     * Hielo en carreteras (ESTIMACIÓN de zona con el modelo, no estado real de vías). Episodio de >= 2 h con riesgo
     * (o 1 h de lluvia engelante). Amarillo: posible; naranja: lluvia engelante o >= 5 cm/24 h con T <= 0.
     * Rojo solo con aviso oficial rojo de nieve/hielo (lo aplica [AlertMerger]).
     */
    private fun ice(d: HourlyData): WeatherAlert? {
        val lv = iceLevels(d)
        var best: Triple<Int, Int, Int>? = null // (inicio, fin, nivel)
        var i = 0
        while (i < lv.size) {
            if (lv[i] == 0) { i++; continue }
            var e = i
            while (e + 1 < lv.size && lv[e + 1] > 0) e++
            val level = (i..e).maxOf { lv[it] }
            if (e - i + 1 >= 2 || level == 2) {
                val b = best
                if (b == null || level > b.third || (level == b.third && e - i > b.second - b.first)) best = Triple(i, e, level)
            }
            i = e + 1
        }
        val (s, e, level) = best ?: return null
        val peak = (s..e).filter { !d.temperature.at(it).isNaN() }.minBy { d.temperature[it] }
        val t = d.temperature[peak]
        val freezing = (s..e).any { d.weatherCode.at(it) in listOf(56.0, 57.0, 66.0, 67.0) }
        val detail = when {
            freezing -> "lluvia engelante prevista, mínima %.0f °C".format(t)
            level == 2 -> "nieve acumulada con helada, mínima %.0f °C".format(t)
            else -> "mínima %.0f °C con humedad o precipitación reciente (placas de hielo posibles)".format(t)
        }
        val sv = if (level == 2) Severity.ORANGE else Severity.YELLOW
        val w = make(d, AlertType.SNOW_COLD, sv, "Hielo en carreteras", detail, peak, s, e)
        return w.copy(roadNote = AlertText.roadNote(w.startIso, w.endIso, snow = false, ice = true))
    }

    /** Ola de calor: >= 3 días seguidos con Tmax >= 36 (amarillo) / >= 39 (naranja); incluye hoy o días futuros. */
    private fun heatwave(d: HourlyData): WeatherAlert? {
        val tx = d.dailyTmax
        if (tx.size < 3) return null
        val today = d.dailyTimes.indexOf(d.times.firstOrNull()?.take(10)).coerceAtLeast(0)
        var best: Triple<Int, Int, Severity>? = null
        var i = 0
        while (i < tx.size) {
            if (tx[i].isNaN() || tx[i] < 36.0) { i++; continue }
            var e = i
            while (e + 1 < tx.size && !tx[e + 1].isNaN() && tx[e + 1] >= 36.0) e++
            if (e >= today && e - i + 1 >= 3) {
                val w = (i..e - 2).maxOf { s -> minOf(tx[s], tx[s + 1], tx[s + 2]) }
                val sv = if (w >= 39.0) Severity.ORANGE else Severity.YELLOW
                val b = best
                if (b == null || sv.ordinal > b.third.ordinal || (sv == b.third && e - i > b.second - b.first)) best = Triple(i, e, sv)
            }
            i = e + 1
        }
        val (s, e, sv) = best ?: return null
        val peakT = (s..e).maxOf { tx[it] }
        val a = d.dailyTimes.getOrElse(s) { "" }
        val b = d.dailyTimes.getOrElse(e) { "" }
        fun dm(x: String) = if (x.length >= 10) "${x.substring(8, 10)}/${x.substring(5, 7)}" else ""
        val detail = "máximas de hasta %.0f °C durante %d días seguidos".format(peakT, e - s + 1)
        val peakDay = (s..e).maxBy { tx[it] }
        return WeatherAlert(
            AlertType.HEATWAVE, sv, detail.replaceFirstChar { it.uppercase() },
            d.dailyTimes.getOrElse(peakDay) { a } + "T15:00", a + "T00:00", b + "T23:00", AlertSource.FORECAST,
            "Ola de calor, $detail (del ${dm(a)} al ${dm(b)})",
        )
    }

    private fun uv(d: HourlyData): WeatherAlert? = sustainedAlert(d, UV, d.uv, {
        if (it >= 11) "Índice UV extremo" else if (it >= 8) "Índice UV muy alto" else "Índice UV alto"
    }) { "UV %.0f".format(it) }

    /** EAQI + contaminantes que superan su banda «mala» en la hora pico (PM2,5 >= 25, PM10 >= 50, O3 >= 130 µg/m³). */
    private fun air(d: HourlyData): WeatherAlert? {
        val a = sustainedAlert(d, AIR, d.aqi, { "Calidad del aire mala" }) { "índice europeo %.0f (partículas PM10/PM2,5 y ozono)".format(it) } ?: return null
        val p = d.times.indexOf(a.whenIso).takeIf { it >= 0 } ?: return a
        val parts = listOfNotNull(
            d.pm25.at(p).takeIf { !it.isNaN() && it >= 25.0 }?.let { "PM2,5 %.0f µg/m³".format(it) },
            d.pm10.at(p).takeIf { !it.isNaN() && it >= 50.0 }?.let { "PM10 %.0f µg/m³".format(it) },
            d.ozone.at(p).takeIf { !it.isNaN() && it >= 130.0 }?.let { "ozono %.0f µg/m³".format(it) },
        )
        if (parts.isEmpty()) return a
        return a.copy(detail = a.detail + " (" + parts.joinToString(", ") + ")", summary = a.summary + " (" + parts.joinToString(", ") + ")")
    }

    /**
     * Riesgo de incendio forestal ESTIMADO (el aviso oficial manda). Por hora: nivel 1 = T >= 30 °C, HR <= 35 %,
     * rachas >= 30 km/h; nivel 2 = T >= 34, HR <= 25 %, rachas >= 50; solo si en las 72 h previas cayó <= 5 mm.
     * Sostenido 3 h. Tope naranja. Sin histórico de 72 h no se emite.
     */
    private fun fire(d: HourlyData): WeatherAlert? {
        if (d.humidity.isEmpty() || d.temperature.isEmpty() || d.gusts.isEmpty()) return null
        val off = d.pastPrecipitation.size
        if (off < 72) return null
        val all = d.pastPrecipitation + d.precipitation
        val levels = d.times.indices.map { i ->
            val rain72 = (off + i - 71..off + i).sumOf { j -> all.at(j).let { if (it.isNaN()) 0.0 else it } }
            val t = d.temperature.at(i); val h = d.humidity.at(i); val g = d.gusts.at(i)
            when {
                t.isNaN() || h.isNaN() || g.isNaN() || rain72 > 5.0 -> 0.0
                t >= 34 && h <= 25 && g >= 50 -> 2.0
                t >= 30 && h <= 35 && g >= 30 -> 1.0
                else -> 0.0
            }
        }
        return sustainedAlert(d, FIRE, levels, { "Riesgo de incendio forestal (estimado)" }) {
            "condiciones secas, cálidas y ventosas sin lluvia reciente; estimación del modelo, el aviso oficial manda"
        }
    }

    /** Lluvias acumuladas 24/48 h (incluye las horas previas ya caídas). Tope naranja; el rojo es solo oficial. */
    private fun flood(d: HourlyData): WeatherAlert? {
        if (d.precipitation.isEmpty()) return null
        val off = d.pastPrecipitation.size
        val all = d.pastPrecipitation + d.precipitation
        val r24 = rolling(all, 24)
        val r48 = rolling(all, 48)
        var bestSv: Severity? = null
        var bestVal = 0.0
        var bestIdx = 0
        var bestText = ""
        for (i in off until all.size) {
            for ((rule, sums, w) in listOf(Triple(FLOOD_24H, r24, 24), Triple(FLOOD_48H, r48, 48))) {
                val sv = sev(sums[i], rule) ?: continue
                if (bestSv == null || sv.ordinal > bestSv.ordinal || (sv == bestSv && sums[i] > bestVal)) {
                    bestSv = sv; bestVal = sums[i]; bestIdx = i - off; bestText = "%.0f mm en %d h".format(sums[i], w)
                }
            }
        }
        val sv = bestSv ?: return null
        return make(d, AlertType.FLOOD, sv, "Riesgo de inundación (estimado)", bestText, bestIdx, maxOf(0, bestIdx - 11), bestIdx)
    }
}
