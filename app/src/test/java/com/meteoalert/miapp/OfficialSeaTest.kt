package com.meteoalert.miapp

import com.meteoalert.miapp.data.AlertMerger
import com.meteoalert.miapp.data.AlertSource
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.HttpGetter
import com.meteoalert.miapp.data.MeteoAlarmFeed
import com.meteoalert.miapp.data.SeaPoints
import com.meteoalert.miapp.data.SeaZones
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert
import com.meteoalert.miapp.data.HourlyData
import com.meteoalert.miapp.data.SeaCoast
import com.meteoalert.miapp.data.AlertRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficialSeaTest {
    private val now = 1797451200_000L // 2026-12-16 20:00 UTC, mismo día que el fixture
    private fun official() = MeteoAlarmFeed(HttpGetter { Fixtures.text("meteoalarm_es_2026-12-16.json") }, { now }, {})
        .fetchAlerts(Communities.all)

    @Test fun everyOfficialWaveAlertHasASeaPoint() {
        val waves = official().values.flatten().filter { it.type == AlertType.WAVES }
        waves.forEach { println("WAVES ${it.severity} lat=${it.lat} lon=${it.lon} ${it.zones} :: ${it.summary}") }
        assertTrue(waves.isNotEmpty())
        assertTrue(waves.all { it.lat != null && it.lon != null && it.source == AlertSource.OFFICIAL })
    }

    @Test fun oneAlertPerZoneNoExactDuplicates() {
        val g = official().getValue("GAL").filter { it.type == AlertType.WAVES }
        assertTrue(g.size > 1)
        assertEquals(g.size, g.map { it.zones }.distinct().size)
        assertEquals(g.size, g.map { it.lat to it.lon }.distinct().size)
        assertTrue(g.any { it.zones == listOf("Rías Baixas") && it.summary.contains("Rías Baixas") })
    }

    @Test fun waveAlertPointMatchesZoneTable() {
        val a = official().getValue("GAL").first { it.zones == listOf("Rías Baixas") }
        assertEquals(SeaZones.all.getValue(849).point, a.lat to a.lon)
    }

    @Test fun officialWavesOverrideForecastOnSameSeaButOtherCoastIsKept() {
        fun w(lat: Double, lon: Double, src: AlertSource) = WeatherAlert(
            AlertType.WAVES, Severity.YELLOW, "x", "t", "t", "t", src, "r", emptyList(), null, lat, lon,
        )
        val off = mapOf("AND" to listOf(w(36.45, -6.55, AlertSource.OFFICIAL)))
        val fc = mapOf("AND" to listOf(w(36.5, -6.4, AlertSource.FORECAST), w(36.55, -4.4, AlertSource.FORECAST)))
        val m = AlertMerger.merge(fc, off).getValue("AND").filter { it.type == AlertType.WAVES }
        assertEquals(2, m.size)
        assertEquals(1, m.count { it.source == AlertSource.OFFICIAL })
        assertEquals(36.55, m.first { it.source == AlertSource.FORECAST }.lat!!, 1e-9)
    }

    @Test fun forecastGivesOneWaveAlertPerCoast() {
        val n = 48
        fun series(v: Double) = List(n) { v }
        val d = HourlyData(
            times = List(n) { "2026-12-16T%02d:00".format(it % 24) },
            waveHeight = series(4.5), swellHeight = series(0.5), swellPeriod = series(8.0), seaLat = 36.5, seaLon = -6.4,
            extraSea = listOf(SeaCoast(36.55, -4.4, series(4.5), series(0.5), series(8.0))),
        )
        val waves = AlertRules.evaluate(d).filter { it.type == AlertType.WAVES }
        assertEquals(2, waves.size)
        assertTrue(waves.all { it.lat != null })
    }

    @Test fun andalusiaHasTwoCoasts() {
        val coasts = SeaPoints.byCommunity.getValue("AND").indices.map { SeaPoints.coast("AND", it) }.toSet()
        assertEquals(setOf("atl", "med"), coasts)
        assertNotNull(SeaZones.byEmma("ES849"))
    }
}
