package com.meteoalert.miapp

import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.FeedException
import com.meteoalert.miapp.data.HttpGetter
import com.meteoalert.miapp.data.PrecipForecastFeed
import com.meteoalert.miapp.data.PrecipForecastParser
import com.meteoalert.miapp.data.PrecipGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrecipForecastTest {
    private val now = 1797451200_000L + 49 * 60_000L // 2026-12-16 20:49 UTC; fixture: horas 20..24 UTC
    private val bodies = listOf(Fixtures.text("precip_grid_0_2026-12-16.json"), Fixtures.text("precip_grid_1_2026-12-16.json"))
    private val urls = listOf("u0", "u1")

    @Test fun gridSizeIsReasonableAndChunked() {
        assertEquals(511, PrecipGrid.points.size)
        assertEquals(4, PrecipGrid.urls().size)
        assertTrue(PrecipGrid.urls().all { it.contains("forecast_hours=5") })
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
        val http = HttpGetter { u -> calls++; bodies[urls.indexOf(u)] }
        val feed = PrecipForecastFeed(http, { t }, {}, urls = urls)
        val f = feed.fetch()!!
        assertEquals(264, f.cells.size); assertEquals(1797451200_000L, f.baseTimeMs); assertEquals(2, calls)
        feed.fetch(); assertEquals(2, calls)
        t += 31 * 60_000L; feed.fetch(); assertEquals(4, calls)
        feed.fetch(force = true); assertEquals(6, calls)
    }

    @Test fun offlineFallsBackToLastKnownOrNull() {
        var fail = false; var t = now
        val http = HttpGetter { u -> if (fail) throw FeedException(FeedError.Network) else bodies[urls.indexOf(u)] }
        val feed = PrecipForecastFeed(http, { t }, {}, urls = urls)
        fail = true; assertNull(feed.fetch())
        fail = false; assertNotNull(feed.fetch())
        fail = true; t += 60 * 60_000L; assertNotNull(feed.fetch())
    }

    @Test fun retriesTransientErrors() {
        var n = 0
        val http = HttpGetter { u -> if (n++ == 0) throw FeedException(FeedError.Timeout) else bodies[urls.indexOf(u)] }
        assertNotNull(PrecipForecastFeed(http, { now }, {}, urls = urls).fetch())
    }
}
