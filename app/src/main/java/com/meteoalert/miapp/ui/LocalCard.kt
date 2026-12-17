package com.meteoalert.miapp.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val feed by lazy { LocalAlertsFeed() }

private sealed interface LocalUi {
    object Off : LocalUi
    object Loading : LocalUi
    object NoFix : LocalUi
    object Failed : LocalUi
    data class Ready(val r: LocalResult) : LocalUi
}

/** «Tu ubicación»: avisos del punto del usuario, lluvia inminente (15 min) y confianza entre modelos. Opt-in. */
@Composable
fun LocalAlertsCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(UserLocation.enabled(ctx) && UserLocation.hasPermission(ctx)) }
    var ui by remember { mutableStateOf<LocalUi>(if (enabled) LocalUi.Loading else LocalUi.Off) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { UserLocation.setEnabled(ctx, true); enabled = true }
    }
    LaunchedEffect(enabled) {
        if (!enabled) { ui = LocalUi.Off; return@LaunchedEffect }
        while (true) {
            val loc = UserLocation.last(ctx)
            ui = if (loc == null) LocalUi.NoFix else withContext(Dispatchers.IO) {
                runCatching { LocalUi.Ready(feed.fetch(loc.first, loc.second)) }.getOrElse { if (ui is LocalUi.Ready) ui else LocalUi.Failed }
            }
            delay(10 * 60_000L)
        }
    }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.MyLocation, null, tint = MaterialTheme.colorScheme.primary)
                Text("Tu ubicación", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (enabled) TextButton(onClick = { UserLocation.setEnabled(ctx, false); enabled = false }) { Text("Desactivar") }
            }
            when (val s = ui) {
                LocalUi.Off -> {
                    Text("Avisos precisos de tu zona y lluvia en los próximos minutos.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = {
                        if (UserLocation.hasPermission(ctx)) { UserLocation.setEnabled(ctx, true); enabled = true }
                        else launcher.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    }) { Text("Activar ubicación") }
                }
                LocalUi.Loading -> Text("Buscando avisos…", style = MaterialTheme.typography.bodyMedium)
                LocalUi.NoFix -> Text("Sin ubicación reciente: abre el mapa y pulsa el botón de ubicación.", style = MaterialTheme.typography.bodyMedium)
                LocalUi.Failed -> Text("No se pudieron cargar los avisos de tu zona.", style = MaterialTheme.typography.bodyMedium)
                is LocalUi.Ready -> {
                    s.r.nowcast?.let { Text("☔ ${it.text}", style = MaterialTheme.typography.titleSmall) }
                    if (s.r.alerts.isEmpty() && s.r.nowcast == null) Text("Sin avisos en tu zona en las próximas 48 h.", style = MaterialTheme.typography.bodyMedium)
                    s.r.alerts.forEach { la ->
                        val a = la.alert
                        val conf = la.confidence?.let { " · ${it.label}" } ?: ""
                        Text("${a.type.emoji} ${a.type.label} (${a.severity.label})$conf", style = MaterialTheme.typography.titleSmall)
                        Text(a.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
