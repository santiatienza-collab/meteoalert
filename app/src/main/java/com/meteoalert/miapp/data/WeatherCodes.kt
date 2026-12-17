package com.meteoalert.miapp.data

/** Códigos WMO de Open-Meteo -> clave de icono (GlyphPainter) y etiqueta en español. Puro y testeable. */
object WeatherCodes {
    fun iconKey(code: Int, isDay: Boolean = true): String = when (code) {
        0, 1 -> if (isDay) "W_CLEAR" else "W_MOON"
        2 -> if (isDay) "W_PARTLY" else "W_PARTLY_NIGHT"
        3 -> "W_OVERCAST"
        45, 48 -> "W_FOG"
        in 51..57 -> "W_RAIN"
        in 61..65 -> "W_RAIN"
        66, 67 -> "W_SLEET"
        in 71..77 -> "W_SNOW"
        in 80..82 -> "W_SHOWER"
        85, 86 -> "W_SNOW"
        in 95..99 -> "W_STORM"
        else -> "W_CLOUDY"
    }

    fun label(code: Int): String = when (code) {
        0 -> "Despejado"
        1 -> "Casi despejado"
        2 -> "Parcialmente nuboso"
        3 -> "Cubierto"
        45, 48 -> "Niebla"
        51, 53, 55 -> "Llovizna"
        56, 57 -> "Llovizna helada"
        61 -> "Lluvia débil"
        63 -> "Lluvia"
        65 -> "Lluvia fuerte"
        66, 67 -> "Aguanieve"
        71, 73, 75, 77 -> "Nieve"
        80, 81, 82 -> "Chubascos"
        85, 86 -> "Chubascos de nieve"
        95 -> "Tormenta"
        96, 99 -> "Tormenta con granizo"
        else -> "Nuboso"
    }
}
