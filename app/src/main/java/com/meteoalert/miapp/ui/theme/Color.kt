package com.meteoalert.miapp.ui.theme

import androidx.compose.ui.graphics.Color

/** Colores de severidad: fondo suave + texto con contraste AA (>= 4.5:1) + acento para barras/iconos. */
data class SeverityColors(val container: Color, val onContainer: Color, val accent: Color)

val SeverityYellowLight = SeverityColors(Color(0xFFFFF3C4), Color(0xFF5A4200), Color(0xFFE9B100))
val SeverityOrangeLight = SeverityColors(Color(0xFFFFE2C8), Color(0xFF6A2C00), Color(0xFFF07A1A))
val SeverityRedLight = SeverityColors(Color(0xFFFFD9D6), Color(0xFF7A0A12), Color(0xFFD93025))
val SeverityYellowDark = SeverityColors(Color(0xFF41350A), Color(0xFFFFE9A0), Color(0xFFFFCA28))
val SeverityOrangeDark = SeverityColors(Color(0xFF52280A), Color(0xFFFFD9B8), Color(0xFFFFA040))
val SeverityRedDark = SeverityColors(Color(0xFF6A141B), Color(0xFFFFDAD6), Color(0xFFFF8A80))

// Identidad: azul noche / tinta + cielo.
val Ink = Color(0xFF123A63)
val Sky = Color(0xFF2B73B0)
val HeroStartLight = Color(0xFF0F2F54)
val HeroEndLight = Color(0xFF2A6FAB)
val HeroStartDark = Color(0xFF0E2542)
val HeroEndDark = Color(0xFF1C5489)
