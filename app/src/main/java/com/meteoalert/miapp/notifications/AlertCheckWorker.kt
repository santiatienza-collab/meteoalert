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
            ?: return Result.success()
        val community = Communities.byId(id) ?: return Result.success()
        if (!AlertNotifier.hasPermission(ctx)) return Result.success()
        if (!ctx.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).getBoolean("notifs_enabled", true)) return Result.success()
        val snap = when (val r = AlertsRepository(store = FileAlertsStore(File(ctx.cacheDir, "alerts.json")), budget = { com.meteoalert.miapp.data.RequestBudget.shared }).getAlerts(force = true)) {
            is AlertsResult.Success -> r.data
            is AlertsResult.Error -> return Result.retry()
        }
        AlertNotifier.createChannels(ctx)
        val relevant = snap.alertsFor(community.id).filter { it.severity.ordinal >= Severity.ORANGE.ordinal }
        // Misma clave que la UI ("<comunidad>:<tipo>") para compartir de-duplicación.
        val active = Communities.all.flatMap { c ->
            snap.alertsFor(c.id).filter { it.severity.ordinal >= Severity.ORANGE.ordinal }.map { "${c.id}:${it.type.name}" }
        }.toSet()
        AlertNotifier.retainActive(ctx, active)
        relevant.forEach { a ->
            AlertNotifier.notify(
                ctx, "${community.id}:${a.type.name}", "${community.name}: ${a.type.label} (${a.severity.label})",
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
