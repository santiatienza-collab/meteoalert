package com.meteoalert.miapp

import com.meteoalert.miapp.data.AlertRules
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.HourlyData
import com.meteoalert.miapp.data.Severity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertRulesTest {
    private val t = listOf("2026-12-16T12:00", "2026-12-16T13:00")

    @Test fun calm_gives_no_alerts() =
        assertTrue(AlertRules.evaluate(HourlyData(t, temperature = listOf(15.0, 16.0), precipitation = listOf(0.0, 0.0))).isEmpty())

    @Test fun heat_orange() =
        assertEquals(Severity.ORANGE, AlertRules.evaluate(HourlyData(t, temperature = listOf(30.0, 40.0))).single().severity)

    @Test fun cold_red() =
        assertEquals(Severity.RED, AlertRules.evaluate(HourlyData(t, temperature = listOf(-16.0, 0.0))).single().severity)

    @Test fun storm_hail_red() {
        val a = AlertRules.evaluate(HourlyData(t, weatherCode = listOf(3.0, 99.0))).single()
        assertEquals(AlertType.STORM, a.type)
        assertEquals(Severity.RED, a.severity)
    }

    @Test fun missing_data_is_ignored() =
        assertTrue(AlertRules.evaluate(HourlyData(t, waveHeight = listOf(Double.NaN, Double.NaN))).isEmpty())

    @Test fun dust_and_fog() {
        val r = AlertRules.evaluate(HourlyData(t, dust = listOf(120.0, 10.0), visibility = listOf(150.0, 9000.0)))
        assertEquals(setOf(AlertType.DUST, AlertType.FOG), r.map { it.type }.toSet())
    }
}
