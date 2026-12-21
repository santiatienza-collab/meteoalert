package com.meteoalert.miapp.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay

/** Chip de previsión de una comunidad: icono del tiempo + texto (p. ej. «14°» o «18°/9°»). [color] = escala de temperatura. */
data class ForecastChip(val id: String, val lat: Double, val lon: Double, val iconKey: String, val text: String, val color: Int,
    /** Solo se pinta con zoom >= [minZoom] y < [maxZoom] (provincias al acercar; la comunidad desglosada al alejar). */
    val minZoom: Double = 0.0, val maxZoom: Double = 99.0, val group: String? = null)

/**
 * Un chip por comunidad (icono + temperatura). Declutter: se pintan por prioridad (la seleccionada primero) y, si chocan,
 * se prueban posiciones cercanas; si no cabe en ninguna se omite (se ve al acercar el mapa).
 */
internal class ForecastChipsOverlay : Overlay() {
    var chips: List<ForecastChip> = emptyList()
    var selectedId: String? = null
    /** Comunidad elegida: se ven sus provincias (y no su chip de comunidad) a cualquier zoom. */
    var forceGroup: String? = null
    var dark: Boolean = true
    var onTap: ((String) -> Unit)? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.LEFT; isFakeBoldText = true }
    private val rect = RectF()
    private val pt = android.graphics.Point()
    private val gp = GeoPoint(0.0, 0.0)

    private class Hit(val id: String, val rect: RectF)
    private val hits = ArrayList<Hit>()
    private val taken = ArrayList<RectF>()

    override fun draw(c: Canvas, map: MapView, shadow: Boolean) {
        if (shadow) return
        hits.clear(); taken.clear()
        if (chips.isEmpty()) return
        val dens = map.resources.displayMetrics.density
        val proj = map.projection
        val bb = map.boundingBox.increaseByScale(1.1f)
        val fg = if (dark) 0xFFFFFFFF.toInt() else 0xFF1B1B1F.toInt()
        val bg = if (dark) 0xF2182430.toInt() else 0xF5FFFFFF.toInt()
        text.textSize = 11f * dens
        val icon = 16f * dens
        val h = 24f * dens
        val pad = 5f * dens
        val zoom = map.zoomLevelDouble
        val order = chips.filter { if (forceGroup != null && it.group == forceGroup) it.minZoom > 0.0 else zoom >= it.minZoom && zoom < it.maxZoom }.sortedByDescending { it.id == selectedId }
        val placed = ArrayList<Triple<ForecastChip, RectF, Boolean>>()
        val homes = HashMap<String, Pair<Float, Float>>()
        for (ch in order) {
            if (ch.lat > bb.latNorth || ch.lat < bb.latSouth || ch.lon > bb.lonEast || ch.lon < bb.lonWest) continue
            gp.setCoords(ch.lat, ch.lon); proj.toPixels(gp, pt)
            val w = pad + icon + 2f * dens + text.measureText(ch.text) + pad
            val ax = pt.x.toFloat(); val ay = pt.y.toFloat()
            val cand = arrayOf(
                0f to 0f, 0f to -h, 0f to h, -w * 0.6f to 0f, w * 0.6f to 0f, -w * 0.6f to -h, w * 0.6f to -h, -w * 0.6f to h, w * 0.6f to h,
            )
            for ((dx, dy) in cand) {
                rect.set(ax + dx - w / 2, ay + dy - h / 2, ax + dx + w / 2, ay + dy + h / 2)
                if (rect.left < 0 || rect.right > map.width || rect.top < 0 || rect.bottom > map.height) continue
                val gap = 2f * dens
                if (taken.any { it.left - gap < rect.right && it.right + gap > rect.left && it.top - gap < rect.bottom && it.bottom + gap > rect.top }) continue
                val r = RectF(rect)
                taken += r; placed += Triple(ch, r, ch.id == selectedId); homes[ch.id] = ax to ay
                break
            }
        }
        for ((ch, r, sel) in placed) {
            // Si el chip se ha desplazado de su punto real, una marca lo indica.
            val (hx, hy) = homes[ch.id] ?: (r.centerX() to r.centerY())
            if (!r.contains(hx, hy)) {
                ring.strokeWidth = 1.2f * dens; ring.color = ch.color
                val ex = hx.coerceIn(r.left, r.right); val ey = hy.coerceIn(r.top, r.bottom)
                c.drawLine(hx, hy, ex, ey, ring)
                fill.color = ch.color; c.drawCircle(hx, hy, 3f * dens, fill)
            }
            fill.color = bg
            c.drawRoundRect(r, r.height() / 2, r.height() / 2, fill)
            ring.strokeWidth = (if (sel) 3f else 2f) * dens
            ring.color = if (sel) fg else ch.color
            c.drawRoundRect(r, r.height() / 2, r.height() / 2, ring)
            AlertIcons.draw(c, ch.iconKey, r.left + pad + icon / 2, r.centerY(), icon, fg)
            text.color = fg
            c.drawText(ch.text, r.left + pad + icon + 2f * dens, r.centerY() + text.textSize * 0.35f, text)
            hits += Hit(ch.id, RectF(r).also { it.inset(-3f * dens, -3f * dens) })
        }
    }

    override fun onSingleTapConfirmed(e: MotionEvent, map: MapView): Boolean {
        val cb = onTap ?: return false
        val h = hits.lastOrNull { it.rect.contains(e.x, e.y) } ?: return false
        cb(h.id)
        return true
    }
}
