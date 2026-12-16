package com.meteoalert.miapp.map

import com.meteoalert.miapp.data.Severity

/** Temperatura puntual para pintar en el mapa. */
data class TempMarker(val lat: Double, val lon: Double, val celsius: Double)

/** Alerta agregada por comunidad. */
data class CommunityAlert(
    val id: String,
    val name: String,
    val lat: Double,
    val lon: Double,
    val severity: Severity,
)

/** Color ARGB (azul -> rojo) para una temperatura. Lógica pura, testeable. */
object TempScale {
    private val stops = listOf(
        -10.0 to 0xFF3949AB.toInt(), 0.0 to 0xFF1E88E5.toInt(), 10.0 to 0xFF26C6DA.toInt(),
        18.0 to 0xFF66BB6A.toInt(), 25.0 to 0xFFFDD835.toInt(), 32.0 to 0xFFFB8C00.toInt(),
        40.0 to 0xFFD32F2F.toInt(),
    )

    fun color(c: Double): Int {
        if (c.isNaN()) return 0xFF9E9E9E.toInt()
        if (c <= stops.first().first) return stops.first().second
        if (c >= stops.last().first) return stops.last().second
        val i = stops.indexOfLast { it.first <= c }
        val (t0, c0) = stops[i]
        val (t1, c1) = stops[i + 1]
        val f = ((c - t0) / (t1 - t0)).toFloat()
        fun ch(s: Int): Int {
            val a = c0 shr s and 0xFF
            val b = c1 shr s and 0xFF
            return (a + (b - a) * f).toInt()
        }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}

fun severityColor(s: Severity): Int = when (s) {
    Severity.YELLOW -> 0xFFFBC02D.toInt()
    Severity.ORANGE -> 0xFFF57C00.toInt()
    Severity.RED -> 0xFFD32F2F.toInt()
}
