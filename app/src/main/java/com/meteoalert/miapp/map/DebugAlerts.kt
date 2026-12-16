package com.meteoalert.miapp.map

import android.content.Context
import android.content.pm.ApplicationInfo
import com.meteoalert.miapp.data.Severity.ORANGE
import com.meteoalert.miapp.data.Severity.RED
import com.meteoalert.miapp.data.Severity.YELLOW

/** Alertas de PRUEBA con todos los tipos y puntos de mar. Solo disponibles si la app es depurable (nunca en release). */
object DebugAlerts {
    fun available(ctx: Context): Boolean = (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    val samples: List<MapAlert> = listOf(
        MapAlert("GAL", "RAIN", ORANGE), MapAlert("GAL", "WIND", ORANGE), MapAlert("GAL", "WAVES", RED, 43.6, -9.6), MapAlert("GAL", "COASTAL", YELLOW), MapAlert("GAL", "FLOOD", YELLOW),
        MapAlert("AST", "WAVES", ORANGE, 43.8, -5.8), MapAlert("AST", "WIND", YELLOW),
        MapAlert("CNT", "STORM", RED), MapAlert("CNT", "COASTAL", ORANGE, 43.75, -3.8),
        MapAlert("PVA", "RAIN", YELLOW),
        MapAlert("NAV", "SNOW_COLD", YELLOW), MapAlert("NAV", "FOG", YELLOW),
        MapAlert("RIO", "XYZ_DESCONOCIDO", YELLOW),
        MapAlert("ARA", "FROST", YELLOW), MapAlert("ARA", "SNOW_COLD", ORANGE), MapAlert("ARA", "AVALANCHE", RED),
        MapAlert("CAT", "STORM", ORANGE), MapAlert("CAT", "COASTAL", YELLOW, 41.0, 3.3), MapAlert("CAT", "FIRE", RED),
        MapAlert("CYL", "FROST", ORANGE), MapAlert("CYL", "FOG", YELLOW), MapAlert("CYL", "SNOW_COLD", YELLOW),
        MapAlert("MAD", "HEAT", YELLOW), MapAlert("MAD", "WAVES", RED), MapAlert("VAL", "SWELL", ORANGE, 39.47, -0.38), MapAlert("MAD", "AIR", ORANGE),
        MapAlert("CLM", "HEAT", ORANGE), MapAlert("EXT", "FIRE", YELLOW),
        MapAlert("VAL", "FLOOD", RED), MapAlert("VAL", "RAIN", ORANGE), MapAlert("VAL", "WAVES", YELLOW, 39.3, 0.1),
        MapAlert("MUR", "DUST", ORANGE),
        MapAlert("AND", "HEAT", RED), MapAlert("AND", "UV", ORANGE), MapAlert("AND", "AIR", YELLOW), MapAlert("AND", "DUST", YELLOW),
        MapAlert("AND", "WAVES", ORANGE), MapAlert("CAN", "COASTAL", YELLOW),
        MapAlert("BAL", "WAVES", ORANGE, 39.9, 3.4), MapAlert("BAL", "STORM", YELLOW), MapAlert("BAL", "FOG", YELLOW),
        MapAlert("CAN", "WAVES", RED, 28.6, -16.0), MapAlert("CAN", "WIND", ORANGE), MapAlert("CAN", "DUST", YELLOW),
        MapAlert("CEU", "WIND", YELLOW), MapAlert("CEU", "WAVES", YELLOW), MapAlert("MUR", "WAVES", ORANGE), MapAlert("MEL", "UV", YELLOW),
    )
}
