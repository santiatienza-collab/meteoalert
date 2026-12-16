package com.meteoalert.miapp

import com.meteoalert.miapp.data.AlertMerger
import com.meteoalert.miapp.data.AlertSource
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.AlertsFeed
import com.meteoalert.miapp.data.AlertsJson
import com.meteoalert.miapp.data.AlertsRepository
import com.meteoalert.miapp.data.AlertsResult
import com.meteoalert.miapp.data.AlertsSnapshot
import com.meteoalert.miapp.data.AlertsStore
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.Community
import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.FeedException
import com.meteoalert.miapp.data.FileAlertsStore
import com.meteoalert.miapp.data.MergedAlertsFeed
import com.meteoalert.miapp.data.MeteoAlarm
import com.meteoalert.miapp.data.MeteoAlarmParser
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OfficialAndCacheTest {
    private val now = MeteoAlarmParser.parseTime("2026-12-16T12:00:00+01:00")!!

    private fun warning(
        id: String, level: String, type: String, expires: String,
        refs: String = "", status: String = "Actual", msg: String = "Alert",
    ): String {
        val r = if (refs.isEmpty()) "" else ",\"references\":\"$refs\""
        return "{\"alert\":{\"identifier\":\"$id\",\"status\":\"$status\",\"msgType\":\"$msg\"$r,\"info\":[{\"language\":\"es-ES\"," +
            "\"onset\":\"2026-12-16T10:00:00+01:00\",\"expires\":\"$expires\",\"description\":\"d\"," +
            "\"parameter\":[{\"valueName\":\"awareness_level\",\"value\":\"$level\"},{\"valueName\":\"awareness_type\",\"value\":\"$type\"}]," +
            "\"area\":[{\"areaDesc\":\"Zona X\",\"geocode\":[{\"value\":\"ES192\",\"valueName\":\"EMMA_ID\"}]}]}]}}"
    }

    private fun body(vararg w: String) = "{\"warnings\":[${w.joinToString(",")}]}"

    @Test fun zone_mapping_edges() {
        assertEquals("AND", MeteoAlarm.communityOf("ES070"))
        assertEquals("CAT", MeteoAlarm.communityOf("ES192"))
        assertEquals("CAT", MeteoAlarm.communityOf("ES890"))
        assertEquals("CEU", MeteoAlarm.communityOf("ES871"))
        assertEquals("CAN", MeteoAlarm.communityOf("ES889"))
        assertNull(MeteoAlarm.communityOf("ES999"))
        assertNull(MeteoAlarm.communityOf("xx"))
    }

    @Test fun parse_filters_green_expired_cancel_nonactual_and_superseded() {
        val future = "2026-12-17T10:00:00+01:00"
        val b = body(
            warning("a", "2; yellow; Moderate", "4; Fog", future),
            warning("green", "1; green; Minor", "4; Fog", future),
            warning("old", "3; orange; Severe", "1; Wind", "2026-12-15T10:00:00+01:00"),
            warning("cancel", "3; orange; Severe", "1; Wind", future, msg = "Cancel"),
            warning("test", "3; orange; Severe", "1; Wind", future, status = "Test"),
            warning("fire", "3; orange; Severe", "8; forest-fire", future),
            warning("v1", "3; orange; Severe", "10; Rain", future),
            warning("v2", "2; yellow; Moderate", "10; Rain", future, refs = "AEMET,v1,2026-12-16T09:00:00+01:00", msg = "Update"),
        )
        assertEquals(listOf("a", "fire", "v2"), MeteoAlarmParser.parse(b, now).map { it.identifier })
    }

    @Test fun parse_garbage_is_typed_error() {
        try {
            MeteoAlarmParser.parse("<html>", now)
            error("debía fallar")
        } catch (e: FeedException) {
            assertTrue(e.error is FeedError.Parse)
        }
    }

    @Test fun time_parsing_accepts_minus_zero_offset() {
        val a = MeteoAlarmParser.parseTime("2026-12-16T00:00:00-00:00")!!
        assertEquals(MeteoAlarmParser.parseTime("2026-12-16T00:00:00+00:00"), a)
        assertNull(MeteoAlarmParser.parseTime("basura"))
    }

    private fun alert(t: AlertType, s: Severity, src: AlertSource = AlertSource.FORECAST) =
        WeatherAlert(t, s, "d", "2026-12-16T10:00", source = src)

    @Test fun merge_official_wins_and_forecast_red_capped() {
        val f = mapOf("X" to listOf(alert(AlertType.FOG, Severity.ORANGE), alert(AlertType.HEAT, Severity.RED), alert(AlertType.WIND, Severity.YELLOW)))
        val o = mapOf("X" to listOf(alert(AlertType.FOG, Severity.YELLOW, AlertSource.OFFICIAL)))
        val m = AlertMerger.merge(f, o).getValue("X")
        assertEquals(Severity.YELLOW, m.single { it.type == AlertType.FOG }.severity)
        assertEquals(AlertSource.OFFICIAL, m.single { it.type == AlertType.FOG }.source)
        assertEquals(Severity.ORANGE, m.single { it.type == AlertType.HEAT }.severity)
        assertTrue(m.single { it.type == AlertType.HEAT }.summary.contains("sin aviso oficial"))
    }

    @Test fun merge_without_official_keeps_forecast() {
        val f = mapOf("X" to listOf(alert(AlertType.HEAT, Severity.RED)))
        assertEquals(Severity.RED, AlertMerger.merge(f, null).getValue("X").single().severity)
    }

    private class Feed(val result: Map<String, List<WeatherAlert>>? = null, val err: FeedError? = null) : AlertsFeed {
        override fun fetchAlerts(communities: List<Community>): Map<String, List<WeatherAlert>> {
            if (err != null) throw FeedException(err)
            return result!!
        }
    }

    @Test fun mergedFeed_degrades_gracefully() {
        val c = listOf(Communities.all[0])
        val f = Feed(mapOf("AND" to listOf(alert(AlertType.RAIN, Severity.YELLOW))))
        val o = Feed(mapOf("AND" to listOf(alert(AlertType.WIND, Severity.ORANGE, AlertSource.OFFICIAL))))
        val both = MergedAlertsFeed(f, o).fetch(c)
        assertTrue(both.officialAvailable)
        assertEquals(2, both.byCommunity.getValue("AND").size)
        val noOff = MergedAlertsFeed(f, Feed(err = FeedError.Http(500))).fetch(c)
        assertTrue(!noOff.officialAvailable)
        assertEquals(1, noOff.byCommunity.getValue("AND").size)
        val onlyOff = MergedAlertsFeed(Feed(err = FeedError.Network), o).fetch(c)
        assertTrue(onlyOff.officialAvailable)
        assertEquals(AlertType.WIND, onlyOff.byCommunity.getValue("AND").single().type)
        try {
            MergedAlertsFeed(Feed(err = FeedError.Timeout), Feed(err = FeedError.Network)).fetch(c)
            error("x")
        } catch (e: FeedException) {
            assertEquals(FeedError.Timeout, e.error)
        }
    }

    private val snap = AlertsSnapshot(
        mapOf(
            "ARA" to listOf(WeatherAlert(AlertType.FOG, Severity.YELLOW, "d", "w", "s", "e", AlertSource.OFFICIAL, "Niebla, ñ", listOf("Z1", "Z2"))),
            "MAD" to emptyList(),
        ),
        fetchedAtMs = 1_000L, officialAvailable = true,
    )

    @Test fun json_roundtrip_and_corruption() {
        assertEquals(snap, AlertsJson.fromJson(AlertsJson.toJson(snap)))
        assertNull(AlertsJson.fromJson("{no json"))
        assertNull(AlertsJson.fromJson("{\"v\":99,\"fetchedAtMs\":1,\"alerts\":{}}"))
        assertEquals(500L, snap.ageMs(1_500L))
    }

    @Test fun file_store_and_repo_offline_after_restart() {
        val dir = File(System.getProperty("java.io.tmpdir"), "meteoalert-test-${System.nanoTime()}").apply { mkdirs() }
        val file = File(dir, "alerts.json")
        val store = FileAlertsStore(file)
        assertNull(store.load())
        var t = 1_000L
        val ara = listOf(Communities.byId("ARA")!!)
        val repo1 = AlertsRepository(Feed(mapOf("ARA" to snap.byCommunity.getValue("ARA"))), ara, clock = { t }, store = store)
        assertTrue(repo1.getAlerts() is AlertsResult.Success)
        assertTrue(file.exists())
        // "reinicio": repositorio nuevo, red caída -> Error con la caché del disco y su edad
        t = 9_000_000L
        val repo2 = AlertsRepository(Feed(err = FeedError.Network), ara, clock = { t }, store = store)
        val r = repo2.getAlerts() as AlertsResult.Error
        assertNotNull(r.cached)
        assertEquals(1, r.cached!!.alertsFor("ARA").size)
        assertEquals(9_000_000L - 1_000L, r.cached!!.ageMs(t))
        assertEquals(r.cached, repo2.lastKnown())
        file.writeText("basura") // caché corrupta no rompe
        assertNull(AlertsRepository(Feed(err = FeedError.Network), clock = { t }, store = store).lastKnown())
        dir.deleteRecursively()
    }

    @Test fun repo_fresh_disk_cache_avoids_network() {
        val store = object : AlertsStore {
            override fun load() = snap
            override fun save(snapshot: AlertsSnapshot) {}
        }
        val repo = AlertsRepository(Feed(err = FeedError.Network), clock = { 2_000L }, store = store)
        assertTrue((repo.getAlerts() as AlertsResult.Success).fromCache)
    }
}
