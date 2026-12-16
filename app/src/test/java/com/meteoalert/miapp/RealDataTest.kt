package com.meteoalert.miapp

import com.meteoalert.miapp.data.AlertMerger
import com.meteoalert.miapp.data.AlertRules
import com.meteoalert.miapp.data.AlertSource
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.HttpGetter
import com.meteoalert.miapp.data.MeteoAlarmFeed
import com.meteoalert.miapp.data.OpenMeteoParser
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Carga los JSON reales capturados (2026-12-16) de src/test/resources/fixtures. */
object Fixtures {
    fun text(name: String): String =
        Fixtures::class.java.classLoader!!.getResourceAsStream("fixtures/$name")!!.bufferedReader().readText()

    /** Alertas calculadas por comunidad con los datos reales capturados. */
    fun forecastAlerts(): Map<String, List<WeatherAlert>> {
        val base = OpenMeteoParser.parseForecast(text("forecast_2026-12-16.json"))
        val waves = OpenMeteoParser.parseSeries(text("marine_2026-12-16.json"), "wave_height")
        val dust = OpenMeteoParser.parseSeries(text("dust_2026-12-16.json"), "dust")
        return Communities.all.indices.associate { i ->
            Communities.all[i].id to AlertRules.evaluate(base[i].copy(waveHeight = waves[i], dust = dust[i]))
        }
    }
}

class RealDataTest {
    private val now = 1_797_448_800_000L // 2026-12-16T19:20Z (momento de la captura)
    private fun official() = MeteoAlarmFeed(HttpGetter { Fixtures.text("meteoalarm_es_2026-12-16.json") }, { now }, {})
        .fetchAlerts(Communities.all)

    @Test fun forecast_has_no_red_with_real_data() {
        val r = Fixtures.forecastAlerts()
        r.forEach { (id, l) -> println("AFTER $id " + l.joinToString { "${it.type}:${it.severity} [${it.summary}]" }) }
        println("AFTER total=${r.values.sumOf { it.size }} red=${r.values.sumOf { l -> l.count { it.severity == Severity.RED } }}")
        assertEquals(0, r.values.sumOf { l -> l.count { it.severity == Severity.RED } })
        // Niebla persistente que sí existe en el modelo: aparece, pero solo amarilla
        assertEquals(Severity.YELLOW, r.getValue("ARA").single { it.type == AlertType.FOG }.severity)
        // Calima de Canarias (59 ug/m3) ya no alerta
        assertTrue(r.getValue("CAN").none { it.type == AlertType.DUST })
    }

    @Test fun official_only_yellow_fog_in_aragon_and_catalonia_no_red() {
        val o = official()
        o.forEach { (id, l) -> println("OFFICIAL $id " + l.joinToString { "${it.type}:${it.severity} [${it.summary}]" }) }
        assertEquals(0, o.values.sumOf { l -> l.count { it.severity == Severity.RED } })
        for (id in listOf("ARA", "CAT")) {
            val f = o.getValue(id).single { it.type == AlertType.FOG }
            assertEquals(Severity.YELLOW, f.severity)
            assertEquals(AlertSource.OFFICIAL, f.source)
            assertTrue(f.summary, f.summary.startsWith("Niebla: aviso amarillo de AEMET"))
        }
        for (id in listOf("MUR", "RIO", "CEU", "CYL")) assertTrue(o.getValue(id).none { it.type == AlertType.FOG })
        // costeros: Galicia tiene naranja oficial el 18-12
        assertEquals(Severity.ORANGE, o.getValue("GAL").filter { it.type == AlertType.WAVES }.maxOf { it.severity })
    }

    @Test fun merged_real_data_official_wins_and_caps_forecast() {
        val m = AlertMerger.merge(Fixtures.forecastAlerts(), official())
        assertEquals(AlertSource.OFFICIAL, m.getValue("ARA").single { it.type == AlertType.FOG }.source)
        // Murcia: el modelo ve niebla, AEMET no -> solo queda como previsión amarilla
        assertTrue(m.getValue("MUR").none { it.type == AlertType.FOG && it.severity != Severity.YELLOW })
        assertEquals(0, m.values.sumOf { l -> l.count { it.severity == Severity.RED } })
    }

    @Test fun old_rule_regression_fog_red_is_gone() {
        // Murcia real: visibilidad 80 m varias horas -> antes ROJO, ahora como mucho amarillo
        val a = Fixtures.forecastAlerts().getValue("MUR").single { it.type == AlertType.FOG }
        assertEquals(Severity.YELLOW, a.severity)
    }
}
