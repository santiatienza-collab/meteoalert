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
        AlertType.SNOW_COLD -> listOf("Abrígate por capas; protege manos, cabeza y cara.", "Lleva cadenas, conduce despacio y consulta las carreteras en la DGT (011, infocar.dgt.es).", "Cuidado con el hielo; atiende a mayores y personas vulnerables.")
        AlertType.DUST -> listOf("Reduce el ejercicio al aire libre.", "Cierra ventanas; usa mascarilla si tienes problemas respiratorios.", "Conduce con precaución por la baja visibilidad.")
        AlertType.FROST -> listOf("Protege plantas, tuberías y grifos exteriores.", "Abrígate y cuida a mayores y mascotas.", "Aceras y parabrisas pueden estar helados.")
        AlertType.HEATWAVE -> listOf("Hidrátate y refréscate varias veces al día.", "Evita el esfuerzo en las horas centrales.", "Atiende a mayores, niños y personas con enfermedades crónicas.")
        AlertType.FEELS_LIKE -> listOf("La sensación real es más extrema que el termómetro: adapta tu ropa y actividad.", "Limita el tiempo al aire libre.", "Atiende a mayores y niños.")
        AlertType.HAIL -> listOf("Resguarda el coche bajo cubierto.", "Aléjate de ventanas y claraboyas.", "No te quedes al aire libre.")
        AlertType.UV -> listOf("Usa protector solar, gafas y gorra.", "Evita el sol de 12 a 16 h.", "Protege especialmente a niños.")
        AlertType.AIR -> listOf("Calidad del aire baja por partículas en suspensión (PM10, PM2,5) u ozono: reduce el ejercicio intenso al aire libre.", "Personas con asma o problemas cardiacos: extrema la precaución.", "Ventila a horas de menos tráfico.")
        AlertType.FIRE -> listOf("No hagas fuego ni uses maquinaria en el monte.", "No tires colillas ni cristales.", "Ante un incendio, llama al 112 y sigue las indicaciones.")
        AlertType.FLOOD -> listOf("Evita ríos, ramblas y zonas inundables.", "Nunca cruces una vía inundada.", "Ante una crecida, sube a zonas altas y llama al 112.")
        AlertType.SWELL -> listOf("Olas grandes pueden llegar sin viento local: evita rocas y espigones.", "No pesques ni practiques deportes náuticos.", "Vigila a los niños en la orilla.")
        AlertType.AVALANCHE -> listOf("Evita la montaña fuera de pista.", "Consulta el boletín de aludes oficial.", "Si vas, lleva ARVA, pala y sonda.")
        AlertType.OTHER -> listOf("Consulta el aviso oficial de AEMET.", "Sigue las indicaciones de Protección Civil (112).", "Mantente informado.")
    }
}
