package com.meteoalert.miapp

import com.meteoalert.miapp.data.*
import org.junit.Assert.*
import org.junit.Test

class FeedsTest {
    private val multi = """[
      {"latitude":40.4,"longitude":-3.7,"current":{"time":"2026-12-16T20:00","temperature_2m":7.7,"wind_speed_10m":3.7,"weather_code":3}},
      {"latitude":41.6,"longitude":-0.9,"current":{"temperature_2m":null,"wind_speed_10m":1.0,"weather_code":1}},
      {"latitude":35.0,"longitude":-2.9,"current":{"temperature_2m":999,"wind_speed_10m":1.0,"weather_code":1}}]"""

    private fun fc(temp: String, code: String = "1,1,1") =
        """{"hourly":{"time":["t0","t1","t2"],"temperature_2m":[$temp],"weather_code":[$code]}}"""

    @Test fun parseCurrent_validatesAndSkipsBad() {
        val r = OpenMeteoParser.parseCurrent(multi)
        assertEquals(1, r.size)
        assertEquals(7.7, r[0].celsius, 0.001)
        assertEquals(TempPoint(40.4, -3.7, 7.7), r[0].toTempPoint())
    }

    @Test fun parseForecast_singleAndArray_withNulls() {
        val one = OpenMeteoParser.parseForecast(fc("1,null,3"))
        assertEquals(1, one.size)
        assertTrue(one[0].temperature[1].isNaN())
        assertEquals(2, OpenMeteoParser.parseForecast("[" + fc("1,2,3") + "," + fc("4,5,6") + "]").size)
    }

    @Test fun parse_garbage_isTypedError() {
        val e = runCatching { OpenMeteoParser.parseForecast("<html>") }.exceptionOrNull() as FeedException
        assertTrue(e.error is FeedError.Parse)
    }

    @Test fun episode_startEnd() {
        val t = (0..5).map { "h$it" }
        val a = AlertRules.evaluate(HourlyData(t, temperature = listOf(20.0, 37.0, 40.0, 38.0, 20.0, 37.0))).single()
        assertEquals("h2", a.whenIso); assertEquals("h1", a.startIso); assertEquals("h3", a.endIso)
        assertTrue(a.advice.isNotEmpty())
    }

    @Test fun allTypesHaveAdvice() = AlertType.values().forEach { assertTrue(SafetyAdvice.forType(it).isNotEmpty()) }

    @Test fun communities_19() {
        assertEquals(19, Communities.all.size)
        assertEquals(19, Communities.all.map { it.id }.toSet().size)
    }

    @Test fun retry_backoffThenSuccess() {
        val sleeps = mutableListOf<Long>(); var n = 0
        val r = withRetry(sleep = { sleeps += it }) { if (++n < 3) throw FeedException(FeedError.Network) else "ok" }
        assertEquals("ok", r); assertEquals(listOf(500L, 1000L), sleeps)
    }

    @Test fun retry_doesNotRetryParseOr4xx() {
        var n = 0
        runCatching { withRetry(sleep = {}) { n++; throw FeedException(FeedError.Http(404)) } }
        assertEquals(1, n)
    }

    private class FakeFeed(var fail: FeedError? = null) : AlertsFeed {
        var calls = 0
        override fun fetchAlerts(communities: List<Community>): Map<String, List<WeatherAlert>> {
            calls++
            fail?.let { throw FeedException(it) }
            return communities.associate { it.id to if (it.id == "AND") listOf(
                WeatherAlert(AlertType.HEAT, Severity.YELLOW, "x", "t"), WeatherAlert(AlertType.WIND, Severity.RED, "y", "t")) else emptyList() }
        }
    }

    @Test fun repo_cacheTtl_groupingAndOfflineFallback() {
        var now = 0L
        val feed = FakeFeed()
        val repo = AlertsRepository(feed, ttlMs = 600_000, clock = { now })
        val s1 = repo.getAlerts() as AlertsResult.Success
        assertFalse(s1.fromCache)
        assertEquals(Severity.RED, s1.data.maxSeverity()["AND"])
        assertNull(s1.data.maxSeverity()["MAD"])
        now = 599_000; assertTrue((repo.getAlerts() as AlertsResult.Success).fromCache); assertEquals(1, feed.calls)
        now = 601_000; feed.fail = FeedError.Network
        val e = repo.getAlerts() as AlertsResult.Error
        assertSame(s1.data, e.cached); assertEquals(2, feed.calls)
    }

    @Test fun repo_errorWithoutCache() {
        val r = AlertsRepository(FakeFeed(FeedError.Timeout)).getAlerts() as AlertsResult.Error
        assertNull(r.cached)
    }

    @Test fun openMeteoFeed_batchesIntoThreeRequests() {
        val urls = mutableListOf<String>()
        val n = Communities.all.size
        val fcJson = "[" + List(n) { fc("20,20,20") }.joinToString(",") + "]"
        val feed = OpenMeteoAlertsFeed(http = { u -> urls += u; if (u.contains("api.open-meteo")) fcJson else throw FeedException(FeedError.Http(400)) }, sleep = {}, zones = emptyList())
        val r = feed.fetchAlerts(Communities.all)
        assertEquals(n, r.size)
        assertEquals(3, urls.count { it.contains("latitude=") && !it.contains("marine") && !it.contains("air") } + 2)
        assertTrue(urls.first().contains("latitude=37.39,"))
    }
}
