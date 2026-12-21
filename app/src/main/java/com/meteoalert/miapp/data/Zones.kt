package com.meteoalert.miapp.data

/** Punto de muestreo dentro de una comunidad (capitales de provincia, montaña, costa). Misma lista que docs/app/zones.json. */
data class Zone(val id: String, val community: String, val name: String, val lat: Double, val lon: Double, val province: String = name) {
    val provinceId: String get() = Provinces.id(community, province)
}

/** Provincia: punto = primera zona listada (la capital). Solo hay provincias «propias» en comunidades con más de una. */
data class Province(val id: String, val name: String, val community: String, val lat: Double, val lon: Double)

object Provinces {
    fun id(community: String, name: String) = "$community/$name"

    /** Todas las provincias de comunidades con 2 o más; en comunidades de una sola provincia no se duplica la comunidad. */
    val all: List<Province> by lazy {
        Zones.all.groupBy { it.community }.filter { (_, l) -> l.map { it.province }.distinct().size > 1 }.flatMap { (c, l) ->
            l.groupBy { it.province }.map { (p, zs) -> Province(id(c, p), p, c, zs.first().lat, zs.first().lon) }
        }
    }

    fun ofCommunity(c: String) = all.filter { it.community == c }
    fun byId(id: String) = all.firstOrNull { it.id == id }
}

