package com.meteoalert.miapp

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Pide la reseña de Google Play (In-App Review) una sola vez por instalación, tras 10 minutos acumulados de uso
 * con la app en primer plano. El indicador "pedida" se guarda antes de lanzar el flujo, así que nunca se repite.
 * (Play puede decidir no mostrar el diálogo por su cuota; aun así no se vuelve a intentar.)
 */
class ReviewPrompt(private val activity: Activity, private val thresholdMs: Long = 10 * 60_000L) {
    private val prefs = activity.getSharedPreferences("review_prompt", Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    private var startedAt = 0L
    private val fire = Runnable { request() }

    private val asked get() = prefs.getBoolean(KEY_ASKED, false)
    private val used get() = prefs.getLong(KEY_USED, 0L)

    fun onStart() {
        if (asked) return
        startedAt = SystemClock.elapsedRealtime()
        handler.postDelayed(fire, (thresholdMs - used).coerceAtLeast(0L))
    }

    fun onStop() {
        handler.removeCallbacks(fire)
        if (startedAt == 0L) return
        prefs.edit().putLong(KEY_USED, used + SystemClock.elapsedRealtime() - startedAt).apply()
        startedAt = 0L
    }

    private fun request() {
        if (asked || activity.isFinishing || activity.isDestroyed) return
        prefs.edit().putBoolean(KEY_ASKED, true).apply()
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnSuccessListener { info ->
            if (!activity.isFinishing && !activity.isDestroyed) manager.launchReviewFlow(activity, info)
        }
    }

    private companion object { const val KEY_ASKED = "asked"; const val KEY_USED = "used_ms" }
}
