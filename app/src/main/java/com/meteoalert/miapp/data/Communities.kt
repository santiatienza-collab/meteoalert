package com.meteoalert.miapp.data

/** Comunidad o ciudad autónoma con un punto representativo (aprox. capital). */
data class Community(val id: String, val name: String, val lat: Double, val lon: Double)

object Communities {
    val all: List<Community> = listOf(
        Community("AND", "Andalucía", 37.39, -5.99),
        Community("ARA", "Aragón", 41.65, -0.88),
        Community("AST", "Asturias", 43.36, -5.85),
        Community("BAL", "Illes Balears", 39.57, 2.65),
        Community("CAN", "Canarias", 28.12, -15.43),
        Community("CNT", "Cantabria", 43.46, -3.81),
        Community("CLM", "Castilla-La Mancha", 39.86, -4.03),
        Community("CYL", "Castilla y León", 41.65, -4.72),
        Community("CAT", "Cataluña", 41.39, 2.17),
        Community("VAL", "Comunitat Valenciana", 39.47, -0.38),
        Community("EXT", "Extremadura", 38.92, -6.34),
        Community("GAL", "Galicia", 42.88, -8.54),
        Community("MAD", "Comunidad de Madrid", 40.42, -3.70),
        Community("MUR", "Región de Murcia", 37.98, -1.13),
        Community("NAV", "Navarra", 42.82, -1.64),
        Community("PVA", "País Vasco", 43.26, -2.93),
        Community("RIO", "La Rioja", 42.47, -2.45),
        Community("CEU", "Ceuta", 35.89, -5.32),
        Community("MEL", "Melilla", 35.29, -2.94),
    )

    fun byId(id: String): Community? = all.firstOrNull { it.id == id }
}
