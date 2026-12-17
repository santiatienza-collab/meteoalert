package com.meteoalert.miapp

import com.meteoalert.miapp.data.*
import org.junit.Assert.*
import org.junit.Test

class ProvinceAlertsTest {
    private fun rain(mm: Double) = HourlyData(
        times = (0 until 24).map { "2026-12-18T%02d:00".format(it) },
        precipitation = (0 until 24).map { if (it in 5..9) mm else 0.0 },
    )

    @Test fun provincesOfMultiProvinceCommunities() {
        assertEquals(8, Provinces.ofCommunity("AND").size)
        assertEquals(3, Provinces.ofCommunity("PVA").size)
        assertTrue(Provinces.ofCommunity("MAD").isEmpty()) // una sola provincia: no se duplica la comunidad
    }

    @Test fun worstZonePerProvince_noWavesAndRedCapped() {
        val and = Zones.ofCommunity("AND")
        val data = and.map { if (it.province == "Málaga") rain(30.0) else rain(0.0) }
        val r = provinceAlerts(and, data)
        val id = Provinces.id("AND", "Málaga")
        assertTrue(r.containsKey(id))
        assertNull(r[Provinces.id("AND", "Sevilla")])
        assertTrue(r.getValue(id).none { it.severity == Severity.RED || it.type == AlertType.WAVES })
    }

    @Test fun snapshotJsonKeepsProvinces() {
        val a = WeatherAlert(AlertType.RAIN, Severity.ORANGE, "d", "2026-12-18T07:00", place = "Málaga")
        val s = AlertsSnapshot(mapOf("AND" to listOf(a)), 5L, false, mapOf("AND/Málaga" to listOf(a)))
        val back = AlertsJson.fromJson(AlertsJson.toJson(s))!!
        assertEquals("Málaga", back.byProvince.getValue("AND/Málaga").first().place)
        assertEquals(1, back.byCommunity.getValue("AND").size)
    }
}
