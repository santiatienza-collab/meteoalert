package com.meteoalert.miapp

import com.meteoalert.miapp.data.PrefsBudgetStore
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meteoalert.miapp.notifications.AlertCheckWorker
import com.meteoalert.miapp.notifications.AlertNotifier
import com.meteoalert.miapp.ui.MeteoApp
import com.meteoalert.miapp.ui.SettingsStore
import com.meteoalert.miapp.ui.theme.MeteoalertTheme

class MainActivity : ComponentActivity() {
    private var deepLinkKey by mutableStateOf<String?>(null)
    private val reviewPrompt by lazy { ReviewPrompt(this) }

    override fun onStart() { super.onStart(); reviewPrompt.onStart() }
    override fun onStop() { reviewPrompt.onStop(); super.onStop() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = SettingsStore(getSharedPreferences("ui_prefs", Context.MODE_PRIVATE))
        // Barras del sistema acordes al modo guardado desde el primer fotograma (sin destello).
        val startDark = store.state.value.isDark(isNightMode())
        enableEdgeToEdge(barStyle(startDark), barStyle(startDark))
        com.meteoalert.miapp.data.RequestBudget.shared = com.meteoalert.miapp.data.RequestBudget(PrefsBudgetStore(getSharedPreferences("request_budget", Context.MODE_PRIVATE)))
        AlertNotifier.createChannels(this)
        AlertCheckWorker.schedule(this)
        // Solo en el primer arranque: al rotar no se reprocesa el deep link.
        if (savedInstanceState == null) deepLinkKey = intent?.getStringExtra(AlertNotifier.EXTRA_ALERT_KEY)
        setContent {
            val settings by store.state.collectAsStateWithLifecycle()
            val dark = settings.isDark(isSystemInDarkTheme())
            DisposableEffect(dark) {
                enableEdgeToEdge(barStyle(dark), barStyle(dark))
                onDispose { }
            }
            MeteoalertTheme(dark, settings.palette, settings.textSize.scale) {
                MeteoApp(
                    deepLinkKey = deepLinkKey,
                    onDeepLinkHandled = { deepLinkKey = null; intent?.removeExtra(AlertNotifier.EXTRA_ALERT_KEY) },
                    settings = settings, onSettings = store::update,
                )
            }
        }
    }

    private fun isNightMode() =
        (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES

    /** Barra transparente; iconos claros si el fondo es oscuro y oscuros si es claro. */
    private fun barStyle(dark: Boolean) =
        if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkKey = intent.getStringExtra(AlertNotifier.EXTRA_ALERT_KEY)
    }
}
