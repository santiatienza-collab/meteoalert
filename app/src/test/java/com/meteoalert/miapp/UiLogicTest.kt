package com.meteoalert.miapp

import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.AlertsResult
import com.meteoalert.miapp.data.AlertsSnapshot
import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert
import com.meteoalert.miapp.ui.AlertsLogic
import com.meteoalert.miapp.ui.DataState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UiLogicTest {
    private fun a(t: AlertType, s: Severity, start: String = "2026-01-01T10:00") =
        WeatherAlert(t, s, "d", start, start, start)

    private val snap = AlertsSnapshot(
        mapOf(
            "AND" to listOf(a(AlertType.RAIN, Severity.YELLOW), a(AlertType.HEAT, Severity.RED)),
            "GAL" to listOf(a(AlertType.RAIN, Severity.ORANGE)),
            "MAD" to emptyList(),
        ),
        1000L,
    )

    @Test fun rowsSortedBySeverityThenName() {
        val r = AlertsLogic.rows(snap, emptySet())
        assertEquals("AND", r[0].community.id)
        assertEquals("GAL", r[1].community.id)
        assertEquals(Severity.RED, r[0].alerts.first().severity) // alertas dentro, más graves primero
        assertEquals(null, r.last().maxSeverity)
    }

    @Test fun filterKeepsOnlyMatchingTypes() {
        val r = AlertsLogic.rows(snap, setOf(AlertType.RAIN))
        assertEquals(listOf("GAL", "AND"), r.map { it.community.id })
        assertTrue(r.all { row -> row.alerts.all { it.type == AlertType.RAIN } })
        assertEquals(Severity.YELLOW, r[1].maxSeverity)
    }

    @Test fun toggleAndTypes() {
        assertEquals(setOf(AlertType.HEAT), AlertsLogic.toggle(emptySet(), AlertType.HEAT))
        assertEquals(emptySet<AlertType>(), AlertsLogic.toggle(setOf(AlertType.HEAT), AlertType.HEAT))
        assertEquals(listOf(AlertType.RAIN, AlertType.HEAT), AlertsLogic.availableTypes(snap))
    }

    @Test fun notifiableOnlyOrangeAndRed() {
        val n = AlertsLogic.notifiable(snap.alertsFor("AND") + snap.alertsFor("GAL"))
        assertEquals(setOf(Severity.RED, Severity.ORANGE), n.map { it.severity }.toSet())
    }

    @Test fun resultMapping() {
        assertTrue(AlertsLogic.toDataState(AlertsResult.Success(snap, false)) is DataState.Success)
        val off = AlertsLogic.toDataState(AlertsResult.Error(FeedError.Network, snap)) as DataState.Success
        assertEquals(FeedError.Network, off.offlineError)
        assertTrue(AlertsLogic.toDataState(AlertsResult.Error(FeedError.Network, null)) is DataState.Error)
    }

    @Test fun timeFormatting() {
        assertEquals("actualizado ahora", AlertsLogic.ageLabel(AlertsLogic.ageMinutes(1000, 5000)))
        assertEquals("actualizado hace 12 min", AlertsLogic.ageLabel(12))
        assertEquals("actualizado hace 2 h", AlertsLogic.ageLabel(125))
        assertEquals("16/12 14:00", AlertsLogic.formatIso("2026-12-16T14:00"))
        assertEquals("AND", AlertsLogic.communityOfKey(AlertsLogic.alertKey("AND", AlertType.HEAT)))
    }
}
