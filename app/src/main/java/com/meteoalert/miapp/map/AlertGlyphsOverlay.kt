package com.meteoalert.miapp.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import com.meteoalert.miapp.data.Severity
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay

/** Puntos de pantalla ya ocupados por un overlay, para que otros (temperaturas) los eviten. */
internal interface PointAvoider {
    val avoidX: FloatArray
    val avoidY: FloatArray
    val avoidN: Int
}

/**
 * Iconos de alerta por tipo. Zoom bajo: una píldora por comunidad (hasta 3 iconos + «+N», color de la severidad máxima).
 * Zoom alto o comunidad seleccionada: un icono suelto por tipo (los de mar, en su punto de mar).
 */
internal class AlertGlyphsOverlay : Overlay(), PointAvoider {
    var groups: List<AlertGroup> = emptyList()
    var anchors: Map<String, Pair<Double, Double>> = emptyMap()
    var selectedId: String? = null
    /** Avisos marinos ya resueltos (con lat/lon en el mar): siempre sueltos, nunca en la píldora de la comunidad. */
    var marine: List<MapAlert> = emptyList()
    /** Alto (px) tapado arriba por controles: las píldoras no se colocan bajo ellos. */
    var topSafePx: Float = 0f
    /** Alto (px) tapado abajo (radar + navegación). */
    var bottomSafePx: Float = 0f
    var onTap: ((String) -> Unit)? = null

    override var avoidX = FloatArray(256); private set
    override var avoidY = FloatArray(256); private set
    override var avoidN = 0; private set

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFFFFFFFF.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val rect = RectF()
    private val pt = android.graphics.Point()
    private val gp = GeoPoint(0.0, 0.0)

    private class Hit(val id: String, val rect: RectF)
    private val hits = ArrayList<Hit>()
    private val taken = ArrayList<RectF>()

    private fun fg(s: Severity) = if (s == Severity.YELLOW) 0xFF3E2F00.toInt() else 0xFFFFFFFF.toInt()

    private fun addAvoid(x: Float, y: Float) {
        if (avoidN == avoidX.size) { avoidX = avoidX.copyOf(avoidN * 2); avoidY = avoidY.copyOf(avoidN * 2) }
        avoidX[avoidN] = x; avoidY[avoidN] = y; avoidN++
    }

    private fun free(r: RectF) = taken.none { RectF.intersects(it, r) }

