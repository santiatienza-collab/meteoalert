package com.meteoalert.miapp

import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.FeedException
import com.meteoalert.miapp.data.FilePrecipStore
import com.meteoalert.miapp.data.HttpGetter
import com.meteoalert.miapp.data.PrecipBatch
import com.meteoalert.miapp.data.PrecipForecastFeed
import com.meteoalert.miapp.data.PrecipForecastParser
import com.meteoalert.miapp.data.PrecipGrid
import com.meteoalert.miapp.data.PrecipPlan
import com.meteoalert.miapp.data.PrecipStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrecipForecastTest {
    private val now = 1797451200_000L + 49 * 60_000L // 2026-12-16 20:49 UTC; fixture: horas 20..24 UTC
    private val bodies = listOf(Fixtures.text("precip_grid_0_2026-12-16.json"), Fixtures.text("precip_grid_1_2026-12-16.json"))
    private val urls = listOf("u0", "u1")
    private val plan = PrecipPlan(
        listOf(PrecipBatch("u0", PrecipGrid.coarsePoints.take(150))),
        listOf(PrecipBatch("u1", PrecipGrid.finePoints.take(114))),
    )

    private fun feed(
        http: HttpGetter, t: () -> Long = { now }, sleep: (Long) -> Unit = {},
        store: PrecipStore? = null, budget: Int = 8000, perMinute: Int = 540,
    ) = PrecipForecastFeed(http, t, sleep, plan = plan, store = store, background = false, dailyBudget = budget, perMinute = perMinute)

    @Test fun gridIsFinerChunkedAndCoarseFirst() {
        assertEquals(519, PrecipGrid.coarsePoints.size)
        assertEquals(1881 + 55, PrecipGrid.points.size)
        assertEquals(PrecipGrid.points.size, PrecipGrid.points.toSet().size)
        val pl = PrecipGrid.plan()
        assertEquals(4, pl.coarse.size)
        assertTrue((pl.coarse + pl.fine).all { it.points.size <= 150 && it.url.contains("forecast_hours=5") })
        assertTrue(PrecipGrid.points.any { it.first < 30 }) // Canarias
    }

    @Test fun parsesNextThreeHoursInOrder() {
        val cells = PrecipForecastParser.parse(bodies[0], now)
        assertEquals(150, cells.size)
        assertTrue(cells.all { it.mm.size == 3 && it.mm.all { v -> v >= 0 && !v.isNaN() } })
        assertTrue(cells.all { !it.lat.isNaN() && !it.lon.isNaN() })
    }

    @Test fun missingHoursBecomeZero() {
        val cells = PrecipForecastParser.parse(bodies[0], now + 24 * 3_600_000L) // fuera del rango del fixture
        assertTrue(cells.all { it.mm == listOf(0.0, 0.0, 0.0) })
    }

    @Test fun nullAndNanBecomeZero() {
        val b = """{"latitude":40.0,"longitude":-3.0,"hourly":{"time":[0,3600,7200,10800],"precipitation":[1.0,null,2.5,-1]}}"""
        val c = PrecipForecastParser.parse(b, 0).single()
        assertEquals(listOf(0.0, 2.5, 0.0), c.mm)
    }

    @Test(expected = FeedException::class) fun badJsonIsTyped() { PrecipForecastParser.parse("<html>", now) }

    @Test fun feedCachesWithinTtlAndRefreshesAfter() {
        var calls = 0; var t = now
        val feed = feed({ u -> calls++; bodies[urls.indexOf(u)] }, { t })
        val f = feed.fetch()!!
        assertEquals(PrecipGrid.STEP, f.stepDeg, 0.0); assertEquals(1797451200_000L, f.baseTimeMs); assertEquals(2, calls)
        assertTrue(f.cells.size > 264) // 264 descargadas + interpoladas
        feed.fetch(); assertEquals(2, calls)
        t += 61 * 60_000L; feed.fetch(); assertEquals(4, calls)
        feed.fetch(force = true); assertEquals(6, calls)
    }

    @Test fun offlineFallsBackToLastKnownOrNull() {
        var fail = false; var t = now
        val feed = feed({ u -> if (fail) throw FeedException(FeedError.Network) else bodies[urls.indexOf(u)] }, { t })
        fail = true; assertNull(feed.fetch())
        fail = false; assertNotNull(feed.fetch())
        fail = true; t += 120 * 60_000L; assertNotNull(feed.fetch())
    }

    @Test fun retriesTransientErrors() {
        var n = 0
        assertNotNull(feed({ u -> if (n++ == 0) throw FeedException(FeedError.Timeout) else bodies[urls.indexOf(u)] }).fetch())
    }

    @Test fun fineFailureKeepsCoarseGrid() {
        val f = feed({ u -> if (u == "u1") throw FeedException(FeedError.Http(500)) else bodies[0] }).fetch()!!
        assertEquals(PrecipGrid.COARSE_STEP, f.stepDeg, 0.0); assertEquals(150, f.cells.size)
    }

    @Test fun rateLimitWaitsAndRetries() {
        var n = 0; val waits = ArrayList<Long>()
        val f = feed({ u -> if (n++ == 0) throw FeedException(FeedError.RateLimited) else bodies[urls.indexOf(u)] }, sleep = { waits += it })
        assertNotNull(f.fetch()); assertTrue(waits.any { it >= 60_000 })
    }

    @Test fun dailyBudgetStopsRefinement() {
        var calls = 0
        val f = feed({ u -> calls++; bodies[urls.indexOf(u)] }, budget = 150).fetch()!!
        assertEquals(1, calls); assertEquals(PrecipGrid.COARSE_STEP, f.stepDeg, 0.0)
    }

    @Test fun perMinuteWindowThrottles() {
        var t = now; val waits = ArrayList<Long>()
        feed({ u -> bodies[urls.indexOf(u)] }, { t }, { waits += it; t += it }, perMinute = 200).fetch()
        assertTrue(waits.isNotEmpty() && waits.all { it <= 60_000 }) // 150 + 114 > 200 -> espera
    }

    @Test fun diskCacheServesWithoutNetwork() {
        val file = java.io.File.createTempFile("precip", ".json")
        val st = FilePrecipStore(file)
        var calls = 0
        feed({ u -> calls++; bodies[urls.indexOf(u)] }, store = st).fetch()
        assertEquals(2, calls)
        val f = feed({ calls++; throw FeedException(FeedError.Network) }, store = st).fetch()
        assertEquals(2, calls); assertEquals(PrecipGrid.STEP, f!!.stepDeg, 0.0)
        file.delete()
    }
}
