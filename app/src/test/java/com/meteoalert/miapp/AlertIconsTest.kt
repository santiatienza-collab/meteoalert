package com.meteoalert.miapp

import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.map.AlertGrouping
import com.meteoalert.miapp.map.AlertIcons
import com.meteoalert.miapp.map.DebugAlerts
import com.meteoalert.miapp.map.MapAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertIconsTest {
    @Test fun aliasesAndUnknownKeys() {
        assertEquals("SNOW_COLD", AlertIcons.normalize("snow"))
        assertEquals("SNOW_COLD", AlertIcons.normalize("COLD"))
        assertFalse(AlertIcons.isKnown("XYZ"))
        assertEquals("Xyz", AlertIcons.label("xyz")) // genérico, sin excepción
        assertTrue(AlertIcons.order("XYZ") > AlertIcons.order("COASTAL"))
    }

    @Test fun fifteenPlannedTypes() {
        val keys = AlertIcons.all.map { it.key }
        assertEquals(15, keys.size)
        assertEquals(keys.size, keys.toSet().size)
        listOf("FLOOD", "RAIN", "STORM", "WIND", "FROST", "WAVES", "SNOW_COLD", "HEAT", "FOG", "DUST", "UV", "AIR", "FIRE", "AVALANCHE", "COASTAL")
            .forEach { assertTrue(it, it in keys) }
    }

    @Test fun groupingRedFirstAndHidden() {
        val a = listOf(
            MapAlert("A", "RAIN", Severity.YELLOW), MapAlert("A", "STORM", Severity.RED), MapAlert("A", "RAIN", Severity.YELLOW),
            MapAlert("B", "HEAT", Severity.ORANGE), MapAlert("B", "FOG", Severity.YELLOW),
        )
        val g = AlertGrouping.group(a)
        assertEquals(listOf("A", "B"), g.map { it.communityId })
        assertEquals(listOf("STORM", "RAIN"), g[0].items.map { it.typeKey }) // duplicado eliminado, rojo primero
        val h = AlertGrouping.group(a, hidden = setOf("STORM", "HEAT"))
        assertEquals(Severity.YELLOW, h.first { it.communityId == "A" }.maxSeverity)
        assertEquals(1, h.first { it.communityId == "B" }.items.size)
        assertEquals(2, AlertGrouping.counts(a)["RAIN"].let { 1 + (it ?: 0) }) // RAIN en 1 comunidad
    }

    @Test fun debugSamplesCoverAllTypesWithSeaPoints() {
        val keys = DebugAlerts.samples.map { AlertIcons.normalize(it.typeKey) }.toSet()
        assertTrue(AlertIcons.all.all { it.key in keys })
        assertTrue(DebugAlerts.samples.any { it.typeKey == "WAVES" && it.lat != null })
    }
}
