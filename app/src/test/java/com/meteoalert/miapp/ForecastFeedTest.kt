package com.meteoalert.miapp

import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.FeedException
import com.meteoalert.miapp.data.ForecastParser
import com.meteoalert.miapp.data.ForecastRepository
import com.meteoalert.miapp.data.ForecastResult
import com.meteoalert.miapp.data.ForecastUrl
import com.meteoalert.miapp.data.HttpGetter
import com.meteoalert.miapp.data.WeatherCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File

/** Sin red: todo con el fixture real capturado (2026-12-17) o fakes. */
class ForecastFeedTest {
    private val body get() = Fixtures.text("forecast7d_2026-12-17.json")

    @Test fun parses_real_fixture_19_communities_7_days() {
        val m = ForecastParser.parse(body, Communities.all)
        assertEquals(19, m.size)
        m.values.forEach { f ->
            assertEquals(7, f.days.size)
            assertEquals(168, f.hours.size)
            assertEquals(24, f.hoursOf(3).size)
            assertTrue(f.days.all { it.tMax >= it.tMin })
        }
        val h = m.getValue("MAD").hourAt(0, 12)!!
        assertEquals(12, h.hour)
        assertTrue(h.isDay)
        assertTrue(h.temp > -30 && h.temp < 50)
        assertEquals(false, m.getValue("MAD").hourAt(0, 2)!!.isDay)
    }

    @Test fun wrong_point_count_is_parse_error() {
        try { ForecastParser.parse(body, Communities.all.take(3)); throw AssertionError("debía fallar") }
        catch (e: FeedException) { assertTrue(e.error is FeedError.Parse) }
        try { ForecastParser.parse("no json", Communities.all); throw AssertionError("debía fallar") }
        catch (e: FeedException) { assertTrue(e.error is FeedError.Parse) }
    }

    @Test fun url_has_all_points_and_params() {
        val u = ForecastUrl.build(Communities.all)
        assertTrue(u.contains("forecast_days=7") && u.contains("timezone=Europe/Madrid") && u.contains("wind_speed_unit=kmh"))
        assertTrue(u.contains("is_day") && u.contains("precipitation_probability_max"))
        assertEquals(19, u.substringAfter("latitude=").substringBefore("&").split(",").size)
    }

    @Test fun wmo_mapping() {
        assertEquals("W_CLEAR", WeatherCodes.iconKey(0, true))
        assertEquals("W_MOON", WeatherCodes.iconKey(0, false))
        assertEquals("W_PARTLY", WeatherCodes.iconKey(2, true))
        assertEquals("W_PARTLY_NIGHT", WeatherCodes.iconKey(2, false))
        assertEquals("W_OVERCAST", WeatherCodes.iconKey(3))
        assertEquals("W_FOG", WeatherCodes.iconKey(48))
        assertEquals("W_RAIN", WeatherCodes.iconKey(53))
        assertEquals("W_RAIN", WeatherCodes.iconKey(63))
        assertEquals("W_SLEET", WeatherCodes.iconKey(67))
        assertEquals("W_SNOW", WeatherCodes.iconKey(73))
        assertEquals("W_SHOWER", WeatherCodes.iconKey(81))
        assertEquals("W_SNOW", WeatherCodes.iconKey(85))
        assertEquals("W_STORM", WeatherCodes.iconKey(95))
        assertEquals("Tormenta", WeatherCodes.label(95))
        assertEquals("Niebla", WeatherCodes.label(45))
    }

    private class Fake(val responses: ArrayDeque<Any>) : HttpGetter {
        var calls = 0
        override fun get(url: String): String {
            calls++
            val r = responses.removeFirst()
            if (r is FeedException) throw r
            return r as String
        }
    }

    @Test fun cache_ttl_and_no_burst_on_429() {
        var now = 1_000_000L
        val http = Fake(ArrayDeque(listOf(body, FeedException(FeedError.RateLimited), body)))
        val repo = ForecastRepository(http, clock = { now })
        val r1 = repo.get() as ForecastResult.Success
        assertEquals(false, r1.fromCache)
        now += 10 * 60_000L
        assertTrue((repo.get() as ForecastResult.Success).fromCache) // dentro del TTL
        assertEquals(1, http.calls)
        now += 25 * 60_000L // caducada
        val e = repo.get() as ForecastResult.Error
        assertEquals(FeedError.RateLimited, e.error)
        assertNotNull(e.cached) // última caché disponible
        assertEquals(2, http.calls) // una sola petición, sin reintentos
        // Forzar justo después no repite la petición.
        assertTrue(repo.get(force = true) is ForecastResult.Success)
        assertEquals(2, http.calls)
    }

    @Test fun disk_cache_survives_restart() {
        val f = File.createTempFile("fc7d", ".json")
        try {
            val http = Fake(ArrayDeque(listOf(body)))
            ForecastRepository(http, clock = { 5_000L }, file = f).get()
            val http2 = Fake(ArrayDeque())
            val repo2 = ForecastRepository(http2, clock = { 5_000L + 60_000L }, file = f)
            assertEquals(19, repo2.lastKnown()!!.byCommunity.size)
            assertTrue((repo2.get() as ForecastResult.Success).fromCache)
            assertEquals(0, http2.calls)
        } finally { f.delete() }
    }
}
