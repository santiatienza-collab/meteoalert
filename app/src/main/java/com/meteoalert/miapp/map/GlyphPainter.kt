package com.meteoalert.miapp.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Region
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dibujo de los iconos de alerta. Set uniforme: mismo grosor de trazo (0,2 del radio), extremos y uniones redondeados,
 * siluetas de contorno con pocos rellenos (gota, rayo, llama, puntos). Coordenadas en [-1, 1].
 * Se usa desde el hilo de UI (objetos reutilizados).
 */
internal object GlyphPainter {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val p = Path()
    private val clip = Path()
    private val rf = RectF()

    /** [key] ya normalizado. */
    fun draw(c: Canvas, key: String, cx: Float, cy: Float, size: Float, fg: Int) {
        val r = size / 2f
        fill.color = fg; line.color = fg; txt.color = fg
        line.strokeWidth = r * 0.22f
        fun x(u: Float) = cx + u * r
        fun y(u: Float) = cy + u * r
        fun seg(x0: Float, y0: Float, x1: Float, y1: Float) = c.drawLine(x(x0), y(y0), x(x1), y(y1), line)
        fun dot(ux: Float, uy: Float, ur: Float) = c.drawCircle(x(ux), y(uy), ur * r, fill)

        /** Contorno de nube de ancho ~1,7 s centrada en (ox, oy). */
        fun cloudPath(pp: Path, ox: Float, oy: Float, s: Float) {
            fun px(u: Float) = x(ox + u * s)
            fun py(v: Float) = y(oy + v * s)
            pp.rewind()
            pp.moveTo(px(-0.5f), py(0.35f))
            pp.lineTo(px(0.55f), py(0.35f))
            pp.cubicTo(px(1.0f), py(0.35f), px(1.0f), py(-0.2f), px(0.58f), py(-0.2f))
            pp.cubicTo(px(0.55f), py(-0.75f), px(-0.1f), py(-0.85f), px(-0.2f), py(-0.35f))
            pp.cubicTo(px(-0.75f), py(-0.45f), px(-0.95f), py(0.35f), px(-0.5f), py(0.35f))
            pp.close()
        }
        fun cloud(ox: Float, oy: Float, s: Float) {
            cloudPath(p, ox, oy, s)
            c.drawPath(p, line)
        }
        /** Dibuja [body] SIN la zona cubierta por una nube (ox, oy, s): lo que queda «detrás» de ella. */
        fun behindCloud(ox: Float, oy: Float, s: Float, body: () -> Unit) {
            cloudPath(clip, ox, oy, s)
            c.save()
            @Suppress("DEPRECATION") c.clipPath(clip, Region.Op.DIFFERENCE)
            body()
            c.restore()
        }
        fun sun(ox: Float, oy: Float, s: Float) {
            c.drawCircle(x(ox), y(oy), 0.38f * s * r, line)
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                seg(ox + cos(a).toFloat() * 0.68f * s, oy + sin(a).toFloat() * 0.68f * s, ox + cos(a).toFloat() * 0.98f * s, oy + sin(a).toFloat() * 0.98f * s)
            }
        }
        /** Luna creciente de radio ~0,8 s. */
        fun moon(ox: Float, oy: Float, s: Float) {
            val big = Path().apply { addCircle(x(ox), y(oy), 0.8f * s * r, Path.Direction.CW) }
            val cut = Path().apply { addCircle(x(ox + 0.5f * s), y(oy - 0.35f * s), 0.68f * s * r, Path.Direction.CW) }
            big.op(cut, Path.Op.DIFFERENCE)
            c.drawPath(big, line)
        }
        fun drop(ux: Float, uy: Float) = seg(ux + 0.1f, uy, ux - 0.1f, uy + 0.4f)
        fun flake(ux: Float, uy: Float) {
            val k = 0.17f
            seg(ux - k, uy, ux + k, uy); seg(ux, uy - k, ux, uy + k)
            seg(ux - k * 0.7f, uy - k * 0.7f, ux + k * 0.7f, uy + k * 0.7f); seg(ux - k * 0.7f, uy + k * 0.7f, ux + k * 0.7f, uy - k * 0.7f)
        }
        fun wave(yy: Float, x0: Float = -0.9f, x1: Float = 0.9f) {
            p.rewind()
            val w = (x1 - x0) / 4f
            p.moveTo(x(x0), y(yy))
            p.quadTo(x(x0 + w * 0.5f), y(yy - 0.38f), x(x0 + w), y(yy))
            p.quadTo(x(x0 + w * 1.5f), y(yy + 0.38f), x(x0 + 2 * w), y(yy))
            p.quadTo(x(x0 + w * 2.5f), y(yy - 0.38f), x(x0 + 3 * w), y(yy))
            p.quadTo(x(x0 + w * 3.5f), y(yy + 0.38f), x(x0 + 4 * w), y(yy))
            c.drawPath(p, line)
        }

