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
        AlertType.SNOW -> "Nevada"
        AlertType.COLD -> "Frío intenso"
        AlertType.DUST -> "Calima"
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

    private fun hm(iso: String) = if (iso.length >= 16) iso.substring(11, 16) else ""
    private fun dm(iso: String) = if (iso.length >= 10) "${iso.substring(8, 10)}/${iso.substring(5, 7)}" else ""
}
