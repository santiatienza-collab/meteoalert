package com.meteoalert.miapp

import com.meteoalert.miapp.data.SeaPoints
import com.meteoalert.miapp.data.SeaZones
import com.meteoalert.miapp.map.CommunityShapes
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Ningún punto de mar (previsión u oficial) puede caer en tierra: ni en una CCAA (ccaa.geojson) ni en Portugal/Francia/Marruecos. */
class SeaPointsLandTest {
    private val shapes = CommunityShapes.parse(
        listOf("src/main/assets/ccaa.geojson", "app/src/main/assets/ccaa.geojson").map(::File).first { it.exists() }.readText(),
    )

    /** Cajas groseras de tierra vecina (sin Natural Earth): Portugal, Francia (País Vasco y Rosellón) y Marruecos/Argelia. */
    private fun neighbourLand(lat: Double, lon: Double): String? = when {
        lat in 36.95..41.87 && lon in -9.6..-7.4 -> "Portugal"
        lat >= 43.37 && lon >= -1.75 -> "Francia"
        lat >= 42.44 && lon >= 3.0 -> "Francia"
        lat <= 35.80 && lon in -6.0..-5.45 -> "Marruecos (Estrecho)"
        lat <= 35.20 && lon in -3.0..-1.0 -> "Marruecos/Argelia"
        lat in 35.20..35.46 && lon in -3.05..-2.93 -> "Marruecos (Tres Forcas)"
        lat <= 30.0 && lon in -13.0..-8.0 -> "Africa"
        else -> null
    }

    private fun all(): List<Pair<String, Pair<Double, Double>>> =
        SeaPoints.flat.map { "mar ${it.first}" to it.second } +
            SeaZones.all.map { (code, z) -> "zona $code ${z.name}" to z.point }

    @Test fun noSeaPointOnSpanishLandOrNeighbours() {
        val bad = all().filter { (_, p) -> CommunityShapes.hit(shapes, p.first, p.second) != null || neighbourLand(p.first, p.second) != null }
        assertTrue("Puntos en tierra: $bad", bad.isEmpty())
    }

    @Test fun everyCoastalZoneHasAPoint() {
        assertTrue((840..890).all { SeaZones.all.containsKey(it) })
    }

    @Test fun zonePointsBelongToTheirCommunity() {
        val bad = SeaZones.all.filter { (_, z) -> z.community == null }
        assertTrue(bad.isEmpty())
    }
}
