package com.meteoalert.miapp

import com.meteoalert.miapp.data.*
import org.junit.Assert.*
import org.junit.Test

class RequestBudgetTest {
    @Test fun minuteLimitBlocksThenReleases() {
        var t = 1_000_000_000L
        val b = RequestBudget(clock = { t }, perMinute = 100, daily = 1000)
        b.acquire(60); b.record(60)
        assertThrows(FeedException::class.java) { b.acquire(60) }
        t += 61_000
        b.acquire(60)
    }

    @Test fun dailyLimitExhaustsAndTtlGrows() {
        val b = RequestBudget(clock = { 5_000_000_000L }, perMinute = 10_000, daily = 1000)
        assertEquals(1, b.ttlFactor())
        b.record(600); assertEquals(2, b.ttlFactor())
        b.record(300); assertEquals(4, b.ttlFactor())
        b.record(100); assertTrue(b.exhausted())
        assertThrows(FeedException::class.java) { b.acquire(1) }
    }

    @Test fun rateLimitedPausesOneMinute() {
        var t = 5_000_000_000L
        val b = RequestBudget(clock = { t })
        b.rateLimited(); assertTrue(b.exhausted())
        t += 60_001; assertFalse(b.exhausted())
    }

    @Test fun multiPointKeepsWorstZoneWithPlace() {
        val zs = listOf(Zone("A-0", "AND", "Sevilla", 37.0, -5.0), Zone("A-1", "AND", "Málaga", 36.0, -4.0))
        fun loc(p: Double) = "{\"hourly\":{\"time\":[" + (0 until 80).joinToString(",") { "\"t$it\"" } + "],\"precipitation\":[" +
            (0 until 80).joinToString(",") { if (it >= 74) p.toString() else "0" } + "]}}"
        val body = "[" + loc(0.0) + "," + loc(20.0) + "]"
        val feed = OpenMeteoAlertsFeed(http = { u -> if (u.contains("api.open-meteo")) body else throw FeedException(FeedError.Http(400)) },
            sleep = {}, zones = zs, budget = { null })
        val r = feed.fetchAlerts(listOf(Community("AND", "Andalucía", 37.0, -5.0)))
        val a = r.getValue("AND").firstOrNull { it.type == AlertType.RAIN }
        assertNotNull(a); assertEquals("Málaga", a!!.place)
    }
}
