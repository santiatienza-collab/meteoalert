package com.meteoalert.miapp.ui

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.notifications.AlertNotifier
import kotlinx.coroutines.delay

enum class Tab(val label: String, val icon: ImageVector) {
    MAP("Mapa", Icons.Filled.Place),
    ALERTS("Alertas", Icons.Filled.Notifications),
    INFO("Info", Icons.Filled.Info),
}

private const val REFRESH_MS = 10 * 60_000L
private const val PREFS = "ui_prefs"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeteoApp(deepLinkKey: String?, onDeepLinkHandled: () -> Unit, vm: MainViewModel = viewModel()) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.MAP) }
    var promptDismissed by remember { mutableStateOf(prefs.getBoolean("notif_prompt_dismissed", false)) }
    var permissionGranted by remember { mutableStateOf(AlertNotifier.hasPermission(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permissionGranted = it }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Comunidad seguida: se restaura al iniciar y se guarda al cambiar.
    LaunchedEffect(Unit) { if (state.selectedId == null) vm.select(prefs.getString("community", null)) }
    LaunchedEffect(state.selectedId) { state.selectedId?.let { prefs.edit().putString("community", it).apply() } }

    // Deep link desde una notificación: abre la comunidad en la pestaña Alertas.
    LaunchedEffect(deepLinkKey) {
        if (deepLinkKey != null) {
            vm.select(AlertsLogic.communityOfKey(deepLinkKey))
            tab = Tab.ALERTS
            onDeepLinkHandled()
        }
    }

    // Refresco automático cada ~10 min y reloj de antigüedad mientras la app es visible.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            nowMs = System.currentTimeMillis()
            vm.refresh(force = false)
            var elapsed = 0L
            while (true) {
                delay(30_000)
                elapsed += 30_000
                nowMs = System.currentTimeMillis()
                if (elapsed >= REFRESH_MS) { elapsed = 0; vm.refresh(force = true) }
            }
        }
    }

    // Notificar alertas naranja/roja nuevas de la comunidad seguida (AlertNotifier de-duplica).
    val success = state.data as? DataState.Success
    LaunchedEffect(success?.snapshot?.fetchedAtMs, state.selectedId, permissionGranted) {
        val snap = success?.snapshot ?: return@LaunchedEffect
        if (success.offlineError != null) return@LaunchedEffect
        val active = Communities.all.flatMap { c ->
            AlertsLogic.notifiable(snap.alertsFor(c.id)).map { AlertsLogic.alertKey(c.id, it.type) }
        }.toSet()
        AlertNotifier.retainActive(ctx, active)
        val sel = state.selectedId?.let { Communities.byId(it) } ?: return@LaunchedEffect
        AlertsLogic.notifiable(snap.alertsFor(sel.id)).forEach { a ->
            AlertNotifier.notify(
                ctx, AlertsLogic.alertKey(sel.id, a.type), "${sel.name}: ${a.type.label} (${a.severity.label})",
                a.detail, a.severity, Severity.ORANGE,
            )
        }
    }

    val needsPrompt = Build.VERSION.SDK_INT >= 33 && !permissionGranted && !promptDismissed

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Meteoalert") },
                actions = {
                    IconButton(onClick = { vm.refresh(force = true) }, enabled = !state.refreshing) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Actualizar datos")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) }, label = { Text(t.label) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                Tab.MAP -> MapScreen(
                    state, nowMs, vm::setRadar, vm::setTemps, vm::setAlerts,
                    onSelect = vm::select, onOpenDetails = { tab = Tab.ALERTS },
                )
                Tab.ALERTS -> AlertsScreen(
                    state, nowMs, needsPrompt,
                    onToggleType = vm::toggleType, onClearFilter = vm::clearFilter, onSelect = vm::select,
                    onEnableNotifs = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    onDismissPrompt = {
                        promptDismissed = true
                        prefs.edit().putBoolean("notif_prompt_dismissed", true).apply()
                    },
                    onRetry = { vm.refresh(force = true) },
                )
                Tab.INFO -> InfoScreen()
            }
            if (state.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}
