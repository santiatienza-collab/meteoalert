package com.meteoalert.miapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.R
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.AlertsSnapshot
import com.meteoalert.miapp.data.WeatherAlert
import com.meteoalert.miapp.ui.theme.heroBrush
import com.meteoalert.miapp.ui.theme.severityColors

/** Avisos informativos descartables que puede mostrar la pestaña Alertas. */
data class Notices(val notifPrompt: Boolean = false, val offline: Boolean = false, val welcome: Boolean = false)

@Composable
fun AlertsScreen(
    state: UiState, nowMs: Long, notices: Notices,
    onToggleType: (AlertType) -> Unit, onClearFilter: () -> Unit,
    onExpand: (String?) -> Unit, onFollow: (String, Boolean) -> Unit,
    onEnableNotifs: () -> Unit, onDismissNotifPrompt: () -> Unit,
    onDismissOffline: () -> Unit, onDismissWelcome: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    topInset: Dp = 0.dp, bottomInset: Dp = 0.dp,
) {
    val snap = (state.data as? DataState.Success)?.snapshot
    val rows = remember(snap, state.filter) { AlertsLogic.rows(snap, state.filter) }
    val types = remember(snap) { AlertsLogic.availableTypes(snap) }
    val hPad = Modifier.padding(horizontal = Dimens.screenH)
    LazyColumn(
        modifier, state = listState,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = topInset + 8.dp, bottom = bottomInset + 16.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.gap),
    ) {
        item(key = "hero") {
            HeroHeader(state, nowMs, onRefresh, hPad)
        }
        if (notices.offline && state.data is DataState.Success) item(key = "offline") {
            Notice(
                Icons.Filled.CloudOff, stringResource(R.string.offline_banner),
                AlertsLogic.ageLabel(AlertsLogic.ageMinutes(nowMs, state.data.snapshot.fetchedAtMs)).replaceFirstChar { it.uppercase() },
                onDismiss = onDismissOffline, modifier = hPad.animateItem(),
                container = MaterialTheme.colorScheme.errorContainer, content = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
        if (notices.notifPrompt) item(key = "notif") {
            Notice(
                Icons.Filled.Notifications, stringResource(R.string.notif_title), stringResource(R.string.notif_body),
                actionLabel = stringResource(R.string.notif_enable), onAction = onEnableNotifs,
                onDismiss = onDismissNotifPrompt, dismissDescription = stringResource(R.string.notif_dismiss_desc),
                modifier = hPad.animateItem(),
            )
        }
        if (notices.welcome && snap != null) item(key = "welcome") {
            Notice(
                Icons.Filled.WbSunny, stringResource(R.string.welcome_title), stringResource(R.string.welcome_body),
                onDismiss = onDismissWelcome, modifier = hPad.animateItem(),
            )
        }
        if (state.data is DataState.Error) item(key = "error") {
            ErrorState(state.data.error.message, onRefresh, hPad)
        }
        if (state.data is DataState.Loading) {
            items(5, key = { "sk$it" }) { SkeletonBlock(92.dp, hPad) }
        }
        if (types.isNotEmpty()) item(key = "filters") {
            LazyRow(
                Modifier.animateItem(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Dimens.screenH),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { FilterPill(stringResource(R.string.filter_all), state.filter.isEmpty(), null, onClearFilter) }
                items(types) { t -> FilterPill(t.label, t in state.filter, t.icon(), { onToggleType(t) }) }
            }
        }
        if (snap != null) item(key = "section") {
            Row(hPad.animateItem().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.section_communities).uppercase(),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${rows.count { it.alerts.isNotEmpty() }} / ${rows.size}", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(rows, key = { _, r -> r.community.id }) { i, row ->
            val expanded = state.expandedId == row.community.id
            CommunityCard(
                row, expanded, followed = state.followedId == row.community.id,
                onClick = { onExpand(if (expanded) null else row.community.id) },
                onFollow = { onFollow(row.community.id, it) },
                modifier = hPad.animateItem().enter(i),
            )
        }
    }
}

/** Entrada escalonada y suave (solo para las primeras tarjetas visibles). */
@Composable
private fun Modifier.enter(index: Int): Modifier {
    var shown by remember { mutableStateOf(index >= 8) }
    LaunchedEffect(Unit) { shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(380, delayMillis = if (index < 8) index * 45 else 0), label = "enter")
    return graphicsLayer { alpha = a; translationY = (1f - a) * 28f }
}

@Composable
private fun HeroHeader(state: UiState, nowMs: Long, onRefresh: () -> Unit, modifier: Modifier) {
    val snap = (state.data as? DataState.Success)?.snapshot
    val shape = RoundedCornerShape(28.dp)
    if (state.data is DataState.Loading) {
        Box(modifier.fillMaxWidth().height(176.dp).clip(shape).shimmer())
        return
    }
    if (state.data is DataState.Error) return
    val hero = remember(snap) { AlertsLogic.hero(snap) }
    val res = LocalContext.current.resources
    val white = Color.White
    Column(
        modifier.fillMaxWidth().clip(shape).background(heroBrush()).animateContentSize().padding(start = 20.dp, top = 8.dp, end = 8.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.hero_kicker).uppercase(), style = MaterialTheme.typography.labelSmall,
                color = white.copy(alpha = 0.75f), modifier = Modifier.weight(1f),
            )
            val rot by animateFloatAsState(if (state.refreshing) 360f else 0f, tween(700), label = "rot")
            IconButton(onClick = onRefresh, enabled = !state.refreshing, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Filled.Refresh, stringResource(R.string.refresh), Modifier.size(22.dp).rotate(rot),
                    tint = white.copy(alpha = if (state.refreshing) 0.5f else 0.95f),
                )
            }
        }
        Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (hero.alertCount == 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.CheckCircle, null, Modifier.size(36.dp), tint = white)
                    Column {
                        Text(stringResource(R.string.hero_none), style = MaterialTheme.typography.headlineSmall, color = white)
                        Text(stringResource(R.string.hero_none_sub), style = MaterialTheme.typography.bodyMedium, color = white.copy(alpha = 0.8f))
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${hero.alertCount}", style = MaterialTheme.typography.displayMedium, color = white)
                    Column(Modifier.padding(bottom = 6.dp)) {
                        Text(res.getQuantityString(R.plurals.alerts_count, hero.alertCount), style = MaterialTheme.typography.titleMedium, color = white)
                        Text(
                            res.getQuantityString(R.plurals.communities_count, hero.communityCount, hero.communityCount),
                            style = MaterialTheme.typography.bodyMedium, color = white.copy(alpha = 0.8f),
                        )
                    }
                }
                hero.worst?.let { (c, a) ->
                    val sc = severityColors(a.severity)
                    Surface(color = sc.container, contentColor = sc.onContainer, shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(a.severity.icon(), null, Modifier.size(18.dp))
                            Text(
                                stringResource(R.string.hero_worst, a.severity.label, c.name),
                                Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
            if (snap != null) {
                val mins = AlertsLogic.ageMinutes(nowMs, snap.fetchedAtMs)
                val age = when {
                    mins < 1 -> stringResource(R.string.updated_now)
                    mins < 60 -> stringResource(R.string.updated_min, mins.toInt())
                    else -> stringResource(R.string.updated_hours, (mins / 60).toInt())
                }
                val src = stringResource(if (snap.officialAvailable) R.string.hero_official else R.string.hero_forecast_only)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Schedule, null, Modifier.size(14.dp), tint = white.copy(alpha = 0.75f))
                    Text(
                        "  $age · $src", style = MaterialTheme.typography.bodySmall, color = white.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

/** Aviso informativo compacto y descartable (cruceta «Cerrar» de 48 dp). */
@Composable
fun Notice(
    icon: ImageVector, title: String, body: String,
    onDismiss: () -> Unit, modifier: Modifier = Modifier,
    actionLabel: String? = null, onAction: () -> Unit = {}, dismissDescription: String? = null,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = container, contentColor = content) {
        Row(Modifier.padding(start = 14.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, null, Modifier.padding(top = 12.dp).size(22.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp, top = 10.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (body.isNotEmpty()) Text(body, style = MaterialTheme.typography.bodyMedium)
                if (actionLabel != null) TextButton(onAction, Modifier.heightIn(min = 48.dp)) { Text(actionLabel) }
            }
            IconButton(onDismiss, Modifier.size(48.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = dismissDescription ?: stringResource(R.string.close), modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IconDisc(Icons.Filled.CloudOff, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant, size = 72.dp)
        Text(stringResource(R.string.error_title), style = MaterialTheme.typography.titleMedium)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onRetry, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.error_retry)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityCard(
    row: CommunityRow, expanded: Boolean, followed: Boolean,
    onClick: () -> Unit, onFollow: (Boolean) -> Unit, modifier: Modifier = Modifier,
) {
    val max = row.maxSeverity
    val worst = row.alerts.firstOrNull()
    val sc = max?.let { severityColors(it) }
    val accent = sc?.accent ?: MaterialTheme.colorScheme.outlineVariant
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(accent))
            Column(Modifier.weight(1f).animateContentSize()) {
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
                        .padding(horizontal = 14.dp, vertical = if (worst == null) 6.dp else 14.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (worst != null && sc != null) IconDisc(worst.type.icon(), sc.container, sc.onContainer)
                    else IconDisc(Icons.Filled.CheckCircle, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant, size = 32.dp, modifier = Modifier.padding(top = 4.dp))
                    Column(Modifier.weight(1f).padding(top = if (worst == null) 6.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(row.community.name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium, maxLines = 2)
                            if (followed) Icon(Icons.Filled.Notifications, null, Modifier.padding(start = 6.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                        if (worst == null) {
                            if (!expanded) Text(stringResource(R.string.no_alerts), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            if (!expanded) Text(
                                worst.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                                SeverityBadge(worst.severity)
                                SourceBadge(worst.source)
                                row.alerts.map { it.type }.distinct().filter { it != worst.type }.take(4).forEach {
                                    Icon(it.icon(), it.label, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    val rot by animateFloatAsState(if (expanded) 180f else 0f, tween(250), label = "chev")
                    Icon(Icons.Filled.ExpandMore, null, Modifier.padding(top = if (worst == null) 8.dp else 2.dp).size(24.dp).rotate(rot), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AnimatedVisibility(expanded, enter = expandVertically(tween(260)) + fadeIn(), exit = shrinkVertically(tween(200)) + fadeOut()) {
                    Column(Modifier.padding(horizontal = 14.dp).padding(bottom = 6.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        if (row.alerts.isEmpty()) {
                            Text(
                                stringResource(R.string.no_alerts_48), Modifier.padding(vertical = 12.dp),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        row.alerts.forEachIndexed { i, a ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            AlertDetail(a)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Switch) { onFollow(!followed) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.follow), style = MaterialTheme.typography.titleSmall)
                                if (followed) Text(stringResource(R.string.following), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(followed, null)
                        }
                    }
                }
            }
        }
    }
}

/** Detalle de una alerta: tipo, horario, descripción y consejos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertDetail(a: WeatherAlert, modifier: Modifier = Modifier) {
    val c = severityColors(a.severity)
    Column(modifier.fillMaxWidth().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconDisc(a.type.icon(), c.container, c.onContainer, size = 32.dp)
            Column(Modifier.weight(1f)) {
                Text(a.type.label, style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Schedule, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        " " + AlertsLogic.formatRange(a), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SeverityBadge(a.severity)
            SourceBadge(a.source)
        }
        Text(a.detail, style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.what_to_do).uppercase(), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        a.advice.forEach {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.CheckCircle, null, Modifier.padding(top = 3.dp).size(14.dp), tint = c.accent)
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
