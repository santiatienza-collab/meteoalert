package com.meteoalert.miapp.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.meteoalert.miapp.data.Severity
import kotlin.math.cos
import kotlin.math.sin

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
        "TEMPORAL" to "WIND", "OLEAJE" to "WAVES",
    )

    fun normalize(key: String): String {
        val k = key.trim().uppercase()
        return aliases[k] ?: k
    }

    fun isKnown(key: String) = normalize(key) in known
    fun label(key: String): String = all.firstOrNull { it.key == normalize(key) }?.label ?: key.trim().lowercase().replaceFirstChar { it.uppercase() }
    fun order(key: String): Int = all.indexOfFirst { it.key == normalize(key) }.let { if (it < 0) all.size else it }

    // --- Dibujo (hilo de UI; objetos reutilizados) ---
    private object Gfx {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    val p = Path()
    val rf = RectF()
    }

    /** Dibuja la silueta de [key] centrada en (cx, cy) dentro de un cuadrado de lado [size] px, con color [fg]. */
    fun draw(c: Canvas, key: String, cx: Float, cy: Float, size: Float, fg: Int) {
        val fill = Gfx.fill; val line = Gfx.line; val txt = Gfx.txt; val p = Gfx.p; val rf = Gfx.rf
        val r = size / 2f
        fill.color = fg; line.color = fg; txt.color = fg
        line.strokeWidth = r * 0.24f
        fun x(u: Float) = cx + u * r
        fun y(u: Float) = cy + u * r
        fun seg(x0: Float, y0: Float, x1: Float, y1: Float) = c.drawLine(x(x0), y(y0), x(x1), y(y1), line)
        fun cloud(dy: Float, s: Float) {
            c.drawCircle(x(-0.42f * s), y(dy + 0.08f * s), 0.34f * s * r, fill)
            c.drawCircle(x(0.02f * s), y(dy - 0.22f * s), 0.46f * s * r, fill)
            c.drawCircle(x(0.48f * s), y(dy + 0.1f * s), 0.32f * s * r, fill)
            rf.set(x(-0.7f * s), y(dy + 0.05f * s), x(0.78f * s), y(dy + 0.42f * s))
            c.drawRoundRect(rf, 0.18f * r, 0.18f * r, fill)
        }
        fun wave(yy: Float, x0: Float = -0.9f, x1: Float = 0.9f) {
            p.rewind()
            val w = (x1 - x0) / 4f
            p.moveTo(x(x0), y(yy))
            p.quadTo(x(x0 + w * 0.5f), y(yy - 0.4f), x(x0 + w), y(yy))
            p.quadTo(x(x0 + w * 1.5f), y(yy + 0.4f), x(x0 + 2 * w), y(yy))
            p.quadTo(x(x0 + w * 2.5f), y(yy - 0.4f), x(x0 + 3 * w), y(yy))
            p.quadTo(x(x0 + w * 3.5f), y(yy + 0.4f), x(x0 + 4 * w), y(yy))
            c.drawPath(p, line)
        }
        fun dot(ux: Float, uy: Float, ur: Float) = c.drawCircle(x(ux), y(uy), ur * r, fill)
        when (normalize(key)) {
            "RAIN" -> {
                cloud(-0.28f, 0.95f)
                for (i in -1..1) seg(i * 0.42f - 0.1f, 0.55f, i * 0.42f - 0.28f, 0.95f)
            }
            "STORM" -> {
                cloud(-0.42f, 0.9f)
                p.rewind()
                p.moveTo(x(0.2f), y(0.1f)); p.lineTo(x(-0.32f), y(0.62f)); p.lineTo(x(-0.02f), y(0.62f))
                p.lineTo(x(-0.2f), y(1.0f)); p.lineTo(x(0.38f), y(0.4f)); p.lineTo(x(0.08f), y(0.4f)); p.close()
                c.drawPath(p, fill)
            }
            "WIND" -> {
                p.rewind(); p.moveTo(x(-0.9f), y(-0.45f)); p.lineTo(x(0.25f), y(-0.45f))
                p.cubicTo(x(0.95f), y(-0.45f), x(0.95f), y(-1.0f), x(0.4f), y(-0.85f)); c.drawPath(p, line)
                p.rewind(); p.moveTo(x(-0.9f), y(0.0f)); p.lineTo(x(0.6f), y(0.0f))
                p.cubicTo(x(1.1f), y(0.0f), x(1.0f), y(0.6f), x(0.5f), y(0.45f)); c.drawPath(p, line)
                seg(-0.9f, 0.5f, 0.0f, 0.5f)
            }
            "FROST" -> {
                rf.set(x(-0.17f), y(-0.95f), x(0.17f), y(0.4f)); line.style = Paint.Style.STROKE
                c.drawRoundRect(rf, 0.17f * r, 0.17f * r, line)
                dot(0f, 0.58f, 0.38f)
                fill.alpha = 255; seg(0f, -0.1f, 0f, 0.5f)
                seg(0.45f, -0.7f, 0.8f, -0.7f); seg(0.45f, -0.35f, 0.8f, -0.35f); seg(0.45f, 0.0f, 0.8f, 0.0f)
            }
            "WAVES" -> { wave(-0.3f); wave(0.35f) }
            "COASTAL" -> {
                wave(-0.35f)
                p.rewind(); p.moveTo(x(-0.95f), y(0.95f)); p.lineTo(x(-0.95f), y(0.5f))
                p.quadTo(x(0f), y(0.1f), x(0.95f), y(0.5f)); p.lineTo(x(0.95f), y(0.95f)); p.close()
                c.drawPath(p, fill)
            }
            "FLOOD" -> {
                p.rewind(); p.moveTo(x(-0.75f), y(-0.05f)); p.lineTo(x(0f), y(-0.85f)); p.lineTo(x(0.75f), y(-0.05f)); p.close()
                c.drawPath(p, fill)
                rf.set(x(-0.5f), y(-0.05f), x(0.5f), y(0.4f)); c.drawRect(rf, fill)
                wave(0.78f)
            }
            "SNOW_COLD" -> {
                for (i in 0..2) {
                    val a = Math.toRadians(i * 60.0 + 90.0)
                    val dx = cos(a).toFloat() * 0.92f; val dy = sin(a).toFloat() * 0.92f
                    seg(-dx, -dy, dx, dy)
                }
                dot(0f, 0f, 0.2f)
            }
            "HEAT" -> {
                dot(0f, 0f, 0.4f)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    seg(cos(a).toFloat() * 0.65f, sin(a).toFloat() * 0.65f, cos(a).toFloat() * 0.95f, sin(a).toFloat() * 0.95f)
                }
            }
            "FOG" -> { cloud(-0.5f, 0.85f); seg(-0.85f, 0.3f, 0.6f, 0.3f); seg(-0.45f, 0.78f, 0.85f, 0.78f) }
            "DUST" -> {
                dot(-0.55f, -0.5f, 0.17f); dot(0.1f, -0.65f, 0.12f); dot(0.6f, -0.2f, 0.18f); dot(-0.15f, -0.05f, 0.2f)
                dot(-0.7f, 0.4f, 0.12f); dot(0.15f, 0.55f, 0.16f); dot(0.7f, 0.7f, 0.11f)
            }
            "UV" -> { txt.textSize = r * 1.35f; c.drawText("UV", cx, cy + r * 0.48f, txt) }
            "AIR" -> { txt.textSize = r * 1.3f; c.drawText("PM", cx, cy + r * 0.45f, txt) }
            "FIRE" -> {
                p.rewind(); p.moveTo(x(0.05f), y(-1.0f))
                p.cubicTo(x(0.15f), y(-0.55f), x(0.85f), y(-0.25f), x(0.7f), y(0.35f))
                p.cubicTo(x(0.6f), y(0.85f), x(-0.6f), y(0.9f), x(-0.7f), y(0.3f))
                p.cubicTo(x(-0.75f), y(-0.1f), x(-0.45f), y(-0.3f), x(-0.3f), y(-0.55f))
                p.cubicTo(x(-0.2f), y(-0.25f), x(-0.1f), y(-0.2f), x(0f), y(-0.25f))
                p.cubicTo(x(-0.2f), y(-0.6f), x(-0.05f), y(-0.85f), x(0.05f), y(-1.0f)); p.close()
                c.drawPath(p, fill)
            }
            "AVALANCHE" -> {
                p.rewind(); p.moveTo(x(-0.98f), y(0.85f)); p.lineTo(x(-0.32f), y(-0.7f)); p.lineTo(x(0.2f), y(0.25f))
                p.lineTo(x(0.5f), y(-0.2f)); p.lineTo(x(0.98f), y(0.85f)); p.close()
                c.drawPath(p, fill)
            }
            else -> { txt.textSize = r * 1.7f; c.drawText("!", cx, cy + r * 0.6f, txt) }
        }
        fill.alpha = 255
    }
}
