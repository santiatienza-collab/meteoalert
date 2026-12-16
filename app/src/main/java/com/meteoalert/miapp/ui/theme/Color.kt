package com.meteoalert.miapp.ui.theme

import androidx.compose.ui.graphics.Color

/** Colores de severidad: fondo suave + texto oscuro/claro con contraste AA (>= 4.5:1). */
data class SeverityColors(val container: Color, val onContainer: Color, val accent: Color)

val SeverityYellowLight = SeverityColors(Color(0xFFFFF0B3), Color(0xFF4A3800), Color(0xFFF9A825))
val SeverityOrangeLight = SeverityColors(Color(0xFFFFDCBE), Color(0xFF5A2800), Color(0xFFE65100))
val SeverityRedLight = SeverityColors(Color(0xFFFFD6D2), Color(0xFF780010), Color(0xFFC62828))
val SeverityYellowDark = SeverityColors(Color(0xFF4D3E00), Color(0xFFFFE9A0), Color(0xFFFFCA28))
val SeverityOrangeDark = SeverityColors(Color(0xFF5F2D00), Color(0xFFFFD9B8), Color(0xFFFFA040))
val SeverityRedDark = SeverityColors(Color(0xFF7A1018), Color(0xFFFFDAD6), Color(0xFFFF8A80))

val BluePrimaryLight = Color(0xFF0B5DA8)
val BluePrimaryDark = Color(0xFFA5C8FF)
