package com.meteoalert.miapp.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.meteoalert.miapp.data.AlertsRepository
import com.meteoalert.miapp.data.FileAlertsStore
import java.io.File
import com.meteoalert.miapp.data.AlertsResult
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.LocalAlertsFeed
import com.meteoalert.miapp.data.UserLocation
import java.util.concurrent.TimeUnit

/**
 * Comprobación periódica (~45 min, con red) de alertas naranja/roja de la comunidad seguida.
 * Lee la comunidad de las SharedPreferences de la UI ("ui_prefs"/"community"). Si no hay ninguna, no hace nada.
 * AlertNotifier de-duplica (no repite una alerta ya notificada salvo que empeore) y filtra por severidad.
 */
class AlertCheckWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val ctx = applicationContext
        val id = ctx.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).getString(COMMUNITY_KEY, null)
        val community = id?.let { Communities.byId(it) }
        val loc = if (UserLocation.enabled(ctx)) UserLocation.last(ctx) else null
        if (community == null && loc == null) return Result.success()
        if (!AlertNotifier.hasPermission(ctx)) return Result.success()
        if (!ctx.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).getBoolean("notifs_enabled", true)) return Result.success()
        val snap = when (val r = AlertsRepository(store = FileAlertsStore(File(ctx.cacheDir, "alerts.json")), budget = { com.meteoalert.miapp.data.RequestBudget.shared }).getAlerts(force = true)) {
            is AlertsResult.Success -> r.data
            is AlertsResult.Error -> return Result.retry()
        }
        AlertNotifier.createChannels(ctx)
        val relevant = if (community == null) emptyList() else snap.alertsFor(community.id).filter { it.severity.ordinal >= Severity.ORANGE.ordinal }
        // Misma clave que la UI ("<comunidad>:<tipo>") para compartir de-duplicación.
        val active = Communities.all.flatMap { c ->
            snap.alertsFor(c.id).filter { it.severity.ordinal >= Severity.ORANGE.ordinal }.map { "${c.id}:${it.type.name}" }
        }.toSet()
        val local = if (loc == null) null else runCatching { LocalAlertsFeed().fetch(loc.first, loc.second, force = true) }.getOrNull()
        val localAlerts = local?.alerts?.filter { it.alert.severity.ordinal >= Severity.ORANGE.ordinal }.orEmpty()
        val rainSoon = local?.nowcast?.takeIf { it.minutes <= 45 && it.mmPerHour >= 7.6 }
        AlertNotifier.retainActive(ctx, active + localAlerts.map { "LOCAL:${it.alert.type.name}" } + listOfNotNull(rainSoon?.let { "LOCAL:NOWCAST" }))
        localAlerts.forEach { la ->
            AlertNotifier.notify(ctx, "LOCAL:${la.alert.type.name}", "Tu ubicación: ${la.alert.type.label} (${la.alert.severity.label})", la.alert.detail, la.alert.severity, Severity.ORANGE)
        }
        rainSoon?.let { AlertNotifier.notify(ctx, "LOCAL:NOWCAST", "Tu ubicación: ${it.text}", "Intensidad máxima ${"%.0f".format(it.mmPerHour)} mm/h", Severity.ORANGE, Severity.ORANGE) }
        relevant.forEach { a ->
            AlertNotifier.notify(
                ctx, "${community!!.id}:${a.type.name}", "${community.name}: ${a.type.label} (${a.severity.label})",
                a.detail, a.severity, Severity.ORANGE,
            )
        }
        return Result.success()
    }

    companion object {
        private const val UI_PREFS = "ui_prefs"
        private const val COMMUNITY_KEY = "community"
        private const val NAME = "alert_check"

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<AlertCheckWorker>(45, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
