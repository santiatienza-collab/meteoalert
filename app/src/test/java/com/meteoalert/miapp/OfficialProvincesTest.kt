package com.meteoalert.miapp

import com.meteoalert.miapp.data.*
import org.junit.Assert.*
import org.junit.Test

class OfficialProvincesTest {
    private fun w(type: AlertType, sev: Severity, vararg areas: Pair<String, String>) =
        OfficialWarning("id", type, sev, 0L, 3_600_000L, setOf("AND"), areas.map { it.second }, "d", areas.toList())

    @Test fun codesMapToProvinces() {
        assertEquals("AND/Málaga", MeteoAlarm.provinceOf("ES094"))
        assertEquals("AND/Cádiz", MeteoAlarm.provinceOf("ES852")) // Costa - Litoral gaditano
        assertEquals("GAL/Lugo", MeteoAlarm.provinceOf("ES206")) // A Mariña
        assertNull(MeteoAlarm.provinceOf("ES218")) // Madrid: una sola provincia
    }

    @Test fun warningCountsInEachProvinceItTouchesWithOnlyItsZones() {
        val ws = listOf(w(AlertType.WIND, Severity.ORANGE, "ES094" to "Sol y Guadalhorce", "ES095" to "Axarquía", "ES097" to "Campiña sevillana"))
        val r = MeteoAlarmFeed().provinceAlerts(ws)
        assertEquals(setOf("AND/Málaga", "AND/Sevilla"), r.keys)
        assertEquals(listOf("Axarquía", "Sol y Guadalhorce"), r.getValue("AND/Málaga").first().zones)
        assertEquals(listOf("Campiña sevillana"), r.getValue("AND/Sevilla").first().zones)
    }

    @Test fun officialWinsPerTypeInProvince() {
        val off = MeteoAlarmFeed().provinceAlerts(listOf(w(AlertType.RAIN, Severity.YELLOW, "ES094" to "Sol y Guadalhorce")))
        val f = mapOf("AND/Málaga" to listOf(
            WeatherAlert(AlertType.RAIN, Severity.ORANGE, "x", "t"), WeatherAlert(AlertType.WIND, Severity.YELLOW, "x", "t"),
        ))
        val m = mergeProvinces(f, off).getValue("AND/Málaga")
        assertEquals(AlertSource.OFFICIAL, m.first { it.type == AlertType.RAIN }.source)
        assertTrue(m.first { it.type == AlertType.WIND }.summary.endsWith("(previsión, sin aviso oficial)"))
    }
}
