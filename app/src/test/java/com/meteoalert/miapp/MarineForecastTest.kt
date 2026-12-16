package com.meteoalert.miapp

import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.map.AlertGrouping
import com.meteoalert.miapp.map.CoastalFallback
import com.meteoalert.miapp.map.CommunityShapes
import com.meteoalert.miapp.map.ForecastCell
import com.meteoalert.miapp.map.ForecastDemo
import com.meteoalert.miapp.map.ForecastField
import com.meteoalert.miapp.map.ForecastGrid
import com.meteoalert.miapp.map.ForecastRaster
import com.meteoalert.miapp.map.GeoBounds
import com.meteoalert.miapp.map.MapAlert
import com.meteoalert.miapp.map.MarineAlerts
import com.meteoalert.miapp.map.PrecipScale
import com.meteoalert.miapp.map.Timeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MarineForecastTest {
    private val shapes by lazy { CommunityShapes.parse(File("src/main/assets/ccaa.geojson").readText()) }

    @Test fun fallbackPointsAreAtSea() {
        for ((id, pts) in CoastalFallback.points) {
            assertNotNull("comunidad $id", Communities.byId(id))
            for ((la, lo) in pts) assertNull("$id ($la,$lo) cae en tierra", CommunityShapes.hit(shapes, la, lo))
        }
    }

    @Test fun marineKeysAndAliases() {
        for (k in listOf("WAVES", "SWELL", "COASTAL", "oleaje")) assertTrue(k, MarineAlerts.isMarine(k))
        assertFalse(MarineAlerts.isMarine("WIND"))
    }

    @Test fun resolveUsesFallbackWithoutCoordsAndDropsInland() {
        val r = MarineAlerts.resolve(listOf(MapAlert("GAL", "WAVES", Severity.RED), MapAlert("MAD", "WAVES", Severity.RED), MapAlert("MAD", "HEAT", Severity.RED)))
        assertEquals(2, r.count { it.communityId == "GAL" })
        assertTrue(r.none { it.communityId == "MAD" && it.typeKey == "WAVES" })
        assertEquals(1, r.count { it.typeKey == "HEAT" })
    }

    @Test fun resolveMovesLandPointToSea() {
        val r = MarineAlerts.resolve(listOf(MapAlert("VAL", "WAVES", Severity.ORANGE, 39.47, -0.38)), shapes)
        assertEquals(1, r.size)
        assertNull(CommunityShapes.hit(shapes, r[0].lat!!, r[0].lon!!))
        // Un punto de mar válido se respeta.
        val keep = MarineAlerts.resolve(listOf(MapAlert("GAL", "WAVES", Severity.RED, 43.6, -9.6)), shapes)
        assertEquals(43.6, keep[0].lat!!, 1e-9)
    }

    @Test fun splitSeparatesSeaFromLand() {
        val (land, sea) = AlertGrouping.split(listOf(
            MapAlert("GAL", "WAVES", Severity.RED, 43.6, -9.6), MapAlert("GAL", "WIND", Severity.YELLOW), MapAlert("MAD", "WAVES", Severity.RED),
        ))
        assertEquals(1, sea.size)
        assertEquals(listOf("WIND"), land.single().items.map { it.typeKey })
    }

    @Test fun includingExtendsBounds() {
        val b = GeoBounds(43.0, -7.0, 42.0, -9.0).including(listOf(43.8 to -9.6), 0.25)
        assertEquals(44.05, b.north, 1e-9); assertEquals(-9.85, b.west, 1e-9); assertEquals(-7.0, b.east, 1e-9)
    }

    // ---- previsión ----
    @Test fun precipScale() {
        assertEquals(0, PrecipScale.color(0.0)); assertEquals(0, PrecipScale.color(0.04))
        val a = { mm: Double -> PrecipScale.color(mm) ushr 24 }
        assertTrue(a(0.2) in 1..255 && a(0.2) < a(1.0)); assertTrue(a(30.0) <= 0.75 * 255)
        // azul claro -> verde -> amarillo -> naranja -> rojo
        fun rgb(mm: Double) = PrecipScale.color(mm) and 0xFFFFFF
        assertEquals(0x43A047, rgb(1.0)); assertEquals(0xFDD835, rgb(5.0)); assertEquals(0xFB8C00, rgb(10.0)); assertEquals(0xD32F2F, rgb(20.0))
    }

    private fun grid() = ForecastGrid(0L, 0.5, listOf(
        ForecastCell(40.0, -4.0, listOf(4.0, 0.0, 0.0)), ForecastCell(40.0, -3.5, listOf(0.0, 0.0, 0.0)),
        ForecastCell(40.5, -4.0, listOf(0.0, 0.0, 0.0)), ForecastCell(40.5, -3.5, listOf(0.0, 0.0, 0.0)),
    ))

    @Test fun bilinearInterpolation() {
        val f = ForecastField(grid(), 1)
        assertEquals(4.0, f.valueAt(40.0, -4.0), 1e-9)
        assertEquals(2.0, f.valueAt(40.0, -3.75), 1e-9)
        assertEquals(1.0, f.valueAt(40.25, -3.75), 1e-9)
        assertEquals(0.0, f.valueAt(45.0, 10.0), 1e-9)
        assertEquals(0.0, ForecastField(grid(), 2).valueAt(40.0, -4.0), 1e-9)
    }

    @Test fun rasterIsSmoothAndBounded() {
        val r = ForecastRaster.render(grid(), 1, 8)!!
        assertEquals(r.width * r.height, r.pixels.size)
        assertTrue(r.north > 40.5 && r.south < 40.0 && r.west < -4.0 && r.east > -3.5)
        // Hay degradado: más de 3 valores de alfa distintos (no una cuadrícula plana).
        assertTrue(r.pixels.map { it ushr 24 }.toSet().size > 3)
        assertNull(ForecastRaster.render(grid(), 4)); assertNull(ForecastRaster.render(ForecastGrid(0, 0.5, emptyList()), 1))
    }

    @Test fun timelineWithAndWithoutForecast() {
        val radar = (0 until 13).map { 1_000_000L + it * 600_000L }
        val g = ForecastDemo.front(radar.last() + 600_000L)
        val t = Timeline.build(radar, g)
        assertEquals(16, t.frames.size); assertEquals(12, t.nowIndex); assertTrue(t.hasForecast)
        assertEquals(listOf(false, true, true, true), t.frames.takeLast(4).map { it.forecast })
        assertEquals(listOf(1, 2, 3), t.frames.takeLast(3).map { it.hour })
        assertEquals(g.baseTimeMs + 3_600_000L, t.frames[13].timeMs)
        val n = Timeline.build(radar, null)
        assertEquals(13, n.frames.size); assertFalse(n.hasForecast); assertEquals(12, n.nowIndex)
        // Con nowcast desde el índice 10, «ahora» es el 9.
        assertEquals(9, Timeline.build(radar, null, 10).nowIndex)
        assertEquals(0, Timeline.build(emptyList(), null).nowIndex)
    }

    @Test fun demoFrontMovesEast() {
        val g = ForecastDemo.front(0L)
        fun peakLon(h: Int) = g.cells.maxByOrNull { it.mm[h - 1] }!!.lon
        assertTrue(peakLon(1) < peakLon(2) && peakLon(2) < peakLon(3))
    }
}
