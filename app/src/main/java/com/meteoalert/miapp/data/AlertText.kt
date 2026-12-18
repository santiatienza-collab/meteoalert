package com.meteoalert.miapp.data

/** Texto legible de una línea para las alertas (puro, testeable). Las horas vienen como "yyyy-MM-ddTHH:mm". */
object AlertText {
    fun title(type: AlertType): String = when (type) {
        AlertType.RAIN -> "Lluvia fuerte"
        AlertType.STORM -> "Tormenta"
        AlertType.HEAT -> "Calor intenso"
        AlertType.FOG -> "Niebla"
        AlertType.WIND -> "Viento fuerte"
        AlertType.WAVES -> "Oleaje fuerte"
        AlertType.SNOW_COLD -> "Nieve y frío"
        AlertType.DUST -> "Calima"
        AlertType.FROST -> "Heladas"
        AlertType.HEATWAVE -> "Ola de calor"
        AlertType.FEELS_LIKE -> "Sensación térmica extrema"
        AlertType.HAIL -> "Granizo"
        AlertType.UV -> "Índice UV alto"
        AlertType.AIR -> "Calidad del aire mala"
        AlertType.FIRE -> "Incendios forestales"
        AlertType.FLOOD -> "Inundación"
        AlertType.SWELL -> "Mar de fondo"
        AlertType.AVALANCHE -> "Aludes"
        AlertType.OTHER -> "Otros avisos"
    }

    /**
     * Varios avisos de oleaje de una comunidad (uno por zona costera y tramo horario) se muestran como UNO: nivel más alto,
     * desde el primer inicio hasta el último fin y todas las zonas. El mapa conserva cada punto de mar por separado.
     */
    fun collapseWaves(list: List<WeatherAlert>): List<WeatherAlert> {
        val waves = list.filter { it.type == AlertType.WAVES }
        if (waves.size <= 1) return list
        val top = waves.maxOf { it.severity.ordinal }
        val first = waves.first { it.severity.ordinal == top }
        val start = waves.minOf { it.startIso }
        val end = waves.maxOf { it.endIso }
        val zones = waves.flatMap { it.zones }.distinct().sorted()
        val official = waves.any { it.source == AlertSource.OFFICIAL }
        val summary = if (!official) first.summary else {
            val color = when (first.severity) { Severity.YELLOW -> "amarillo"; Severity.ORANGE -> "naranja"; Severity.RED -> "rojo" }
            val where = when (zones.size) {
                0 -> ""
                1 -> " en ${zones[0]}"
                2 -> " en ${zones[0]} y ${zones[1]}"
                else -> " en ${zones[0]}, ${zones[1]} y ${zones.size - 2} ${if (zones.size == 3) "zona más" else "zonas más"}"
            }
            "${title(AlertType.WAVES)}: aviso $color de AEMET$where, ${range(start, end)}".trimEnd(' ', ',')
        }
        val merged = first.copy(
            startIso = start, endIso = end, zones = zones, summary = summary,
            source = if (official) AlertSource.OFFICIAL else first.source, lat = null, lon = null,
        )
        // El resumen único ocupa el lugar del primer aviso de oleaje.
        var placed = false
        return list.mapNotNull { if (it.type != AlertType.WAVES) it else if (!placed) { placed = true; merged } else null }
    }

    /** "de 02:00 a 09:00" (mismo día) o "de 21:00 (16/12) a 08:00 (17/12)". */
    fun range(startIso: String, endIso: String): String {
        val s = hm(startIso)
        val e = hm(endIso)
        if (s.isEmpty() || e.isEmpty()) return ""
        return if (startIso.take(10) == endIso.take(10)) {
            if (s == e) "a las $s" else "de $s a $e"
        } else "de $s (${dm(startIso)}) a $e (${dm(endIso)})"
    }

    fun summary(title: String, detail: String, startIso: String, endIso: String): String =
        listOf(title, detail, range(startIso, endIso)).filter { it.isNotBlank() }.joinToString(", ")

    /**
     * Nota de carreteras. HONESTA: es una estimación de la zona con modelo meteorológico, no el estado real de
     * carreteras concretas (la DGT no publica ese dato por una API sin registro usable en la app).
     */
    fun roadNote(startIso: String, endIso: String, snow: Boolean, ice: Boolean): String {
        val r = range(startIso, endIso).let { if (it.isBlank()) "" else " $it" }
        val what = when {
            snow && ice -> "Riesgo de nieve y hielo en carreteras, sobre todo en puertos y zonas altas,"
            snow -> "Posible nieve en la calzada, sobre todo en puertos y zonas altas,"
            else -> "Riesgo de hielo en carreteras, sobre todo en puertos y zonas altas,"
        }
        return "$what$r. Es una estimación de la zona con modelo meteorológico, no el estado real de cada vía. " +
            "Consulta las carreteras en la DGT: 011 · infocar.dgt.es"
    }

    private fun hm(iso: String) = if (iso.length >= 16) iso.substring(11, 16) else ""
    private fun dm(iso: String) = if (iso.length >= 10) "${iso.substring(8, 10)}/${iso.substring(5, 7)}" else ""
}
