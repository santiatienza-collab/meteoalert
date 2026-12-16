package com.meteoalert.miapp.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import com.meteoalert.miapp.data.Severity
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay

/**
 * Pinta todas las comunidades en un único overlay (un Path reutilizado, descarte por caja visible).
 * Relleno suave del color de severidad máxima, contorno fino; la seleccionada se destaca y el resto se atenúa.
 */
internal class CommunitiesOverlay : Overlay() {
    var shapes: List<CommunityShape> = emptyList()
    var severity: Map<String, Severity?> = emptyMap()
    var selectedId: String? = null
    var dark: Boolean = false
    var onTap: ((String?) -> Unit)? = null
    var onUserTouch: (() -> Unit)? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val path = Path().apply { fillType = Path.FillType.EVEN_ODD }
    private val pt = android.graphics.Point()
    private val gp = GeoPoint(0.0, 0.0)

    private fun buildPath(s: CommunityShape, map: MapView) {
        path.rewind()
        val proj = map.projection
        for (poly in s.polygons) for (r in poly) {
            var i = 0
            while (i < r.size) {
                gp.setCoords(r[i + 1], r[i])
                proj.toPixels(gp, pt)
                if (i == 0) path.moveTo(pt.x.toFloat(), pt.y.toFloat()) else path.lineTo(pt.x.toFloat(), pt.y.toFloat())
                i += 2
            }
            path.close()
        }
    }

    override fun draw(c: Canvas, map: MapView, shadow: Boolean) {
        if (shadow || shapes.isEmpty()) return
        val dens = map.resources.displayMetrics.density
        val bb = map.boundingBox
        val view = GeoBounds(bb.latNorth, bb.lonEast, bb.latSouth, bb.lonWest)
        val sel = selectedId
        // La seleccionada se pinta la última (encima).
        for (pass in 0..1) for (s in shapes) {
            val isSel = s.id == sel
            if (isSel != (pass == 1)) continue
            if (!s.bounds.intersects(view)) continue
            val sev = severity[s.id]
            val base = if (sev != null) severityColor(sev) else if (dark) 0xFFB0BEC5.toInt() else 0xFF607D8B.toInt()
            val dim = sel != null && !isSel
            buildPath(s, map)
            fill.color = withAlpha(base, CommunityStyle.fillAlpha(sev != null, isSel, dim))
            c.drawPath(path, fill)
            if (isSel) {
                line.strokeWidth = 5.5f * dens
                line.color = if (dark) 0x66000000 else 0xAAFFFFFF.toInt()
                c.drawPath(path, line)
                line.strokeWidth = 3f * dens
                line.color = if (sev != null) base else if (dark) 0xFF90CAF9.toInt() else 0xFF1565C0.toInt()
            } else {
                line.strokeWidth = 1f * dens
                line.color = withAlpha(base, CommunityStyle.strokeAlpha(sev != null, dim))
            }
            c.drawPath(path, line)
        }
    }

    override fun onTouchEvent(e: MotionEvent, map: MapView): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) onUserTouch?.invoke()
        return false
    }

    override fun onSingleTapConfirmed(e: MotionEvent, map: MapView): Boolean {
        val cb = onTap ?: return false
        if (shapes.isEmpty()) return false
        val p = map.projection.fromPixels(e.x.toInt(), e.y.toInt())
        cb(CommunityShapes.hit(shapes, p.latitude, p.longitude))
        return true
    }

    private fun withAlpha(color: Int, a: Int) = (color and 0x00FFFFFF) or (a shl 24)
}

/** Opacidades (0..255) del estilo de comunidades. Pura y testeable. */
object CommunityStyle {
    fun fillAlpha(hasAlert: Boolean, selected: Boolean, dimmed: Boolean): Int = when {
        selected -> if (hasAlert) 0x59 else 0x26
        dimmed -> if (hasAlert) 0x1A else 0x05
        else -> if (hasAlert) 0x38 else 0x0A
    }

    fun strokeAlpha(hasAlert: Boolean, dimmed: Boolean): Int = when {
        dimmed -> 0x55
        hasAlert -> 0xC0
        else -> 0x80
    }
}
