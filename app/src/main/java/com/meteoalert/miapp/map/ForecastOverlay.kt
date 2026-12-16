package com.meteoalert.miapp.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay

/**
 * Capa de lluvia prevista: UN solo bitmap suavizado (interpolación bilineal en [ForecastRaster]) por fotograma,
 * dibujado con filtrado sobre el rectángulo proyectado. Sin overlay por celda.
 */
internal class ForecastOverlay : Overlay() {
    /** Bitmaps por hora (1..3); se sustituyen al cambiar la rejilla. */
    private var bitmaps: Map<Int, Pair<Bitmap, ForecastRaster>> = emptyMap()
    /** Hora visible (1..3); 0 = capa oculta. */
    var hour: Int = 0
    var opacity: Float = 1f
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val dst = RectF()
    private val pt = android.graphics.Point()
    private val gp = GeoPoint(0.0, 0.0)

    fun setRasters(rasters: Map<Int, ForecastRaster>) {
        bitmaps = rasters.mapValues { (_, r) ->
            Bitmap.createBitmap(r.pixels, r.width, r.height, Bitmap.Config.ARGB_8888) to r
        }
    }

    override fun draw(c: Canvas, map: MapView, shadow: Boolean) {
        if (shadow || hour == 0) return
        val (bmp, r) = bitmaps[hour] ?: return
        val proj = map.projection
        gp.setCoords(r.north, r.west); proj.toPixels(gp, pt); val l = pt.x.toFloat(); val t = pt.y.toFloat()
        gp.setCoords(r.south, r.east); proj.toPixels(gp, pt)
        dst.set(l, t, pt.x.toFloat(), pt.y.toFloat())
        paint.alpha = (opacity * 255).toInt()
        c.drawBitmap(bmp, null, dst, paint)
    }
}
