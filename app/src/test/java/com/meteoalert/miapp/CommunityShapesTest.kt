package com.meteoalert.miapp

import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.map.CameraMath
import com.meteoalert.miapp.map.CommunitySearch
import com.meteoalert.miapp.map.CommunityShapes
import com.meteoalert.miapp.map.GeoBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CommunityShapesTest {
    private val shapes by lazy { CommunityShapes.parse(File("src/main/assets/ccaa.geojson").readText()) }

    @Test fun idsMatchCommunities() {
        assertEquals(Communities.all.map { it.id }.toSet(), shapes.map { it.id }.toSet())
        assertEquals(19, shapes.size)
    }

    @Test fun assetIsSmall() = assertTrue(File("src/main/assets/ccaa.geojson").length() < 400_000)

    @Test fun representativePointInsideOwnShape() {
        // Ceuta/Melilla/Canarias: el punto representativo cae dentro (o muy cerca) de su polígono.
        for (id in listOf("MAD", "CAN", "GAL", "BAL", "CEU")) {
            val c = Communities.byId(id)!!
            val s = shapes.first { it.id == id }
            assertTrue("$id bounds", s.bounds.contains(c.lat, c.lon))
        }
        assertEquals("MAD", CommunityShapes.hit(shapes, 40.42, -3.70))
        assertEquals("CAN", CommunityShapes.hit(shapes, 28.29, -16.63))
    }

    @Test fun seaIsNoCommunity() = assertNull(CommunityShapes.hit(shapes, 40.0, -20.0))

    @Test fun boundingBoxMadrid() {
        val b = shapes.first { it.id == "MAD" }.bounds
        assertTrue(b.north in 41.0..41.3 && b.south in 39.8..40.1 && b.west in -4.6..-3.9 && b.east in -3.2..-2.9)
    }

    @Test fun parsePolygonWithHole() {
        val j = """{"features":[{"properties":{"id":"X"},"geometry":{"type":"Polygon","coordinates":[
            [[0,0],[10,0],[10,10],[0,10],[0,0]],[[4,4],[6,4],[6,6],[4,6],[4,4]]]}},
            {"properties":{},"geometry":{"type":"Polygon","coordinates":[]}}]}"""
        val s = CommunityShapes.parse(j)
        assertEquals(1, s.size)
        assertTrue(s[0].contains(2.0, 2.0))
        assertTrue(!s[0].contains(5.0, 5.0))
        assertEquals(GeoBounds(10.0, 10.0, 0.0, 0.0), s[0].bounds)
    }

    @Test fun fitCentersBelowTopControls() {
        val b = GeoBounds(44.0, 4.8, 35.6, -9.8)
        val free = CameraMath.fit(b, 1080, 2376, 0f, 0f, 0f, 256.0 * 2.625, 4.0, 13.0)
        val covered = CameraMath.fit(b, 1080, 2376, 600f, 300f, 0f, 256.0 * 2.625, 4.0, 13.0)
        assertTrue(covered.lat > free.lat) // el centro del mapa sube para dejar la caja bajo los controles
        assertTrue(covered.zoom <= free.zoom)
    }

    @Test fun fitRespectsMaxZoom() {
        val c = shapes.first { it.id == "CEU" }.bounds
        assertEquals(9.0, CameraMath.fit(c, 1080, 2000, 0f, 0f, 0f, 256.0, 4.0, 9.0).zoom, 1e-9)
    }

    @Test fun searchIgnoresAccentsAndCase() {
        assertEquals(listOf("AND"), CommunitySearch.filter("ANDALUCIA").map { it.id })
        assertTrue(CommunitySearch.filter("").size == 19)
        assertTrue(CommunitySearch.filter("zzz").isEmpty())
        assertTrue(CommunitySearch.filter("Canarias").any { it.id == "CAN" })
    }
}
