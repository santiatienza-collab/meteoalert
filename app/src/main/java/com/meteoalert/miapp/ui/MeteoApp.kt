package com.meteoalert.miapp.ui

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meteoalert.miapp.R
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.notifications.AlertNotifier
import kotlinx.coroutines.delay

enum class Tab(val labelRes: Int, val icon: ImageVector) {
    MAP(R.string.tab_map, Icons.Filled.Map),
    ALERTS(R.string.tab_alerts, Icons.Filled.Notifications),
    FORECAST(R.string.tab_forecast, Icons.Filled.Cloud),
    INFO(R.string.tab_info, Icons.Filled.Info),
}

private const val REFRESH_MS = 10 * 60_000L
private const val PREFS = "ui_prefs"

@Composable
fun MeteoApp(
    deepLinkKey: String?, onDeepLinkHandled: () -> Unit,
    settings: AppSettings, onSettings: ((AppSettings) -> AppSettings) -> Unit,
    vm: MainViewModel = viewModel(factory = MainViewModel.factory(LocalContext.current)),
) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val state by vm.state.collectAsStateWithLifecycle()
    val fvm: ForecastViewModel = viewModel(factory = ForecastViewModel.factory(ctx))
    val fstate by fvm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.MAP) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var promptDismissed by remember { mutableStateOf(prefs.getBoolean("notif_prompt_dismissed", false)) }
    // Una sola ayuda de bienvenida para Mapa y Alertas.
    var welcomeDismissed by remember { mutableStateOf(prefs.getBoolean("welcome_dismissed", false)) }
    var offlineDismissedFor by remember { mutableLongStateOf(prefs.getLong("offline_dismissed_for", -1L)) }
    var permissionGranted by remember { mutableStateOf(AlertNotifier.hasPermission(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionGranted = it
        if (it) { promptDismissed = false; prefs.edit().putBoolean("notif_prompt_dismissed", false).apply() }
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val listState = rememberLazyListState()
    val infoScroll = rememberScrollState()

    // Comunidad seguida (notificaciones): se restaura al iniciar y se guarda al cambiar.
    LaunchedEffect(Unit) { if (state.followedId == null) vm.follow(prefs.getString("community", null)) }
    LaunchedEffect(state.followedId) { prefs.edit().putString("community", state.followedId).apply() }

    LaunchedEffect(tab == Tab.FORECAST, nowMs / 600_000L) { if (tab == Tab.FORECAST) fvm.refresh(false) }

    // Deep link desde una notificación: abre la comunidad en la pestaña Alertas (se consume una sola vez).
    LaunchedEffect(deepLinkKey) {
        if (deepLinkKey != null) {
            vm.openInAlerts(AlertsLogic.communityOfKey(deepLinkKey))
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
    LaunchedEffect(success?.snapshot?.fetchedAtMs, state.followedId, permissionGranted, settings.notifsEnabled) {
        val snap = success?.snapshot ?: return@LaunchedEffect
        if (success.offlineError != null || !settings.notifsEnabled) return@LaunchedEffect
        val active = Communities.all.flatMap { c ->
            AlertsLogic.notifiable(snap.alertsFor(c.id)).map { AlertsLogic.alertKey(c.id, it.type) }
        }.toSet()
        AlertNotifier.retainActive(ctx, active)
        val sel = state.followedId?.let { Communities.byId(it) } ?: return@LaunchedEffect
        AlertsLogic.notifiable(snap.alertsFor(sel.id)).forEach { a ->
            AlertNotifier.notify(
                ctx, AlertsLogic.alertKey(sel.id, a.type), "${sel.name}: ${a.type.label} (${a.severity.label})",
                a.detail, a.severity, Severity.ORANGE,
            )
        }
    }

    val needsPrompt = Build.VERSION.SDK_INT >= 33 && !permissionGranted && !promptDismissed && settings.notifsEnabled
    val offlineShown = success?.offlineError != null && success.snapshot.fetchedAtMs != offlineDismissedFor
    val dismissOffline = {
        val f = success?.snapshot?.fetchedAtMs ?: -1L
        offlineDismissedFor = f
        prefs.edit().putLong("offline_dismissed_for", f).apply()
    }
    val dismissWelcome = { welcomeDismissed = true; prefs.edit().putBoolean("welcome_dismissed", true).apply() }
    val requestNotifs = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS); Unit }
    val notice = AlertsLogic.activeNotice(offlineShown, needsPrompt, !welcomeDismissed)

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomInset = Dimens.navHeight + 12.dp + navInset + 8.dp
    val openSettings = { showSettings = true }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // El mapa permanece compuesto (conserva cámara y radar); el resto de pestañas se dibuja encima.
        MapScreen(
            state, active = tab == Tab.MAP, showWelcome = !welcomeDismissed, showOffline = offlineShown,
            radarFrameMs = settings.radar.frameMs,
            onRadar = vm::setRadar, onTemps = vm::setTemps, onAlerts = vm::setAlerts, onHiddenTypes = vm::setHiddenTypes,
            onSelect = vm::select,
            onOpenAlerts = { id -> vm.openInAlerts(id); tab = Tab.ALERTS },
            onDismissWelcome = dismissWelcome, onDismissOffline = dismissOffline, onSettings = openSettings,
            topInset = topInset, bottomInset = bottomInset,
        )
        TabLayer(tab == Tab.ALERTS) {
            AlertsScreen(
                state, nowMs, notice,
                onHiddenTypes = vm::setHiddenTypes, onArea = vm::setArea, onClearFilters = vm::clearFilters,
                onSelect = vm::select,
                onFollow = { id, on -> vm.follow(if (on) id else null) },
                onViewOnMap = { id -> vm.select(id); tab = Tab.MAP },
                onEnableNotifs = requestNotifs,
                onDismissNotice = {
                    when (it) {
                        NoticeKind.OFFLINE -> dismissOffline()
                        NoticeKind.NOTIFS -> { promptDismissed = true; prefs.edit().putBoolean("notif_prompt_dismissed", true).apply() }
                        NoticeKind.WELCOME -> dismissWelcome()
                    }
                },
                onRefresh = { vm.refresh(force = true) }, onSettings = openSettings, onScrollConsumed = vm::scrollConsumed,
                listState = listState, topInset = topInset, bottomInset = bottomInset,
            )
        }
        TabLayer(tab == Tab.FORECAST) {
            ForecastScreen(fstate, nowMs, { fvm.refresh(true) }, openSettings, topInset = topInset, bottomInset = bottomInset)
        }
        TabLayer(tab == Tab.INFO) {
            InfoScreen(onSettings = openSettings, scroll = infoScroll, topInset = topInset, bottomInset = bottomInset)
        }
        if (state.refreshing && tab == Tab.MAP) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = topInset))
        FloatingNav(
            tab, { tab = it },
            Modifier.align(Alignment.BottomCenter).padding(start = 20.dp, end = 20.dp, bottom = navInset + 12.dp),
        )
    }

    if (showSettings) {
        val snap = success?.snapshot
        SettingsSheet(
            settings, onSettings,
            notifsGranted = permissionGranted || Build.VERSION.SDK_INT < 33, onRequestNotifs = requestNotifs,
            followedId = state.followedId, severityByCommunity = AlertsLogic.severityMap(snap, emptySet()),
            onFollow = vm::follow,
            onResetTips = {
                welcomeDismissed = false; offlineDismissedFor = -1L; promptDismissed = false
                prefs.edit().putBoolean("welcome_dismissed", false).putLong("offline_dismissed_for", -1L)
                    .putBoolean("notif_prompt_dismissed", false).apply()
            },
            onDismiss = { showSettings = false },
        )
    }
}

