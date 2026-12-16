package com.meteoalert.miapp

import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.AlertsResult
import com.meteoalert.miapp.data.AlertsSnapshot
import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert
import com.meteoalert.miapp.ui.AlertsLogic
import com.meteoalert.miapp.ui.AppSettings
import com.meteoalert.miapp.ui.NoticeKind
import com.meteoalert.miapp.ui.RadarSpeed
import com.meteoalert.miapp.ui.ThemeMode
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

    @Test fun rowsOnlyWithAlertsSortedBySeverity() {
        val r = AlertsLogic.rows(snap)
        assertEquals(listOf("AND", "GAL"), r.map { it.community.id }) // MAD sin avisos no aparece
        assertEquals(Severity.RED, r[0].alerts.first().severity)
    }

    @Test fun areaFilterShowsOnlyThatCommunityEvenIfEmpty() {
        assertEquals(listOf("MAD"), AlertsLogic.rows(snap, emptySet(), "MAD").map { it.community.id })
        assertTrue(AlertsLogic.rows(snap, emptySet(), "MAD").single().alerts.isEmpty())
        assertEquals(1, AlertsLogic.rows(snap, emptySet(), "GAL").single().alerts.size)
    }

    @Test fun hiddenTypesAreExcludedAndAffectSeverity() {
        val hidden = setOf("HEAT")
        val r = AlertsLogic.rows(snap, hidden)
        assertEquals(listOf("GAL", "AND"), r.map { it.community.id })
        assertEquals(Severity.YELLOW, AlertsLogic.severityMap(snap, hidden)["AND"]) // el relleno ya no es rojo
        assertEquals(Severity.RED, AlertsLogic.severityMap(snap, emptySet())["AND"])
        assertEquals(null, AlertsLogic.severityMap(snap, emptySet())["MAD"])
    }

    @Test fun toggleAndTypes() {
        assertEquals(setOf("HEAT"), AlertsLogic.toggleHidden(emptySet(), "HEAT"))
        assertEquals(emptySet<String>(), AlertsLogic.toggleHidden(setOf("HEAT"), "HEAT"))
        assertEquals(listOf("RAIN", "HEAT"), AlertsLogic.availableTypes(snap).map { it.key })
    }

    @Test fun sharedSelectionOpensAndScrolls() {
        // Con avisos: aparece en la lista general (sin filtro de area); sin avisos: se filtra por ella.
        assertEquals(null, AlertsLogic.areaForOpen(snap, "AND", emptySet()))
        assertEquals("MAD", AlertsLogic.areaForOpen(snap, "MAD", emptySet()))
        assertEquals("AND", AlertsLogic.areaForOpen(snap, "AND", setOf("HEAT", "RAIN")))
        assertEquals(1, AlertsLogic.indexOfRow(AlertsLogic.rows(snap), "GAL"))
        assertEquals(-1, AlertsLogic.indexOfRow(AlertsLogic.rows(snap), "MAD"))
    }

    @Test fun mapAlertsKeepTypeAndSeaPoint() {
        val s = AlertsSnapshot(mapOf("GAL" to listOf(WeatherAlert(AlertType.WAVES, Severity.ORANGE, "d", "x", "2026-01-01T10:00", "2026-01-01T10:00", lat = 43.6, lon = -9.6))), 1L)
        val m = AlertsLogic.mapAlerts(s).single()
        assertEquals("WAVES", m.typeKey); assertEquals(43.6, m.lat!!, 0.0)
    }

    @Test fun oneNoticeAtATimeByPriority() {
        assertEquals(NoticeKind.OFFLINE, AlertsLogic.activeNotice(true, true, true))
        assertEquals(NoticeKind.NOTIFS, AlertsLogic.activeNotice(false, true, true))
        assertEquals(NoticeKind.WELCOME, AlertsLogic.activeNotice(false, false, true))
        assertEquals(null, AlertsLogic.activeNotice(false, false, false))
    }

    @Test fun defaultsAreDarkAndThemeResolution() {
        assertEquals(ThemeMode.DARK, AppSettings().mode)
        assertTrue(AppSettings().isDark(systemDark = false))
        assertTrue(!AppSettings(mode = ThemeMode.LIGHT).isDark(true))
        assertTrue(AppSettings(mode = ThemeMode.SYSTEM).isDark(true))
        assertEquals(1120L, RadarSpeed.NORMAL.frameMs)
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
