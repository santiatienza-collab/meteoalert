package com.meteoalert.miapp

import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.map.RadarFrames
import com.meteoalert.miapp.map.TempScale
import com.meteoalert.miapp.notifications.AlertDedup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapsLogicTest {
    @Test fun scaleEndsAndRedness() {
        assertEquals(0xFF3949AB.toInt(), TempScale.color(-30.0))
        assertEquals(0xFFD32F2F.toInt(), TempScale.color(50.0))
        val cold = TempScale.color(0.0)
        val hot = TempScale.color(35.0)
        assertTrue((hot shr 16 and 0xFF) > (cold shr 16 and 0xFF))
        assertTrue((hot and 0xFF) < (cold and 0xFF))
    }

    @Test fun scaleNaNIsGrey() = assertEquals(0xFF9E9E9E.toInt(), TempScale.color(Double.NaN))

    @Test fun dedupSameAndEscalation() {
        val d = AlertDedup()
        assertTrue(d.shouldNotify("a", Severity.YELLOW))
        assertFalse(d.shouldNotify("a", Severity.YELLOW))
        assertTrue(d.shouldNotify("a", Severity.RED))
        assertFalse(d.shouldNotify("a", Severity.ORANGE))
        d.retainOnly(emptySet())
        assertTrue(d.shouldNotify("a", Severity.YELLOW))
    }

    @Test fun tileUrl() = assertEquals("h/p/256/3/1/2/2/1_1.png", RadarFrames.tileUrl("h", "/p", 3, 1, 2))

    @Test fun parseRadar() {
        val i = RadarFrames.parse(
            """{"host":"https://x","radar":{"past":[{"time":1,"path":"/a"}],"nowcast":[{"time":2,"path":"/b"}]}}""",
        )
        assertEquals(2, i.frames.size)
        assertTrue(i.frames[1].nowcast)
    }
}
