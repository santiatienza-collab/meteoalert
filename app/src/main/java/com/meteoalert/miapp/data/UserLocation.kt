package com.meteoalert.miapp.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat

/** Última ubicación aproximada conocida (sin pedir actualizaciones: no gasta batería). null sin permiso o sin dato. */
object UserLocation {
    fun hasPermission(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun last(ctx: Context): Pair<Double, Double>? {
        if (!hasPermission(ctx)) return null
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val l = lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time } ?: return null
        return l.latitude to l.longitude
    }

    fun enabled(ctx: Context) = ctx.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE).getBoolean("local_alerts", false)
    fun setEnabled(ctx: Context, v: Boolean) = ctx.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE).edit().putBoolean("local_alerts", v).apply()
}
