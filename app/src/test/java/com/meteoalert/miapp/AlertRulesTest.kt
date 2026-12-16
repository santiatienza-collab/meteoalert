package com.meteoalert.miapp

import com.meteoalert.miapp.data.AlertRules
import com.meteoalert.miapp.data.AlertSource
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.HourlyData
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertRulesTest {
    private fun times(n: Int) = List(n) { "2026-12-16T%02d:00".format(it) }
    private fun d(n: Int, f: (Int) -> Double) = List(n) { f(it) }
    private fun List<WeatherAlert>.of(t: AlertType) = firstOrNull { it.type == t }

    @Test fun calm_gives_no_alerts() =
        assertTrue(AlertRules.evaluate(HourlyData(times(4), temperature = d(4) { 15.0 }, precipitation = d(4) { 0.0 })).isEmpty())

    @Test fun heat_needs_two_hours() {
        val one = AlertRules.evaluate(HourlyData(times(4), temperature = listOf(30.0, 40.0, 30.0, 30.0)))
        assertNull(one.of(AlertType.HEAT))
        val two = AlertRules.evaluate(HourlyData(times(4), temperature = listOf(30.0, 40.0, 41.0, 30.0)))
        assertEquals(Severity.ORANGE, two.of(AlertType.HEAT)!!.severity) // sostenido 40 -> naranja
    }

    @Test fun cold_red_when_sustained() {
        val a = AlertRules.evaluate(HourlyData(times(4), temperature = listOf(-16.0, -16.0, 0.0, 0.0)))
        assertEquals(Severity.RED, a.of(AlertType.SNOW_COLD)!!.severity)
    }

    @Test fun storm_single_hour_is_yellow_hail_is_orange_never_red() {
        val s = AlertRules.evaluate(HourlyData(times(4), weatherCode = listOf(3.0, 95.0, 3.0, 3.0))).single()
        assertEquals(Severity.YELLOW, s.severity)
        val h = AlertRules.evaluate(HourlyData(times(4), weatherCode = listOf(3.0, 99.0, 3.0, 3.0))).single { it.type == AlertType.STORM }
        assertEquals(Severity.ORANGE, h.severity)
        val long = AlertRules.evaluate(HourlyData(times(5), weatherCode = listOf(95.0, 95.0, 95.0, 3.0, 3.0))).single()
        assertEquals(Severity.ORANGE, long.severity)
    }

    @Test fun missing_data_is_ignored() =
        assertTrue(AlertRules.evaluate(HourlyData(times(4), waveHeight = d(4) { Double.NaN })).isEmpty())

    @Test fun nan_breaks_sustained_window() {
        val vis = listOf(150.0, Double.NaN, 150.0, Double.NaN, 150.0, 9000.0)
        assertNull(AlertRules.evaluate(HourlyData(times(6), visibility = vis)).of(AlertType.FOG))
    }

    @Test fun fog_single_hour_does_not_alert() {
        val vis = listOf(9000.0, 120.0, 9000.0, 9000.0)
        assertTrue(AlertRules.evaluate(HourlyData(times(4), visibility = vis)).isEmpty())
    }

    @Test fun fog_dense_sustained_is_yellow_only() {
        val vis = listOf(9000.0, 80.0, 100.0, 140.0, 9000.0)
        val a = AlertRules.evaluate(HourlyData(times(5), visibility = vis)).single()
        assertEquals(Severity.YELLOW, a.severity) // un punto del modelo nunca da naranja/rojo por niebla
        assertEquals(AlertSource.FORECAST, a.source)
        assertEquals("Niebla densa, visibilidad mínima 80 m, de 01:00 a 03:00", a.summary)
        assertEquals("2026-12-16T01:00", a.whenIso)
    }

    @Test fun dust_moderate_ignored_strong_alerts() {
        assertTrue(AlertRules.evaluate(HourlyData(times(4), dust = d(4) { 59.0 })).isEmpty())
        val a = AlertRules.evaluate(HourlyData(times(4), dust = d(4) { 300.0 })).single()
        assertEquals(Severity.ORANGE, a.severity) // tope ORANGE aunque supere el umbral rojo
    }

    @Test fun rain_hourly_and_accumulated() {
        val hourly = AlertRules.evaluate(HourlyData(times(4), precipitation = listOf(0.0, 35.0, 0.0, 0.0))).single()
        assertEquals(Severity.ORANGE, hourly.severity)
        // 8 mm/h durante 6 h = 48 mm en 12 h -> amarillo (nunca >15 mm/h)
        val acc = AlertRules.evaluate(HourlyData(times(8), precipitation = d(8) { if (it in 1..6) 8.0 else 0.0 })).single()
        assertEquals(Severity.YELLOW, acc.severity)
        assertEquals("Lluvia persistente, 48 mm en 12 h, de 01:00 a 06:00", acc.summary)
    }

    @Test fun wind_needs_two_hours() {
        assertNull(AlertRules.evaluate(HourlyData(times(4), gusts = listOf(10.0, 130.0, 10.0, 10.0))).of(AlertType.WIND))
        assertEquals(
            Severity.ORANGE,
            AlertRules.evaluate(HourlyData(times(4), gusts = listOf(10.0, 95.0, 100.0, 10.0))).of(AlertType.WIND)!!.severity,
        )
    }

    @Test fun snow_accumulated_24h() {
        val a = AlertRules.evaluate(HourlyData(times(6), snowfall = d(6) { 1.0 })).single()
        assertEquals(AlertType.SNOW_COLD, a.type)
        assertEquals(Severity.YELLOW, a.severity) // 6 cm
    }

    @Test fun summary_spans_days() {
        val t = listOf("2026-12-16T22:00", "2026-12-16T23:00", "2026-12-17T00:00", "2026-12-17T01:00")
        val a = AlertRules.evaluate(HourlyData(t, gusts = listOf(80.0, 80.0, 80.0, 80.0))).single()
        assertEquals("Viento fuerte, rachas de 80 km/h, de 22:00 (16/12) a 01:00 (17/12)", a.summary)
    }
}
