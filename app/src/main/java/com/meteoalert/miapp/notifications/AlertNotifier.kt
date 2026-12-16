package com.meteoalert.miapp.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.meteoalert.miapp.MainActivity
import com.meteoalert.miapp.data.Severity

/**
 * Notificaciones de alertas. Uso:
 *  1. AlertNotifier.createChannels(ctx) al arrancar.
 *  2. Pedir POST_NOTIFICATIONS (API 33+) en contexto; ver [hasPermission].
 *  3. notify(ctx, key, title, text, severity, minSeverity): ignora repetidas (de-duplicación
 *     persistente en SharedPreferences) y agrupa bajo un resumen. El toque abre MainActivity
 *     con el extra [EXTRA_ALERT_KEY] (deep link).
 *  4. retainActive(ctx, clavesActivas) para poder re-avisar si una alerta reaparece.
 * Relevancia: el llamador pasa solo alertas de la zona del usuario; minSeverity filtra por nivel.
 * WorkManager periódico no incluido (no hay dependencia); se puede llamar desde cualquier worker.
 */
object AlertNotifier {
    const val EXTRA_ALERT_KEY = "alert_key"
    private const val GROUP = "meteoalert_alerts"
    private const val SUMMARY_ID = 1
    private const val PREFS = "alert_dedup"

    fun channelId(s: Severity) = "alerts_${s.name.lowercase()}"

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        Severity.values().forEach { s ->
            val imp = when (s) {
                Severity.YELLOW -> NotificationManager.IMPORTANCE_LOW
                Severity.ORANGE -> NotificationManager.IMPORTANCE_DEFAULT
                Severity.RED -> NotificationManager.IMPORTANCE_HIGH
            }
            nm.createNotificationChannel(NotificationChannel(channelId(s), "Avisos: ${s.label}", imp))
        }
    }

    fun hasPermission(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** @return true si se mostró. */
    fun notify(
        ctx: Context, key: String, title: String, text: String,
        severity: Severity, minSeverity: Severity = Severity.YELLOW,
    ): Boolean {
        if (severity.ordinal < minSeverity.ordinal || !hasPermission(ctx)) return false
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stored = prefs.all.mapNotNull { (k, v) ->
            runCatching { k to Severity.valueOf(v as String) }.getOrNull()
        }.toMap()
        if (!AlertDedup(stored).shouldNotify(key, severity)) return false
        prefs.edit().putString(key, severity.name).apply()

        val intent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_ALERT_KEY, key)
        val pi = PendingIntent.getActivity(
            ctx, key.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val high = severity == Severity.RED
        val n = NotificationCompat.Builder(ctx, channelId(severity))
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(if (high) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setGroup(GROUP).setAutoCancel(true).setContentIntent(pi).build()
        val summary = NotificationCompat.Builder(ctx, channelId(severity))
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Avisos meteorológicos")
            .setGroup(GROUP).setGroupSummary(true).setAutoCancel(true).setContentIntent(pi).build()
        val nm = NotificationManagerCompat.from(ctx)
        runCatching {
            nm.notify(key.hashCode(), n)
            nm.notify(SUMMARY_ID, summary)
        }
        return true
    }

    fun retainActive(ctx: Context, activeKeys: Set<String>) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val e = prefs.edit()
        prefs.all.keys.filter { it !in activeKeys }.forEach { e.remove(it) }
        e.apply()
    }
}
