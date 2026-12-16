package com.meteoalert.miapp.map

/** Avisos marinos: se dibujan siempre en el mar, nunca agrupados con los de tierra. */
object MarineAlerts {
    fun isMarine(key: String): Boolean = AlertIcons.normalize(key).let { it == "WAVES" || it == "COASTAL" }

    /**
     * Devuelve las alertas con los marinos colocados en el mar: sin lat/lon (o con un punto que cae en tierra, si se pasan [shapes])
     * se sustituyen por los puntos de [CoastalFallback] de su comunidad; en comunidades de interior se descartan.
     */
    fun resolve(alerts: List<MapAlert>, shapes: List<CommunityShape>? = null): List<MapAlert> = alerts.flatMap { a ->
        if (!isMarine(a.typeKey)) return@flatMap listOf(a)
        val onLand = a.lat != null && a.lon != null && shapes != null && CommunityShapes.hit(shapes, a.lat, a.lon) != null
        if (a.lat != null && a.lon != null && !onLand) listOf(a)
        else CoastalFallback.points[a.communityId].orEmpty().map { (la, lo) -> a.copy(lat = la, lon = lo) }
    }
}

/** Un punto (o dos) de mar frente a la costa de cada comunidad costera: (lat, lon). Interior = sin entrada. */
object CoastalFallback {
    val points: Map<String, List<Pair<Double, Double>>> = mapOf(
        "GAL" to listOf(42.6 to -9.6, 43.8 to -7.6),
        "AST" to listOf(43.8 to -5.8),
        "CNT" to listOf(43.7 to -3.9),
        "PVA" to listOf(43.6 to -2.8),
        "CAT" to listOf(41.2 to 2.6),
        "VAL" to listOf(39.4 to 0.1),
        "MUR" to listOf(37.4 to -0.5),
        "AND" to listOf(36.5 to -6.7, 36.5 to -4.5),
        "BAL" to listOf(39.95 to 3.7),
        "CAN" to listOf(28.8 to -15.8),
        "CEU" to listOf(36.0 to -5.35),
        "MEL" to listOf(35.4 to -2.9),
    )
}