    override fun draw(c: Canvas, map: MapView, shadow: Boolean) {
        if (shadow) return
        hits.clear(); taken.clear(); avoidN = 0
        if (groups.isEmpty() && marine.isEmpty()) return
        val dens = map.resources.displayMetrics.density * 0.9f // iconos un 10 % más pequeños
        val proj = map.projection
        val bb = map.boundingBox.increaseByScale(1.3f)
        val loose = map.zoomLevelDouble >= SPLIT_ZOOM
        stroke.strokeWidth = 1.5f * dens
        val chip = 30f * dens

        val sea = clusterMarine(map, proj, dens, chip, bb)
        for (m in sea) taken += RectF(m.cx - chip * 0.6f, m.cy - chip * 0.6f, m.cx + chip * 0.6f, m.cy + chip * 0.6f)

        // Se dibujan de menos a más grave para que lo grave quede encima; el declutter se decide por prioridad (orden de groups).
        val order = groups.asReversed()
        val decided = ArrayList<Triple<AlertGroup, Boolean, Pair<Float, Float>?>>()
        for (g in groups) {
            val a = anchors[g.communityId] ?: continue
            if (a.first > bb.latNorth || a.first < bb.latSouth || a.second > bb.lonEast || a.second < bb.lonWest) continue
            gp.setCoords(a.first, a.second); proj.toPixels(gp, pt)
            val ax = pt.x.toFloat(); val ay = pt.y.toFloat()
            val spread = loose || g.communityId == selectedId || g.communityId.startsWith("PROV:")
            if (!spread && (ay < topSafePx + 14f * dens || ay > map.height - bottomSafePx)) continue
            if (spread) {
                decided += Triple(g, true, ax to ay)
            } else {
                // Píldora: probar posiciones alternativas cercanas si choca con otra.
                val n = g.items.size
                val shown = minOf(n, 3)
                val extra = n - shown
                val icon = 20f * dens
                val w = 8f * dens + shown * (icon + 2f * dens) + if (extra > 0) 22f * dens else 0f
                val h = 28f * dens
                val cand = arrayOf(0f to 0f, 0f to -h, 0f to h, -w * 0.55f to 0f, w * 0.55f to 0f, -w * 0.5f to -h, w * 0.5f to -h, -w * 0.5f to h, w * 0.5f to h)
                var placed: Pair<Float, Float>? = null
                for ((dx, dy) in cand) {
                    // La píldora entera (también las grandes) queda dentro del visor, con margen a bordes y controles.
                    val m = 12f * dens
                    val cxp = (ax + dx).coerceIn(w / 2 + m, (map.width - w / 2 - m).coerceAtLeast(w / 2 + m))
                    val lo = topSafePx + h / 2 + 4f * dens
                    val hi = (map.height - bottomSafePx - h / 2 - 4f * dens).coerceAtLeast(lo)
                    val cyp = (ay + dy).coerceIn(lo, hi)
                    rect.set(cxp - w / 2, cyp - h / 2, cxp + w / 2, cyp + h / 2)
                    if (free(rect)) { taken += RectF(rect); placed = cxp to cyp; break }
                }
                decided += Triple(g, false, placed)
            }
        }
        for ((g, isLoose, pos) in decided.asReversed()) {
            val sv = c.saveLayerAlpha(null, 128) // 50 % de transparencia por marcador
            if (isLoose) drawLoose(c, g, pos!!.first, pos.second, chip, dens, proj) else pos?.let { drawPill(c, g, it.first, it.second, dens) }
            c.restoreToCount(sv)
        }
        for (m in sea.asReversed()) { val sv = c.saveLayerAlpha(null, 128); drawSea(c, m, chip, dens); c.restoreToCount(sv) }
    }

    private class SeaCluster(val top: MapAlert, var cx: Float, var cy: Float) { var n = 1 }

    /** Posiciones en pantalla de los marinos; los que quedan muy juntos se agrupan entre sí («+N»), nunca con los de tierra. */
    private fun clusterMarine(map: MapView, proj: org.osmdroid.views.Projection, dens: Float, chip: Float, bb: org.osmdroid.util.BoundingBox): List<SeaCluster> {
        val out = ArrayList<SeaCluster>()
        for (m in marine) {
            val la = m.lat ?: continue; val lo = m.lon ?: continue
            if (la > bb.latNorth || la < bb.latSouth || lo > bb.lonEast || lo < bb.lonWest) continue
            gp.setCoords(la, lo); proj.toPixels(gp, pt)
            val x = pt.x.toFloat(); val y = pt.y.toFloat()
            val near = out.firstOrNull { Math.hypot((it.cx - x).toDouble(), (it.cy - y).toDouble()) < chip * 0.95f }
            if (near != null) near.n++ else out += SeaCluster(m, x, y)
        }
        return out
    }

