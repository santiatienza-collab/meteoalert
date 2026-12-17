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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.meteoalert.miapp.data.WeatherAlert
import com.meteoalert.miapp.map.AlertGrouping
import com.meteoalert.miapp.map.CommunityPicker
import com.meteoalert.miapp.map.TypesGrid
import com.meteoalert.miapp.ui.theme.heroBrush
import com.meteoalert.miapp.ui.theme.severityColors

/**
 * Pestaña Alertas. Un único control superior (comunidad ▾) más un botón «Tipos» que abre la hoja de filtro.
 * La tarjeta expandida es la comunidad seleccionada ([UiState.selectedId]), compartida con el mapa.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(
    state: UiState, nowMs: Long, notice: NoticeKind?,
    onHiddenTypes: (Set<String>) -> Unit, onArea: (String?) -> Unit, onClearFilters: () -> Unit,
    onSelect: (String?) -> Unit, onFollow: (String, Boolean) -> Unit, onViewOnMap: (String) -> Unit,
    onEnableNotifs: () -> Unit, onDismissNotice: (NoticeKind) -> Unit,
    onRefresh: () -> Unit, onSettings: () -> Unit, onScrollConsumed: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    topInset: Dp = 0.dp, bottomInset: Dp = 0.dp,
) {
    val snap = (state.data as? DataState.Success)?.snapshot
    val hidden = state.hiddenTypes
    val rows = remember(snap, hidden, state.areaId) { AlertsLogic.rows(snap, hidden, state.areaId) }
    val severity = remember(snap, hidden) { AlertsLogic.severityMap(snap, hidden) }
    val types = remember(snap) { AlertsLogic.availableTypes(snap) }
    val counts = remember(snap) { AlertGrouping.counts(AlertsLogic.mapAlerts(snap)) }
    val empty = snap != null && rows.none { it.alerts.isNotEmpty() }
    var typesOpen by remember { mutableStateOf(false) }
    val hPad = Modifier.padding(horizontal = Dimens.screenH)

    // Elementos fijos antes de las tarjetas (para saber el índice al desplazar).
    val showNotice = notice != null && (state.data is DataState.Success || notice == NoticeKind.NOTIFS)
    val headerCount = 2 + (if (showNotice) 1 else 0) + (if (state.data is DataState.Error) 1 else 0) + (if (snap != null) 1 else 0)

    // «Ver avisos» desde el mapa: desplaza la lista hasta la comunidad seleccionada (solo si no está a la vista).
    LaunchedEffect(state.scrollPending, rows.size) {
        if (!state.scrollPending) return@LaunchedEffect
        val i = AlertsLogic.indexOfRow(rows, state.selectedId)
        if (i >= 0) {
            val target = headerCount + i
            val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == target }
            if (!visible) listState.animateScrollToItem(target)
            onScrollConsumed()
        } else if (snap != null) onScrollConsumed()
    }

    LazyColumn(
        modifier, state = listState,
        contentPadding = PaddingValues(top = topInset + 8.dp, bottom = bottomInset + 16.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.gap),
    ) {
        item(key = "hero") { HeroHeader(state, nowMs, onRefresh, onSettings, hPad) }
        item(key = "local") { LocalAlertsCard(hPad) }
        if (showNotice && notice != null) item(key = "notice") {
            when (notice) {
                NoticeKind.OFFLINE -> Notice(
                    Icons.Filled.CloudOff, stringResource(R.string.offline_banner),
                    AlertsLogic.ageLabel(AlertsLogic.ageMinutes(nowMs, (state.data as? DataState.Success)?.snapshot?.fetchedAtMs ?: nowMs)).replaceFirstChar { it.uppercase() },
                    onDismiss = { onDismissNotice(notice) }, modifier = hPad.animateItem(),
                    container = MaterialTheme.colorScheme.errorContainer, content = MaterialTheme.colorScheme.onErrorContainer,
                )
                NoticeKind.NOTIFS -> Notice(
                    Icons.Filled.Notifications, stringResource(R.string.notif_title), stringResource(R.string.notif_body),
                    actionLabel = stringResource(R.string.notif_enable), onAction = onEnableNotifs,
                    onDismiss = { onDismissNotice(notice) }, dismissDescription = stringResource(R.string.notif_dismiss_desc),
                    modifier = hPad.animateItem(),
                )
                NoticeKind.WELCOME -> Notice(
                    Icons.Filled.WbSunny, stringResource(R.string.welcome_title), stringResource(R.string.welcome_body),
                    onDismiss = { onDismissNotice(notice) }, modifier = hPad.animateItem(),
                )
            }
        }
        if (state.data is DataState.Error) item(key = "error") { ErrorState(state.data.error.message, onRefresh, hPad) }
        if (state.data is DataState.Loading) items(5, key = { "sk$it" }) { SkeletonBlock(92.dp, hPad) }
        if (snap != null) item(key = "controls") {
            Row(hPad.animateItem(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    Modifier.weight(1f), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) { CommunityPicker(state.areaId, severity, onArea, Modifier.fillMaxWidth(), embedded = true) }
                TypesButton(hidden.size) { typesOpen = true }
            }
        }
        if (empty) item(key = "empty") {
            val name = state.areaId?.let { com.meteoalert.miapp.data.Communities.byId(it)?.name }
            EmptyState(
                title = when {
                    name != null -> stringResource(R.string.empty_in, name)
                    hidden.isNotEmpty() -> stringResource(R.string.empty_filtered)
                    else -> stringResource(R.string.empty_in, stringResource(R.string.empty_spain))
                },
                canClear = hidden.isNotEmpty() || state.areaId != null, onClear = onClearFilters, modifier = hPad.animateItem(),
            )
        } else itemsIndexed(rows, key = { _, r -> r.community.id }) { i, row ->
            val expanded = state.selectedId == row.community.id
            CommunityCard(
                row, expanded, followed = state.followedId == row.community.id,
                onClick = { onSelect(if (expanded) null else row.community.id) },
                onFollow = { onFollow(row.community.id, it) }, onViewOnMap = { onViewOnMap(row.community.id) },
                provinces = if (expanded) AlertsLogic.provinceRows(snap, hidden, row.community.id) else emptyList(),
                modifier = hPad.animateItem().enter(i),
            )
        }
    }

    if (typesOpen) ModalBottomSheet(onDismissRequest = { typesOpen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(stringResource(R.string.layers_types), Modifier.padding(start = 20.dp, top = 4.dp), style = MaterialTheme.typography.titleMedium)
            TypesGrid(hidden, onHiddenTypes, counts, types = types)
        }
    }
}

/** Botón compacto «Tipos» con insignia del nº de tipos ocultos. */
@Composable
private fun TypesButton(hiddenCount: Int, onClick: () -> Unit) {
    val desc = stringResource(R.string.filter_types_desc)
    val active = hiddenCount > 0
    Row(
        Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50))
            .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = desc }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val fg = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
        Icon(Icons.Filled.Tune, null, Modifier.size(18.dp), tint = fg)
        Text(stringResource(R.string.filter_types), style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
        if (active) Box(
            Modifier.size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center,
        ) { Text("$hiddenCount", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary) }
    }
}