object Zones {
    val all: List<Zone> = listOf(
        Zone("AND-00", "AND", "Sevilla", 37.39, -5.99, "Sevilla"),
        Zone("AND-01", "AND", "Málaga", 36.72, -4.42, "Málaga"),
        Zone("AND-02", "AND", "Granada", 37.18, -3.6, "Granada"),
        Zone("AND-03", "AND", "Almería", 36.84, -2.46, "Almería"),
        Zone("AND-04", "AND", "Jaén", 37.77, -3.79, "Jaén"),
        Zone("AND-05", "AND", "Córdoba", 37.89, -4.78, "Córdoba"),
        Zone("AND-06", "AND", "Cádiz", 36.53, -6.29, "Cádiz"),
        Zone("AND-07", "AND", "Huelva", 37.26, -6.95, "Huelva"),
        Zone("ARA-08", "ARA", "Zaragoza", 41.65, -0.88, "Zaragoza"),
        Zone("ARA-09", "ARA", "Huesca", 42.14, -0.41, "Huesca"),
        Zone("ARA-10", "ARA", "Teruel", 40.34, -1.11, "Teruel"),
        Zone("AST-11", "AST", "Oviedo", 43.36, -5.85, "Asturias"),
        Zone("AST-12", "AST", "Gijón", 43.53, -5.66, "Asturias"),
        Zone("AST-13", "AST", "Cangas de Onís", 43.35, -5.13, "Asturias"),
        Zone("BAL-14", "BAL", "Palma", 39.57, 2.65, "Illes Balears"),
        Zone("BAL-15", "BAL", "Ibiza", 38.91, 1.43, "Illes Balears"),
        Zone("BAL-16", "BAL", "Mahón", 39.89, 4.26, "Illes Balears"),
        Zone("CAN-17", "CAN", "Las Palmas", 28.12, -15.43, "Las Palmas"),
        Zone("CAN-18", "CAN", "Santa Cruz de Tenerife", 28.47, -16.25, "Santa Cruz de Tenerife"),
        Zone("CAN-19", "CAN", "Santa Cruz de La Palma", 28.68, -17.76, "Santa Cruz de Tenerife"),
        Zone("CNT-20", "CNT", "Santander", 43.46, -3.81, "Cantabria"),
        Zone("CNT-21", "CNT", "Reinosa", 43.0, -4.14, "Cantabria"),
        Zone("CLM-22", "CLM", "Toledo", 39.86, -4.03, "Toledo"),
        Zone("CLM-23", "CLM", "Albacete", 38.99, -1.86, "Albacete"),
        Zone("CLM-24", "CLM", "Ciudad Real", 38.99, -3.93, "Ciudad Real"),
        Zone("CLM-25", "CLM", "Cuenca", 40.07, -2.13, "Cuenca"),
        Zone("CLM-26", "CLM", "Guadalajara", 40.63, -3.17, "Guadalajara"),
        Zone("CYL-27", "CYL", "Valladolid", 41.65, -4.72, "Valladolid"),
        Zone("CYL-28", "CYL", "León", 42.6, -5.57, "León"),
        Zone("CYL-29", "CYL", "Burgos", 42.34, -3.7, "Burgos"),
        Zone("CYL-30", "CYL", "Salamanca", 40.97, -5.66, "Salamanca"),
        Zone("CYL-31", "CYL", "Soria", 41.76, -2.47, "Soria"),
        Zone("CYL-32", "CYL", "Segovia", 40.95, -4.12, "Segovia"),
        Zone("CYL-33", "CYL", "Ávila", 40.66, -4.7, "Ávila"),
        Zone("CYL-34", "CYL", "Zamora", 41.5, -5.75, "Zamora"),
        Zone("CYL-35", "CYL", "Palencia", 42.01, -4.53, "Palencia"),
        Zone("CAT-36", "CAT", "Barcelona", 41.39, 2.17, "Barcelona"),
        Zone("CAT-37", "CAT", "Girona", 41.98, 2.82, "Girona"),
        Zone("CAT-38", "CAT", "Lleida", 41.62, 0.62, "Lleida"),
        Zone("CAT-39", "CAT", "Tarragona", 41.12, 1.25, "Tarragona"),
        Zone("VAL-40", "VAL", "Valencia", 39.47, -0.38, "Valencia"),
        Zone("VAL-41", "VAL", "Alicante", 38.35, -0.48, "Alicante"),
        Zone("VAL-42", "VAL", "Castellón", 39.99, -0.04, "Castellón"),
        Zone("EXT-43", "EXT", "Badajoz", 38.88, -6.97, "Badajoz"),
        Zone("EXT-44", "EXT", "Cáceres", 39.47, -6.37, "Cáceres"),
        Zone("GAL-45", "GAL", "A Coruña", 43.37, -8.4, "A Coruña"),
        Zone("GAL-46", "GAL", "Santiago", 42.88, -8.54, "A Coruña"),
        Zone("GAL-47", "GAL", "Lugo", 43.01, -7.56, "Lugo"),
        Zone("GAL-48", "GAL", "Ourense", 42.34, -7.86, "Ourense"),
        Zone("GAL-49", "GAL", "Vigo", 42.24, -8.72, "Pontevedra"),
        Zone("MAD-50", "MAD", "Madrid", 40.42, -3.7, "Madrid"),
        Zone("MAD-51", "MAD", "Sierra de Guadarrama", 40.78, -4.03, "Madrid"),
        Zone("MUR-52", "MUR", "Murcia", 37.98, -1.13, "Murcia"),
        Zone("MUR-53", "MUR", "Cartagena", 37.6, -0.99, "Murcia"),
        Zone("NAV-54", "NAV", "Pamplona", 42.82, -1.64, "Navarra"),
        Zone("NAV-55", "NAV", "Tudela", 42.06, -1.6, "Navarra"),
        Zone("PVA-56", "PVA", "Bilbao", 43.26, -2.93, "Bizkaia"),
        Zone("PVA-57", "PVA", "San Sebastián", 43.32, -1.98, "Gipuzkoa"),
        Zone("PVA-58", "PVA", "Vitoria", 42.85, -2.67, "Álava"),
        Zone("RIO-59", "RIO", "Logroño", 42.47, -2.45, "La Rioja"),
        Zone("CEU-60", "CEU", "Ceuta", 35.89, -5.32, "Ceuta"),
        Zone("MEL-61", "MEL", "Melilla", 35.29, -2.94, "Melilla"),
    )

    fun ofCommunity(id: String) = all.filter { it.community == id }
}

/**
 * Puntos de la previsión (Tiempo): comunidades + provincias de las comunidades con varias, en UNA sola petición
 * multi-punto (sin llamadas extra). Los ids de provincia son "COM/Provincia".
 */
object ForecastPoints {
    val all: List<Community> by lazy { Communities.all + Provinces.all.map { Community(it.id, it.name, it.lat, it.lon) } }

    /** Chips del mapa: provincias + comunidades de una sola provincia (sin duplicar las que se desglosan). */
    val chips: List<Community> by lazy {
        val multi = Provinces.all.map { it.community }.toSet()
        Communities.all.filter { it.id !in multi } + Provinces.all.map { Community(it.id, it.name, it.lat, it.lon) }
    }

    fun communityOf(id: String): String = Provinces.byId(id)?.community ?: id
    fun nameOf(id: String): String {
        val p = Provinces.byId(id) ?: return Communities.byId(id)?.name.orEmpty()
        return p.name + " · " + Communities.byId(p.community)?.name.orEmpty()
    }
}