    private fun drawSea(c: Canvas, m: SeaCluster, chip: Float, dens: Float) {
        val a = m.top
        val r = chip / 2
        // Ondas concéntricas: marcan el punto exacto en el agua.
        fill.color = severityColor(a.severity); val old = fill.alpha
        fill.alpha = 55; c.drawCircle(m.cx, m.cy, r * 1.9f, fill)
        fill.alpha = 90; c.drawCircle(m.cx, m.cy, r * 1.45f, fill)
        fill.alpha = old.coerceAtLeast(255)
        fill.color = severityColor(a.severity)
        c.drawCircle(m.cx, m.cy, r, fill); c.drawCircle(m.cx, m.cy, r, stroke)
        AlertIcons.draw(c, a.typeKey, m.cx, m.cy, chip * 0.66f, fg(a.severity))
        if (m.n > 1) {
            val br = 8f * dens; val bx = m.cx + r * 0.85f; val by = m.cy - r * 0.85f
            fill.color = 0xFF1B2733.toInt(); c.drawCircle(bx, by, br, fill); c.drawCircle(bx, by, br, stroke)
            text.color = 0xFFFFFFFF.toInt(); text.textSize = 9f * dens
            c.drawText("+${m.n - 1}", bx, by + 3.2f * dens, text)
        }
        hits += Hit(a.communityId, RectF(m.cx - r, m.cy - r, m.cx + r, m.cy + r).also { it.inset(-4f * dens, -4f * dens) })
        addAvoid(m.cx, m.cy)
    }

    private fun drawPill(c: Canvas, g: AlertGroup, cx: Float, cy: Float, dens: Float) {
        val n = g.items.size
        val shown = minOf(n, 3)
        val extra = n - shown
        val icon = 20f * dens
        val w = 8f * dens + shown * (icon + 2f * dens) + if (extra > 0) 22f * dens else 0f
        val h = 28f * dens
        rect.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
        fill.color = severityColor(g.maxSeverity)
        c.drawRoundRect(rect, h / 2, h / 2, fill)
        c.drawRoundRect(rect, h / 2, h / 2, stroke)
        val col = fg(g.maxSeverity)
        var x = rect.left + 4f * dens + icon / 2 + 1f * dens
        for (i in 0 until shown) { AlertIcons.draw(c, g.items[i].typeKey, x, cy, icon, col); x += icon + 2f * dens }
        if (extra > 0) {
            text.color = col; text.textSize = 11f * dens
            c.drawText("+$extra", x + 7f * dens, cy + 4f * dens, text)
        }
        hits += Hit(g.communityId, RectF(rect).also { it.inset(-4f * dens, -4f * dens) })
        addAvoid(cx, cy); addAvoid(rect.left + h / 2, cy); addAvoid(rect.right - h / 2, cy)
    }

    private fun drawLoose(c: Canvas, g: AlertGroup, ax: Float, ay: Float, chip: Float, dens: Float, proj: org.osmdroid.views.Projection) {
        val gap = 4f * dens
        val local = g.items.filter { it.lat == null || it.lon == null }
        val perRow = 4
        for ((idx, a) in g.items.withIndex()) {
            val cx: Float; val cy: Float
            if (a.lat != null && a.lon != null) {
                gp.setCoords(a.lat, a.lon); proj.toPixels(gp, pt); cx = pt.x.toFloat(); cy = pt.y.toFloat()
            } else {
                val i = local.indexOf(a)
                val row = i / perRow
                val inRow = minOf(perRow, local.size - row * perRow)
                val col = i % perRow
                cx = ax + (col - (inRow - 1) / 2f) * (chip + gap)
                cy = ay + row * (chip + gap)
            }
            fill.color = severityColor(a.severity)
            c.drawCircle(cx, cy, chip / 2, fill)
            c.drawCircle(cx, cy, chip / 2, stroke)
            AlertIcons.draw(c, a.typeKey, cx, cy, chip * 0.66f, fg(a.severity))
            hits += Hit(g.communityId, RectF(cx - chip / 2, cy - chip / 2, cx + chip / 2, cy + chip / 2))
            addAvoid(cx, cy)
            if (idx > 40) break
        }
    }

    override fun onSingleTapConfirmed(e: MotionEvent, map: MapView): Boolean {
        val cb = onTap ?: return false
        val h = hits.lastOrNull { it.rect.contains(e.x, e.y) } ?: return false
        cb(h.id)
        return true
    }

    companion object {
        /** A partir de este zoom se muestran los iconos sueltos por tipo. */
        const val SPLIT_ZOOM = 7.0
    }
}
