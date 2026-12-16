package com.meteoalert.miapp.data

/** Zona costera oficial de AEMET (Meteoalerta) con un punto representativo EN EL MAR. */
data class SeaZone(val name: String, val community: String?, val point: Pair<Double, Double>)

/**
 * Zonas costeras oficiales de MeteoAlarm/AEMET (EMMA_ID ES840..ES890; nombres «Costa - ...» tal como los publica el feed
 * real del 2026-12-16) -> punto de mar. El feed NO trae geometría (sin polygon/circle, solo areaDesc + geocode EMMA_ID), así que
 * cada punto está elegido a mano a 10-30 km de la costa del tramo que da nombre a la zona (coordenadas geográficas del tramo
 * conocidas, no dato oficial) y se valida en test: fuera de todo polígono de ccaa.geojson y de cajas de Portugal/Francia/Africa,
 * y con wave_height no nulo en la API marine (curl 2026-12-16).
 */
object SeaZones {
    private fun z(n: String, c: String, lat: Double, lon: Double) = SeaZone(n, c, lat to lon)

    val all: Map<Int, SeaZone> = mapOf(
        840 to z("Gipuzkoa litoral", "PVA", 43.45, -1.95),
        841 to z("Bizkaia litoral", "PVA", 43.62, -2.80),
        842 to z("Litoral cántabro", "CNT", 43.65, -3.90),
        843 to z("Litoral oriental asturiano", "AST", 43.65, -5.10),
        844 to z("Litoral occidental asturiano", "AST", 43.80, -6.20),
        845 to z("A Mariña", "GAL", 43.80, -7.35),
        846 to z("Noroeste de A Coruña", "GAL", 43.85, -8.10),
        847 to z("Oeste de A Coruña", "GAL", 43.35, -9.55),
        848 to z("Suroeste de A Coruña", "GAL", 42.75, -9.40),
        849 to z("Rías Baixas", "GAL", 42.25, -9.10),
        850 to z("Miño de Pontevedra", "GAL", 42.00, -9.10),
        851 to z("Litoral de Huelva", "AND", 36.95, -6.95),
        852 to z("Litoral gaditano", "AND", 36.45, -6.55),
        853 to z("Estrecho", "AND", 35.96, -5.72),
        854 to z("Sol y Guadalhorce", "AND", 36.40, -4.60),
        855 to z("Axarquía", "AND", 36.50, -4.00),
        856 to z("Costa granadina", "AND", 36.50, -3.50),
        857 to z("Poniente y Almería capital", "AND", 36.60, -2.70),
        858 to z("Levante almeriense", "AND", 37.00, -1.50),
        859 to z("Lorca y Águilas", "MUR", 37.25, -1.55),
        860 to z("Campo de Cartagena y Mazarrón", "MUR", 37.40, -1.00),
        861 to z("Litoral sur de Alicante", "VAL", 37.90, -0.45),
        862 to z("Litoral norte de Alicante", "VAL", 38.55, 0.35),
        863 to z("Litoral sur de Valencia", "VAL", 39.05, 0.10),
        864 to z("Litoral norte de Valencia", "VAL", 39.55, 0.05),
        865 to z("Litoral sur de Castellón", "VAL", 39.95, 0.20),
        866 to z("Litoral norte de Castellón", "VAL", 40.40, 0.80),
        867 to z("Litoral sur de Tarragona", "CAT", 40.55, 1.10),
        868 to z("Litoral norte de Tarragona", "CAT", 40.95, 1.45),
        869 to z("Litoral de Barcelona", "CAT", 41.30, 2.40),
        870 to z("Litoral sur de Girona", "CAT", 41.65, 3.15),
        871 to z("Ceuta", "CEU", 36.00, -5.30),
        872 to z("Melilla", "MEL", 35.35, -2.70),
        873 to z("Ibiza y Formentera", "BAL", 38.50, 1.45),
        874 to z("Sur de Mallorca", "BAL", 39.32, 2.55),
        875 to z("Sierra de Tramontana", "BAL", 40.00, 2.45),
        876 to z("Norte y nordeste de Mallorca", "BAL", 40.10, 3.45),
        877 to z("Levante mallorquín", "BAL", 39.60, 3.70),
        878 to z("Menorca", "BAL", 40.25, 4.25),
        879 to z("El Hierro", "CAN", 27.45, -18.00),
        880 to z("Oeste de La Palma", "CAN", 28.65, -18.20),
        881 to z("Este de La Palma", "CAN", 28.65, -17.50),
        882 to z("La Gomera", "CAN", 28.05, -17.55),
        883 to z("Norte de Tenerife", "CAN", 28.65, -16.55),
        884 to z("Área metropolitana de Tenerife", "CAN", 28.50, -16.00),
        885 to z("Este, sur y oeste de Tenerife", "CAN", 27.85, -16.60),
        886 to z("Este, sur y oeste de Gran Canaria", "CAN", 27.50, -15.50),
        887 to z("Norte de Gran Canaria", "CAN", 28.40, -15.60),
        888 to z("Fuerteventura", "CAN", 28.30, -13.60),
        889 to z("Lanzarote", "CAN", 28.90, -13.15),
        890 to z("Ampurdán", "CAT", 42.20, 3.55),
    )

    fun byEmma(emma: String): SeaZone? = emma.removePrefix("ES").toIntOrNull()?.let(all::get)

    /** Punto de mar de respaldo para una zona costera sin tabla: el primero de la comunidad (siempre en agua). */
    fun fallback(community: String): Pair<Double, Double>? = SeaPoints.byCommunity[community]?.firstOrNull()
}