/** Pestaña opaca dibujada sobre el mapa, con fundido suave. */
@Composable
private fun TabLayer(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible, enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 24 }, exit = fadeOut(tween(160)),
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
    }
}

/** Barra de navegación flotante: píldora con sombra suave, seleccionada = tinta + etiqueta. */
@Composable
private fun FloatingNav(tab: Tab, onTab: (Tab) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth().height(Dimens.navHeight), shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 12.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.forEach { t -> NavItem(t, t == tab) { onTab(t) } }
        }
    }
}

@Composable
private fun RowScope.NavItem(t: Tab, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    val mod = Modifier.weight(if (selected) 1.7f else 1f).fillMaxSize().clip(RoundedCornerShape(26.dp)).background(bg)
        .semantics { this.selected = selected }.clickable(role = Role.Tab, onClick = onClick)
    if (selected) {
        Row(mod, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(t.icon, contentDescription = null, tint = fg, modifier = Modifier.padding(end = 6.dp).height(22.dp))
            Text(stringResource(t.labelRes), style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
        }
    } else { // sin seleccionar: icono sobre etiqueta corta, para que ninguna se corte con 4 pestañas
        Column(mod, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(t.icon, contentDescription = null, tint = fg, modifier = Modifier.height(22.dp))
            Text(stringResource(t.labelRes), style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, softWrap = false)
        }
    }
}
