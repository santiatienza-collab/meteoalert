package com.meteoalert.miapp

import com.meteoalert.miapp.data.AlertMerger
import com.meteoalert.miapp.data.AlertRules
import com.meteoalert.miapp.data.AlertSource
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.AlertsJson
import com.meteoalert.miapp.data.AlertsSnapshot
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.HourlyData
import com.meteoalert.miapp.data.MeteoAlarm
import com.meteoalert.miapp.data.OpenMeteoBatch
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.SeaPoints
import com.meteoalert.miapp.data.WeatherAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewAlertsTest {
    private fun times(n: Int) = List(n) { "2026-12-16T%02d:00".format(it % 24) }
    private fun List<WeatherAlert>.of(t: AlertType) = firstOrNull { it.type == t }
    private fun flat(n: Int, v: Double) = List(n) { v }

    @Test fun wind_is_called_viento_not_temporal() {
        assertEquals("Viento", AlertType.WIND.label)
        val a = AlertRules.evaluate(HourlyData(times(4), gusts = listOf(95.0, 95.0, 0.0, 0.0))).of(AlertType.WIND)!!
        assertTrue(a.summary, a.summary.startsWith("Viento fuerte"))
        assertTrue(AlertType.values().none { it.label.contains("Temporal", true) })
    }

    @Test fun ice_freezing_rain_is_orange_with_honest_road_note() {
        val d = HourlyData(
            times(6), temperature = flat(6, -1.0), weatherCode = listOf(3.0, 66.0, 67.0, 3.0, 3.0, 3.0),
            precipitation = listOf(0.0, 1.0, 1.0, 0.0, 0.0, 0.0),
        )
        val ice = AlertRules.evaluate(d).of(AlertType.SNOW_COLD)!!
        assertEquals(Severity.ORANGE, ice.severity)
        val n = ice.roadNote!!
        assertTrue(n, n.contains("puertos y zonas altas") && n.contains("estimación") && n.contains("DGT: 011 · infocar.dgt.es"))
        assertTrue(n, n.contains("de 01:00 a 05:00"))
    }

    @Test fun ice_humid_frost_yellow_and_single_hour_ignored_and_warm_none() {
        val humid = HourlyData(times(4), temperature = flat(4, -1.0), humidity = flat(4, 95.0))
        assertEquals(Severity.YELLOW, AlertRules.evaluate(humid).of(AlertType.SNOW_COLD)!!.severity)
        val one = HourlyData(times(4), temperature = listOf(5.0, -1.0, 5.0, 5.0), humidity = flat(4, 95.0))
        assertNull(AlertRules.evaluate(one).of(AlertType.SNOW_COLD))
        val warm = HourlyData(times(4), temperature = flat(4, 8.0), humidity = flat(4, 95.0), precipitation = flat(4, 2.0))
        assertNull(AlertRules.evaluate(warm).of(AlertType.SNOW_COLD))
    }

    @Test fun snow_alert_carries_road_note_never_red_ice_from_model() {
        val d = HourlyData(times(6), temperature = flat(6, -2.0), snowfall = listOf(3.0, 3.0, 2.0, 0.0, 0.0, 0.0))
        val a = AlertRules.evaluate(d)
        assertNotNull(a.of(AlertType.SNOW_COLD)!!.roadNote)
        assertTrue(a.of(AlertType.SNOW_COLD)!!.summary, a.of(AlertType.SNOW_COLD)!!.summary.contains("nieve") && a.of(AlertType.SNOW_COLD)!!.summary.contains("hielo"))
        assertEquals(Severity.ORANGE, a.of(AlertType.SNOW_COLD)!!.severity)
        assertTrue(a.none { it.type == AlertType.SNOW_COLD && it.severity == Severity.RED })
    }

    @Test fun frost_not_duplicated_with_extreme_cold() {
        val f = AlertRules.evaluate(HourlyData(times(5), temperature = flat(5, -2.0)))
        assertEquals(Severity.YELLOW, f.of(AlertType.FROST)!!.severity)
        val c = AlertRules.evaluate(HourlyData(times(5), temperature = flat(5, -12.0)))
        assertNull(c.of(AlertType.FROST))
        assertEquals(Severity.ORANGE, c.of(AlertType.SNOW_COLD)!!.severity)
        assertEquals(1, c.count { it.type == AlertType.SNOW_COLD })
        val h = AlertRules.evaluate(HourlyData(times(4), temperature = flat(4, -1.0), humidity = flat(4, 95.0)))
        assertNull(h.of(AlertType.FROST)); assertNotNull(h.of(AlertType.SNOW_COLD))
    }

    @Test fun heatwave_needs_three_days() {
        val days = List(8) { "2026-12-%02d".format(13 + it) }
        fun hw(tx: List<Double>) = AlertRules.evaluate(HourlyData(times(2), dailyTimes = days, dailyTmax = tx)).of(AlertType.HEATWAVE)
        assertNull(hw(listOf(30.0, 30.0, 30.0, 40.0, 40.0, 30.0, 30.0, 30.0)))
        assertEquals(Severity.YELLOW, hw(listOf(30.0, 30.0, 30.0, 37.0, 38.0, 37.0, 30.0, 30.0))!!.severity)
        assertEquals(Severity.ORANGE, hw(listOf(30.0, 30.0, 30.0, 40.0, 41.0, 39.5, 30.0, 30.0))!!.severity)
        assertNull(hw(listOf(40.0, 40.0, 40.0, 30.0, 30.0, 30.0, 30.0, 30.0))) // olas ya terminadas
    }

    @Test fun feels_like_only_when_not_already_heat_or_cold() {
        assertEquals(Severity.YELLOW, AlertRules.evaluate(HourlyData(times(4), temperature = flat(4, 33.0), apparent = flat(4, 41.0))).of(AlertType.FEELS_LIKE)!!.severity)
        assertNull(AlertRules.evaluate(HourlyData(times(4), temperature = flat(4, 40.0), apparent = flat(4, 45.0))).of(AlertType.FEELS_LIKE))
    }

    @Test fun hail_and_severe_storm() {
        val h = AlertRules.evaluate(HourlyData(times(4), weatherCode = listOf(3.0, 96.0, 3.0, 3.0))).of(AlertType.HAIL)!!
        assertEquals(Severity.YELLOW, h.severity)
        val strong = AlertRules.evaluate(HourlyData(times(4), weatherCode = listOf(3.0, 96.0, 3.0, 3.0), cape = flat(4, 2500.0)))
        assertEquals(Severity.ORANGE, strong.of(AlertType.HAIL)!!.severity)
        val sev = AlertRules.evaluate(HourlyData(times(4), weatherCode = listOf(3.0, 95.0, 3.0, 3.0), cape = flat(4, 2500.0), liftedIndex = flat(4, -5.0)))
        assertEquals(Severity.ORANGE, sev.of(AlertType.STORM)!!.severity)
        assertTrue(sev.of(AlertType.STORM)!!.detail.contains("severa"))
    }

    @Test fun uv_levels() {
        fun uv(v: Double) = AlertRules.evaluate(HourlyData(times(4), uv = flat(4, v))).of(AlertType.UV)?.severity
        assertNull(uv(5.0)); assertEquals(Severity.YELLOW, uv(7.0)); assertEquals(Severity.ORANGE, uv(9.0)); assertEquals(Severity.RED, uv(11.5))
    }

    @Test fun air_quality_orange_cap_and_pollutant() {
        val a = AlertRules.evaluate(HourlyData(times(4), aqi = flat(4, 120.0), pm25 = flat(4, 40.0))).of(AlertType.AIR)!!
        assertEquals(Severity.ORANGE, a.severity)
        assertTrue(a.detail, a.detail.contains("PM2,5"))
        assertNull(AlertRules.evaluate(HourlyData(times(4), aqi = flat(4, 45.0))).of(AlertType.AIR))
    }

    @Test fun fire_needs_dry_hot_windy_and_72h_history() {
        val n = 6
        fun d(past: List<Double>) = HourlyData(
            times(n), temperature = flat(n, 35.0), humidity = flat(n, 20.0), gusts = flat(n, 55.0),
            precipitation = flat(n, 0.0), pastPrecipitation = past,
        )
        val a = AlertRules.evaluate(d(flat(72, 0.0))).of(AlertType.FIRE)!!
        assertEquals(Severity.ORANGE, a.severity)
        assertTrue(a.summary.contains("estimado") && a.summary.contains("oficial manda"))
        assertNull(AlertRules.evaluate(d(flat(72, 0.5))).of(AlertType.FIRE)) // 36 mm en 72 h
        assertNull(AlertRules.evaluate(d(emptyList())).of(AlertType.FIRE))
    }

    @Test fun flood_uses_past_rain_and_is_capped_orange() {
        val a = AlertRules.evaluate(HourlyData(times(6), precipitation = flat(6, 1.0), pastPrecipitation = flat(72, 4.0))).of(AlertType.FLOOD)!!
        assertEquals(Severity.ORANGE, a.severity)
        assertNull(AlertRules.evaluate(HourlyData(times(6), precipitation = flat(6, 1.0), pastPrecipitation = flat(72, 0.1))).of(AlertType.FLOOD))
    }

    @Test fun swell_needs_long_period_and_gets_sea_point() {
        val d = HourlyData(times(4), swellHeight = flat(4, 3.0), swellPeriod = flat(4, 14.0), waveHeight = flat(4, 4.5), seaLat = 43.6, seaLon = -8.8)
        val r = AlertRules.evaluate(d)
        assertEquals(Severity.YELLOW, r.of(AlertType.SWELL)!!.severity)
        assertEquals(43.6, r.of(AlertType.SWELL)!!.lat!!, 0.0)
        assertEquals(-8.8, r.of(AlertType.WAVES)!!.lon!!, 0.0)
        assertNull(AlertRules.evaluate(d.copy(swellPeriod = flat(4, 7.0))).of(AlertType.SWELL))
    }

    @Test fun official_types_never_unknown() {
        val expected = mapOf(1 to AlertType.WIND, 2 to AlertType.SNOW_COLD, 3 to AlertType.STORM, 4 to AlertType.FOG, 5 to AlertType.HEAT,
            6 to AlertType.SNOW_COLD, 7 to AlertType.WAVES, 8 to AlertType.FIRE, 9 to AlertType.AVALANCHE, 10 to AlertType.RAIN,
            11 to AlertType.FLOOD, 12 to AlertType.RAIN, 13 to AlertType.OTHER)
        expected.forEach { (k, v) -> assertEquals("type $k", v, MeteoAlarm.typeOf(k)) }
    }

    @Test fun merger_official_snow_cold_wins_and_forecast_red_is_clamped() {
        val f = WeatherAlert(AlertType.SNOW_COLD, Severity.ORANGE, "x", "2026-12-16T01:00")
        val official = WeatherAlert(AlertType.SNOW_COLD, Severity.RED, "x", "2026-12-16T01:00", source = AlertSource.OFFICIAL)
        val m = AlertMerger.merge(mapOf("X" to listOf(f)), mapOf("X" to listOf(official)))
        assertEquals(1, m.getValue("X").size); assertEquals(AlertSource.OFFICIAL, m.getValue("X").single().source)
        val noOff = AlertMerger.merge(mapOf("X" to listOf(f.copy(severity = Severity.RED))), mapOf("X" to emptyList()))
        assertEquals(Severity.ORANGE, noOff.getValue("X").single().severity)
    }

    @Test fun legacy_cached_types_and_store_roundtrip_keeps_road_note_and_point() {
        val old = "{\"v\":1,\"fetchedAtMs\":1,\"official\":false,\"alerts\":{\"A\":[{\"type\":\"COLD\",\"sev\":\"YELLOW\",\"detail\":\"d\",\"when\":\"t\",\"start\":\"t\",\"end\":\"t\"}]}}"
        assertEquals(AlertType.SNOW_COLD, AlertsJson.fromJson(old)!!.byCommunity.getValue("A").single().type)
        val w = WeatherAlert(AlertType.WAVES, Severity.ORANGE, "d", "2026-12-16T01:00", roadNote = "nota", lat = 43.6, lon = -8.8)
        val back = AlertsJson.fromJson(AlertsJson.toJson(AlertsSnapshot(mapOf("GAL" to listOf(w)), 1L)))!!.byCommunity.getValue("GAL").single()
        assertEquals("nota", back.roadNote); assertEquals(43.6, back.lat!!, 0.0); assertEquals(-8.8, back.lon!!, 0.0)
        val plain = WeatherAlert(AlertType.RAIN, Severity.YELLOW, "d", "t")
        val b2 = AlertsJson.fromJson(AlertsJson.toJson(AlertsSnapshot(mapOf("A" to listOf(plain)), 1L)))!!.byCommunity.getValue("A").single()
        assertNull(b2.roadNote); assertNull(b2.lat)
    }

    @Test fun urls_are_batched_with_all_new_variables() {
        val cs = Communities.all
        val f = OpenMeteoBatch.forecastUrl(cs)
        listOf("relative_humidity_2m", "apparent_temperature", "uv_index", "cape", "lifted_index", "past_days=3").forEach { assertTrue(it, f.contains(it)) }
        assertTrue(f.contains("latitude=37.39,41.65"))
        assertTrue(OpenMeteoBatch.airUrl(cs).contains("european_aqi,pm2_5,pm10,ozone"))
        assertTrue(OpenMeteoBatch.marineUrl().contains("swell_wave_period"))
    }

    @Test fun sea_points_real_data_waves_located_at_sea_inland_none() {
        val r = real()
        val data = OpenMeteoBatch.assemble(Fixtures.text("forecast_v2_2026-12-16.json"), Fixtures.text("marine_sea_2026-12-16.json"), null)
        val gal = data[Communities.all.indexOfFirst { it.id == "GAL" }]
        // la peor ola (3,94 m) está en el punto de mar de la Costa da Morte
        assertEquals(43.125, gal.seaLat!!, 0.01); assertEquals(-9.375, gal.seaLon!!, 0.01)
        val pva = r.getValue("PVA").single { it.type == AlertType.SWELL }
        println("V2 PVA SWELL at ${pva.lat},${pva.lon}")
        assertTrue(pva.lat!! in 43.3..43.7 && pva.lon!! in -3.1..-1.7)
        for (id in listOf("MAD", "ARA", "CLM", "CYL", "EXT", "NAV", "RIO")) assertTrue(id, r.getValue(id).none { it.type == AlertType.WAVES || it.type == AlertType.SWELL })
        assertEquals(34, SeaPoints.flat.size)
    }

    // ---- Datos reales (fixtures capturados 2026-12-16, 19 comunidades) ----
    private fun real(): Map<String, List<WeatherAlert>> {
        val data = OpenMeteoBatch.assemble(
            Fixtures.text("forecast_v2_2026-12-16.json"), Fixtures.text("marine_sea_2026-12-16.json"), Fixtures.text("air_v2_2026-12-16.json"),
        )
        assertEquals(19, data.size)
        return Communities.all.indices.associate { Communities.all[it].id to AlertRules.evaluate(data[it]) }
    }

    @Test fun real_data_new_alerts_no_red_inflation() {
        val r = real()
        r.forEach { (id, l) -> println("V2 $id " + l.joinToString { "${it.type}:${it.severity}" }) }
        val all = r.values.flatten()
        println("V2 total=${all.size} byType=" + all.groupingBy { it.type }.eachCount() + " bySev=" + all.groupingBy { it.severity }.eachCount())
        assertTrue(all.none { it.severity == Severity.RED })
        // Hielo/nieve: toda alerta ICE o SNOW de modelo lleva nota de carreteras honesta
        all.filter { it.type == AlertType.SNOW_COLD }.forEach {
            assertTrue(it.roadNote!!.contains("DGT"))
        }
        // Parseo: el horizonte horario se recorta a 48 h y hay 72 h previas
        val d = OpenMeteoBatch.assemble(Fixtures.text("forecast_v2_2026-12-16.json"), null, null)[0]
        assertEquals(48, d.times.size); assertEquals(72, d.pastPrecipitation.size); assertEquals(8, d.dailyTmax.size)
    }

    @Test fun real_data_merged_with_official_has_no_red() {
        val official = com.meteoalert.miapp.data.MeteoAlarmFeed(
            com.meteoalert.miapp.data.HttpGetter { Fixtures.text("meteoalarm_es_2026-12-16.json") }, { 1_797_448_800_000L }, {},
        ).fetchAlerts(Communities.all)
        val m = AlertMerger.merge(real(), official)
        assertTrue(m.values.flatten().none { it.severity == Severity.RED })
    }
}
