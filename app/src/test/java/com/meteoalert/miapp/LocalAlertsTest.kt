package com.meteoalert.miapp

import com.meteoalert.miapp.data.*
import org.junit.Assert.*
import org.junit.Test

class LocalAlertsTest {
    private fun mm(vararg v: Double) = """{"minutely_15":{"precipitation":[${v.joinToString(",")}]}}"""

    @Test fun nowcast_none_soon_and_now() {
        assertNull(LocalParser.nowcast(mm(0.0, 0.0, 0.0)))
        val soon = LocalParser.nowcast(mm(0.0, 0.0, 1.0, 2.0))!!
        assertEquals(30, soon.minutes); assertEquals(8.0, soon.mmPerHour, 0.01); assertEquals("fuerte", soon.intensity)
        assertEquals("Está lloviendo (débil)", LocalParser.nowcast(mm(0.3))!!.text)
    }

    @Test fun confidence_levels() {
        assertEquals(Confidence.HIGH, LocalParser.confidence(3, 3))
        assertEquals(Confidence.MEDIUM, LocalParser.confidence(2, 3))
        assertEquals(Confidence.LOW, LocalParser.confidence(1, 3))
        assertNull(LocalParser.confidence(1, 1))
    }

    @Test fun agreement_countsModelsThatAlsoAlert() {
        fun s(p: Double) = (0 until 24).joinToString(",") { if (it in 5..9) p.toString() else "0" }
        val t = (0 until 24).joinToString(",") { "\"t$it\"" }
        val body = """{"hourly":{"time":[$t],"precipitation_ecmwf_ifs025":[${s(20.0)}],"precipitation_icon_eu":[${s(20.0)}],"precipitation_gfs_seamless":[${s(0.0)}]}}"""
        val r = LocalParser.agreement(body, HourlyData(emptyList()))
        assertEquals(2 to 3, r[AlertType.RAIN])
    }
}
