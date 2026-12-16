package com.meteoalert.miapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.meteoalert.miapp.notifications.AlertNotifier
import com.meteoalert.miapp.notifications.AlertCheckWorker
import com.meteoalert.miapp.ui.MeteoApp
import com.meteoalert.miapp.ui.theme.MeteoalertTheme

class MainActivity : ComponentActivity() {
    private var deepLinkKey by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AlertNotifier.createChannels(this)
        AlertCheckWorker.schedule(this)
        // Solo en el primer arranque: al rotar no se reprocesa el deep link.
        if (savedInstanceState == null) deepLinkKey = intent?.getStringExtra(AlertNotifier.EXTRA_ALERT_KEY)
        setContent {
            MeteoalertTheme {
                MeteoApp(deepLinkKey = deepLinkKey, onDeepLinkHandled = { deepLinkKey = null; intent?.removeExtra(AlertNotifier.EXTRA_ALERT_KEY) })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkKey = intent.getStringExtra(AlertNotifier.EXTRA_ALERT_KEY)
    }
}
