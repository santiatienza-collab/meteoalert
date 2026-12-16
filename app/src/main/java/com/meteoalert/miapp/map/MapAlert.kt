package com.meteoalert.miapp.map

import android.graphics.Canvas
import com.meteoalert.miapp.data.Severity

/**
 * Alerta para el mapa, desacoplada de data/. [typeKey] puede ser cualquier cadena (ver [AlertIcons]).
 * [lat]/[lon] = punto donde se produce (p. ej. un punto de MAR para oleaje); null = cerca del centro de la comunidad.
 */
data class MapAlert(
    val communityId: String,
    val typeKey: String,
    val severity: Severity,
    val lat: Double? = null,
    val lon: Double? = null,
)

/** Alertas de una comunidad ya filtradas y ordenadas (rojas primero, luego por tipo). */
class AlertGroup(val communityId: String, val items: List<MapAlert>) {
    val maxSeverity: Severity = items.maxOf { it.severity }
}

object AlertGrouping {
    /** Agrupa por comunidad, quita los tipos ocultos y ordena: grupos más graves/numerosos primero; dentro, severidad desc. */
    fun group(alerts: List<MapAlert>, hidden: Set<String> = emptySet()): List<AlertGroup> =
        alerts.filter { AlertIcons.normalize(it.typeKey) !in hidden }
            .groupBy { it.communityId }
            .map { (id, l) ->
                AlertGroup(id, l.distinctBy { AlertIcons.normalize(it.typeKey) to it.lat to it.lon }
                    .sortedWith(compareByDescending<MapAlert> { it.severity.ordinal }.thenBy { AlertIcons.order(it.typeKey) }))
            }
            .sortedWith(compareByDescending<AlertGroup> { it.maxSeverity.ordinal }.thenByDescending { it.items.size }.thenBy { it.communityId })

    /** Separa tierra (agrupado por comunidad) y mar (alertas sueltas con punto). Los marinos se asumen ya resueltos con [MarineAlerts.resolve]; sin punto se descartan. */
    fun split(alerts: List<MapAlert>, hidden: Set<String> = emptySet()): Pair<List<AlertGroup>, List<MapAlert>> {
        val marine = alerts.filter { MarineAlerts.isMarine(it.typeKey) && it.lat != null && it.lon != null && AlertIcons.normalize(it.typeKey) !in hidden }
            .sortedWith(compareByDescending<MapAlert> { it.severity.ordinal }.thenBy { it.communityId })
        return group(alerts.filterNot { MarineAlerts.isMarine(it.typeKey) }, hidden) to marine
    }

    /** Recuento por tipo normalizado (para la leyenda). */
    fun counts(alerts: List<MapAlert>): Map<String, Int> =
        alerts.groupBy { AlertIcons.normalize(it.typeKey) }.mapValues { (_, v) -> v.map { it.communityId }.distinct().size }
}

/** Registro de iconos por tipo; tolerante a claves desconocidas (icono genérico «!»). */
object AlertIcons {
    class Info(val key: String, val label: String)

    /** Orden de presentación (leyenda y desempate). */
    val all: List<Info> = listOf(
        Info("FLOOD", "Inundaciones"), Info("RAIN", "Lluvias"), Info("STORM", "Tormentas"), Info("WIND", "Viento"),
        Info("FROST", "Heladas"), Info("WAVES", "Oleaje"), Info("SNOW_COLD", "Nieve y frío"), Info("HEAT", "Calor"),
        Info("FOG", "Niebla"), Info("DUST", "Calima"), Info("UV", "UV"), Info("AIR", "Calidad del aire"),
        Info("FIRE", "Incendios"), Info("AVALANCHE", "Aludes"), Info("COASTAL", "Costero"),
    )
    private val known = all.map { it.key }.toSet()
    private val aliases = mapOf(
        "SNOW" to "SNOW_COLD", "COLD" to "SNOW_COLD", "ICE" to "SNOW_COLD", "FLOODS" to "FLOOD", "WILDFIRE" to "FIRE",
        "TEMPORAL" to "WIND", "OLEAJE" to "WAVES", "HEATWAVE" to "HEAT", "FEELS_LIKE" to "HEAT", "HAIL" to "STORM", "SWELL" to "WAVES",
    )

    fun normalize(key: String): String {
        val k = key.trim().uppercase()
        return aliases[k] ?: k
    }

    fun isKnown(key: String) = normalize(key) in known
    fun label(key: String): String = all.firstOrNull { it.key == normalize(key) }?.label ?: key.trim().lowercase().replaceFirstChar { it.uppercase() }
    fun order(key: String): Int = all.indexOfFirst { it.key == normalize(key) }.let { if (it < 0) all.size else it }

    /** Dibuja la silueta de [key] centrada en (cx, cy) dentro de un cuadrado de lado [size] px, con color [fg]. */
    fun draw(c: Canvas, key: String, cx: Float, cy: Float, size: Float, fg: Int) = GlyphPainter.draw(c, normalize(key), cx, cy, size, fg)
}