        when (key) {
            "W_MOON" -> moon(0f, 0f, 1.05f)
            "W_PARTLY" -> {
                behindCloud(-0.1f, 0.3f, 0.85f) { sun(0.38f, -0.42f, 0.8f) }
                cloud(-0.1f, 0.3f, 0.85f)
            }
            "W_PARTLY_NIGHT" -> {
                behindCloud(-0.1f, 0.3f, 0.85f) { moon(0.3f, -0.4f, 0.7f) }
                cloud(-0.1f, 0.3f, 0.85f)
            }
            "W_CLOUDY" -> cloud(0f, 0.1f, 1.0f)
            "W_OVERCAST" -> {
                behindCloud(-0.2f, 0.4f, 0.8f) { cloud(0.3f, -0.15f, 0.6f) }
                cloud(-0.2f, 0.4f, 0.8f)
            }
            "W_SHOWER" -> {
                behindCloud(-0.1f, 0.0f, 0.8f) { sun(0.45f, -0.55f, 0.6f) }
                cloud(-0.1f, 0.0f, 0.8f)
                drop(-0.5f, 0.6f); drop(-0.05f, 0.6f); drop(0.4f, 0.6f)
            }
            "W_SNOW" -> {
                cloud(0f, -0.4f, 0.95f)
                flake(-0.5f, 0.7f); flake(0f, 0.8f); flake(0.5f, 0.7f)
            }
            "W_SLEET" -> {
                cloud(0f, -0.4f, 0.95f)
                drop(-0.5f, 0.5f); flake(0f, 0.75f); drop(0.4f, 0.5f)
            }
            "RAIN", "W_RAIN" -> { // nube + gotas
                cloud(0f, -0.4f, 0.95f)
                for (i in -1..1) seg(i * 0.5f + 0.1f, 0.55f, i * 0.5f - 0.1f, 0.95f)
            }
            "STORM", "W_STORM" -> { // nube + rayo relleno
                cloud(0f, -0.45f, 0.95f)
                p.rewind()
                p.moveTo(x(0.12f), y(0.2f)); p.lineTo(x(-0.3f), y(0.7f)); p.lineTo(x(0f), y(0.7f))
                p.lineTo(x(-0.14f), y(1.05f)); p.lineTo(x(0.34f), y(0.5f)); p.lineTo(x(0.04f), y(0.5f)); p.close()
                c.drawPath(p, fill)
            }
            "WIND" -> { // ráfagas con remolino
                p.rewind(); p.moveTo(x(-0.95f), y(-0.5f)); p.lineTo(x(0.2f), y(-0.5f))
                p.cubicTo(x(0.95f), y(-0.5f), x(0.95f), y(-1.0f), x(0.4f), y(-0.9f)); c.drawPath(p, line)
                p.rewind(); p.moveTo(x(-0.95f), y(0.0f)); p.lineTo(x(0.6f), y(0.0f))
                p.cubicTo(x(1.1f), y(0.0f), x(1.0f), y(0.65f), x(0.5f), y(0.5f)); c.drawPath(p, line)
                seg(-0.95f, 0.55f, -0.1f, 0.55f)
            }
            "FOG", "W_FOG" -> { // nube pequeña + capas horizontales
                cloud(0f, -0.5f, 0.8f)
                seg(-0.85f, 0.35f, 0.85f, 0.35f); seg(-0.55f, 0.8f, 0.85f, 0.8f)
            }
            "WAVES" -> { wave(-0.35f); wave(0.4f) }
            "COASTAL" -> {
                wave(-0.4f)
                p.rewind(); p.moveTo(x(-0.9f), y(0.95f)); p.lineTo(x(-0.9f), y(0.55f))
                p.quadTo(x(0f), y(0.15f), x(0.9f), y(0.55f)); p.lineTo(x(0.9f), y(0.95f)); p.close()
                c.drawPath(p, line)
            }
            "FLOOD" -> { // casa + agua
                p.rewind(); p.moveTo(x(-0.75f), y(-0.1f)); p.lineTo(x(0f), y(-0.85f)); p.lineTo(x(0.75f), y(-0.1f))
                c.drawPath(p, line)
                seg(-0.5f, -0.1f, -0.5f, 0.25f); seg(0.5f, -0.1f, 0.5f, 0.25f)
                wave(0.7f)
            }
            "SNOW_COLD" -> { // copo
                for (i in 0..2) {
                    val a = Math.toRadians(i * 60.0 + 90.0)
                    val dx = cos(a).toFloat() * 0.95f; val dy = sin(a).toFloat() * 0.95f
                    seg(-dx, -dy, dx, dy)
                }
                for (i in 0..5) {
                    val a = Math.toRadians(i * 60.0 + 90.0)
                    val ex = cos(a).toFloat() * 0.95f; val ey = sin(a).toFloat() * 0.95f
                    val bx = cos(a).toFloat() * 0.62f; val by = sin(a).toFloat() * 0.62f
                    for (d in intArrayOf(-1, 1)) {
                        val b = a + d * Math.toRadians(55.0)
                        seg(bx, by, bx + cos(b).toFloat() * 0.25f + 0f * ex, by + sin(b).toFloat() * 0.25f + 0f * ey)
                    }
                }
            }
            "FROST" -> { // termómetro
                rf.set(x(-0.2f), y(-0.95f), x(0.2f), y(0.35f))
                c.drawRoundRect(rf, 0.2f * r, 0.2f * r, line)
                dot(0f, 0.6f, 0.4f)
                seg(0f, -0.1f, 0f, 0.5f)
                seg(0.5f, -0.7f, 0.85f, -0.7f); seg(0.5f, -0.3f, 0.85f, -0.3f); seg(0.5f, 0.1f, 0.85f, 0.1f)
            }
            "HEAT", "W_CLEAR" -> { // sol
                c.drawCircle(x(0f), y(0f), 0.38f * r, line)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    seg(cos(a).toFloat() * 0.68f, sin(a).toFloat() * 0.68f, cos(a).toFloat() * 0.98f, sin(a).toFloat() * 0.98f)
                }
            }
            "DUST" -> { // sol velado (medio sol) sobre partículas en suspensión
                rf.set(x(-0.45f), y(-0.45f), x(0.45f), y(0.45f))
                c.drawArc(rf, 180f, 180f, false, line)
                rf.setEmpty()
                seg(-0.95f, 0f, 0.95f, 0f)
                seg(0f, -0.65f, 0f, -0.95f); seg(-0.46f, -0.46f, -0.68f, -0.68f); seg(0.46f, -0.46f, 0.68f, -0.68f)
                dot(-0.6f, 0.4f, 0.14f); dot(0.0f, 0.5f, 0.16f); dot(0.58f, 0.36f, 0.13f); dot(-0.28f, 0.88f, 0.11f); dot(0.4f, 0.85f, 0.12f)
            }
            "UV" -> { txt.textSize = r * 1.35f; c.drawText("UV", cx, cy + r * 0.48f, txt) }
            "AIR" -> { // mascarilla con pliegues y partículas encima
                rf.set(x(-0.6f), y(-0.1f), x(0.6f), y(0.75f))
                c.drawRoundRect(rf, 0.3f * r, 0.3f * r, line)
                seg(-0.6f, 0.15f, -0.95f, -0.05f); seg(0.6f, 0.15f, 0.95f, -0.05f)
                seg(-0.3f, 0.22f, 0.3f, 0.22f); seg(-0.3f, 0.45f, 0.3f, 0.45f)
                dot(-0.55f, -0.55f, 0.15f); dot(0f, -0.82f, 0.13f); dot(0.55f, -0.5f, 0.16f)
            }
            "FIRE" -> { // llama
                p.rewind(); p.moveTo(x(0.05f), y(-1.0f))
                p.cubicTo(x(0.15f), y(-0.55f), x(0.85f), y(-0.25f), x(0.7f), y(0.35f))
                p.cubicTo(x(0.6f), y(0.85f), x(-0.6f), y(0.9f), x(-0.7f), y(0.3f))
                p.cubicTo(x(-0.75f), y(-0.1f), x(-0.45f), y(-0.3f), x(-0.3f), y(-0.55f))
                p.cubicTo(x(-0.2f), y(-0.25f), x(-0.1f), y(-0.2f), x(0f), y(-0.25f))
                p.cubicTo(x(-0.2f), y(-0.6f), x(-0.05f), y(-0.85f), x(0.05f), y(-1.0f)); p.close()
                c.drawPath(p, fill)
            }
            "AVALANCHE" -> { // montaña con cima nevada
                p.rewind(); p.moveTo(x(-0.98f), y(0.8f)); p.lineTo(x(-0.2f), y(-0.75f)); p.lineTo(x(0.25f), y(0.1f))
                p.lineTo(x(0.5f), y(-0.3f)); p.lineTo(x(0.98f), y(0.8f)); p.close()
                c.drawPath(p, line)
                seg(-0.5f, -0.15f, -0.2f, 0.05f); seg(-0.2f, 0.05f, 0.1f, -0.15f)
            }
            else -> { txt.textSize = r * 1.7f; c.drawText("!", cx, cy + r * 0.6f, txt) }
        }
        fill.alpha = 255
    }
}
