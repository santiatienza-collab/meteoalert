package com.meteoalert.miapp.data

/** Consejos cortos de autoprotección por tipo de alerta. */
object SafetyAdvice {
    fun forType(t: AlertType): List<String> = when (t) {
        AlertType.RAIN -> listOf("Evita cauces, barrancos y zonas inundables.", "No cruces tramos anegados a pie ni en coche.", "Reduce la velocidad y aumenta la distancia.")
        AlertType.STORM -> listOf("Resguárdate en un edificio, lejos de ventanas.", "Evita árboles aislados, cumbres y el agua.", "Desenchufa aparatos sensibles.")
        AlertType.HEAT -> listOf("Bebe agua con frecuencia aunque no tengas sed.", "Evita el sol y el ejercicio entre las 12 y las 18 h.", "Nunca dejes a personas o mascotas en un coche.")
        AlertType.FOG -> listOf("Conduce despacio con luces antiniebla.", "Aumenta la distancia de seguridad.", "Pospón el viaje si no es imprescindible.")
        AlertType.WIND -> listOf("Asegura objetos en balcones y terrazas.", "Aléjate de árboles, andamios y cornisas.", "Extrema la precaución al conducir vehículos altos.")
        AlertType.WAVES -> listOf("No te acerques a espigones ni acantilados.", "Evita la navegación y el baño en el mar.", "Sigue las indicaciones de los socorristas.")
        AlertType.SNOW -> listOf("Lleva cadenas y consulta el estado de las carreteras.", "Abrígate por capas y evita desplazamientos innecesarios.", "Cuidado con el hielo en aceras.")
        AlertType.COLD -> listOf("Abrígate bien y protege manos, cabeza y cara.", "Ventila la calefacción con seguridad (monóxido).", "Atiende a mayores y personas vulnerables.")
        AlertType.DUST -> listOf("Reduce el ejercicio al aire libre.", "Cierra ventanas; usa mascarilla si tienes problemas respiratorios.", "Conduce con precaución por la baja visibilidad.")
    }
}
