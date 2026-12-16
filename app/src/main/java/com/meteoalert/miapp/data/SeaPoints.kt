package com.meteoalert.miapp.data

/**
 * Puntos de MAR (en agua, cerca de costa) por comunidad costera, para evaluar el oleaje donde de verdad hay mar y
 * no en la capital (interior). Verificados con curl el 2026-12-16 (marine con wave_height no nulo) y en test contra ccaa.geojson (ninguno en tierra).
 * La API ajusta cada punto a su celda (~8 km); se usa la lat/lon de la celda devuelta para ubicar la alerta.
 * Comunidades sin entrada (Aragón, Madrid, CLM, CyL, Extremadura, Navarra, La Rioja) = interior, sin oleaje.
 */
object SeaPoints {
    val byCommunity: Map<String, List<Pair<Double, Double>>> = mapOf(
        "GAL" to listOf(Pair(43.50, -8.50), Pair(43.15, -9.40), Pair(42.20, -9.00), Pair(43.75, -7.60)),
        "CAT" to listOf(Pair(42.20, 3.50), Pair(41.30, 2.30), Pair(40.85, 1.20)),
        "CNT" to listOf(Pair(43.55, -3.80), Pair(43.55, -4.50)),
        "BAL" to listOf(Pair(39.32, 2.55), Pair(40.10, 3.45), Pair(40.25, 4.25), Pair(38.85, 1.20)),
        "AND" to listOf(Pair(36.50, -6.45), Pair(36.00, -5.65), Pair(36.55, -4.40), Pair(36.70, -2.40)),
        "PVA" to listOf(Pair(43.55, -2.95), Pair(43.50, -1.90)),
        "MUR" to listOf(Pair(37.50, -0.70), Pair(37.50, -1.30)),
        "CEU" to listOf(Pair(36.00, -5.30), Pair(35.85, -5.20)),
        "MEL" to listOf(Pair(35.35, -2.70), Pair(35.40, -2.50)),
        "CAN" to listOf(Pair(28.20, -15.35), Pair(28.55, -16.10), Pair(28.90, -13.70), Pair(27.70, -15.50)),
        "AST" to listOf(Pair(43.70, -5.85), Pair(43.65, -4.90)),
        "VAL" to listOf(Pair(39.40, -0.15), Pair(38.30, -0.35), Pair(40.30, 0.45)),
    )

    /**
     * Costa de cada punto de [byCommunity] (mismo orden). Solo importa donde una comunidad tiene dos mares distintos
     * (Andalucía: Atlántico y Mediterráneo): se evalúa y avisa una vez por costa. Resto = una sola costa ("").
     */
    val coastOf: Map<String, List<String>> = mapOf("AND" to listOf("atl", "atl", "med", "med"))

    fun coast(community: String, indexInCommunity: Int): String = coastOf[community]?.getOrNull(indexInCommunity) ?: ""

    /** Lista plana (orden estable) que se pide en UNA petición marine, y el índice de cada comunidad en ella. */
    val flat: List<Pair<String, Pair<Double, Double>>> =
        byCommunity.flatMap { (id, pts) -> pts.map { id to it } }
}