@Composable
private fun EmptyState(title: String, canClear: Boolean, onClear: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconDisc(Icons.Filled.CheckCircle, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, size = 64.dp)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.empty_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (canClear) TextButton(onClear, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.empty_clear)) }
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
private fun HeroHeader(state: UiState, nowMs: Long, onRefresh: () -> Unit, onSettings: () -> Unit, modifier: Modifier) {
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
        modifier.fillMaxWidth().clip(shape).background(heroBrush()).animateContentSize().padding(start = 20.dp, top = 4.dp, end = 4.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle(white, Modifier.weight(1f))
            val rot by animateFloatAsState(if (state.refreshing) 360f else 0f, tween(700), label = "rot")
            IconButton(onClick = onRefresh, enabled = !state.refreshing, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Filled.Refresh, stringResource(R.string.refresh), Modifier.size(22.dp).rotate(rot),
                    tint = white.copy(alpha = if (state.refreshing) 0.5f else 0.95f),
                )
            }
            SettingsButton(onSettings, tint = white.copy(alpha = 0.95f))
        }
        Column(Modifier.padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (hero.alertCount == 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.CheckCircle, null, Modifier.size(36.dp), tint = white)
                    Column {
                        Text(stringResource(R.string.hero_none), style = MaterialTheme.typography.headlineSmall, color = white)
                        Text(stringResource(R.string.hero_none_sub), style = MaterialTheme.typography.bodyMedium, color = white.copy(alpha = 0.85f))
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${hero.alertCount}", style = MaterialTheme.typography.displayMedium, color = white)
                    Column(Modifier.padding(bottom = 6.dp)) {
                        Text(res.getQuantityString(R.plurals.alerts_count, hero.alertCount), style = MaterialTheme.typography.titleMedium, color = white)
                        Text(
                            res.getQuantityString(R.plurals.communities_count, hero.communityCount, hero.communityCount),
                            style = MaterialTheme.typography.bodyMedium, color = white.copy(alpha = 0.85f),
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
                    Icon(Icons.Filled.Schedule, null, Modifier.size(14.dp), tint = white.copy(alpha = 0.8f))
                    Text("  $age · $src", style = MaterialTheme.typography.bodySmall, color = white.copy(alpha = 0.85f))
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
    onClick: () -> Unit, onFollow: (Boolean) -> Unit, onViewOnMap: () -> Unit, modifier: Modifier = Modifier,
    provinces: List<ProvinceRow> = emptyList(),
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
                        .padding(horizontal = 14.dp, vertical = 14.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (worst != null && sc != null) TypeDisc(worst.type, sc.container, sc.onContainer)
                    else IconDisc(Icons.Filled.CheckCircle, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(row.community.name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium, maxLines = 2)
                            if (followed) Icon(Icons.Filled.Notifications, null, Modifier.padding(start = 6.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                        if (worst != null) {
                            if (!expanded) Text(
                                worst.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                                SeverityBadge(worst.severity)
                                SourceBadge(worst.source)
                                row.alerts.map { it.type }.distinct().filter { it != worst.type }.take(4).forEach {
                                    TypeGlyph(it, MaterialTheme.colorScheme.onSurfaceVariant, 18.dp, Modifier.semantics { contentDescription = it.label })
                                }
                            }
                        }
                    }
                    val rot by animateFloatAsState(if (expanded) 180f else 0f, tween(250), label = "chev")
                    Icon(Icons.Filled.ExpandMore, null, Modifier.padding(top = 2.dp).size(24.dp).rotate(rot), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AnimatedVisibility(expanded, enter = expandVertically(tween(260)) + fadeIn(), exit = shrinkVertically(tween(200)) + fadeOut()) {
                    Column(Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ProvinceSection(provinces)
                        if (provinces.isNotEmpty()) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        // Lo que ya detalla el desglose por provincia no se repite a nivel de comunidad.
                        val shown = row.alerts.filter { it.type !in provinces.coveredTypes() }
                        if (row.alerts.isEmpty()) {
                            Text(
                                stringResource(R.string.no_alerts_48), Modifier.padding(vertical = 12.dp),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        shown.forEachIndexed { i, a ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            AlertDetail(a)
                        }
                        FilledTonalButton(onViewOnMap, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Map, null, Modifier.size(18.dp))
                            Text(stringResource(R.string.view_on_map), Modifier.padding(start = 8.dp))
                        }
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

/** Detalle de una alerta: tipo, horario, descripción, nota de carreteras (nieve/frío) y consejos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertDetail(a: WeatherAlert, modifier: Modifier = Modifier) {
    val c = severityColors(a.severity)
    Column(modifier.fillMaxWidth().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TypeDisc(a.type, c.container, c.onContainer, size = 36.dp)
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
        a.roadNote?.let { RoadNote(it, c.accent) }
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

/** Hielo/nieve en carreteras: bloque destacado, aclarando que es una estimación. */
@Composable
private fun RoadNote(note: String, accent: Color) {
    Surface(
        Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.DirectionsCar, null, Modifier.size(22.dp), tint = accent)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.road_title), style = MaterialTheme.typography.titleSmall)
                Text(note, style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.road_estimate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
