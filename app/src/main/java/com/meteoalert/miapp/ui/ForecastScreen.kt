package com.meteoalert.miapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.R
import com.meteoalert.miapp.data.CommunityForecast
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.ForecastPoints
import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.ForecastSnapshot
import com.meteoalert.miapp.data.HourForecast
import com.meteoalert.miapp.data.WeatherCodes
import com.meteoalert.miapp.map.AlertGlyph
import com.meteoalert.miapp.map.CommunityPicker
import com.meteoalert.miapp.map.ForecastChip
import com.meteoalert.miapp.map.ForecastMap
import com.meteoalert.miapp.map.TempScale
import kotlin.math.roundToInt

@Composable
fun ForecastScreen(
    state: ForecastUiState, nowMs: Long, onRefresh: () -> Unit, onSettings: () -> Unit,
    modifier: Modifier = Modifier, topInset: Dp = 0.dp, bottomInset: Dp = 0.dp,
) {
    val snap = state.snapshot
    var day by rememberSaveable { mutableIntStateOf(0) }
    var hour by rememberSaveable { mutableIntStateOf(ForecastLogic.madridHour()) }
    var daily by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetId by rememberSaveable { mutableStateOf<String?>(null) }

    val chips = remember(snap, day, hour, daily) {
        if (snap == null) emptyList() else ForecastPoints.chips.mapNotNull { c ->
            val prov = com.meteoalert.miapp.data.Provinces.byId(c.id) != null
            val multi = !prov && com.meteoalert.miapp.data.Provinces.ofCommunity(c.id).isNotEmpty()
            val zmin = if (prov) ForecastPoints.PROVINCE_ZOOM else 0.0
            val zmax = if (multi) ForecastPoints.PROVINCE_ZOOM else 99.0
            val grp = if (prov) ForecastPoints.communityOf(c.id) else if (multi) c.id else null
            val f = snap.byCommunity[c.id] ?: return@mapNotNull null
            val d = f.days.getOrNull(day) ?: return@mapNotNull null
            if (daily) {
                val noon = f.hourAt(day, 12)
                ForecastChip(c.id, c.lat, c.lon, WeatherCodes.iconKey(noon?.code ?: d.code, true),
                    "${ForecastLogic.deg(d.tMax)}/${ForecastLogic.deg(d.tMin)}", TempScale.color(d.tMax), zmin, zmax, grp)
            } else {
                val h = f.hourAt(day, hour) ?: return@mapNotNull null
                ForecastChip(c.id, c.lat, c.lon, WeatherCodes.iconKey(h.code, h.isDay), ForecastLogic.deg(h.temp), TempScale.color(h.temp), zmin, zmax, grp)
            }
        }
    }

    Column(modifier.fillMaxSize().padding(top = topInset)) {
        Row(Modifier.fillMaxWidth().padding(start = Dimens.screenH, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            CommunityPicker(
                selectedId?.let { ForecastPoints.communityOf(it) }, emptyMap(), { selectedId = it },
                Modifier.weight(1f).padding(end = 4.dp),
            )
            SettingsButton(onSettings)
        }
        if (snap != null) {
            DayRow(snap, day, selectedId) { day = it }
        }
        state.error?.let { ErrorBar(it, snap != null, state.loading, onRefresh) }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(RoundedCornerShape(20.dp))) {
            ForecastMap(chips, selectedId, { id -> selectedId = id; if (id != null) sheetId = id })
            if (snap == null && state.error == null) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                        Text(stringResource(R.string.forecast_loading), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        HourBar(snap, nowMs, hour, daily, { hour = it; daily = false }, { daily = !daily })
        Spacer(Modifier.height(bottomInset))
    }

    val sid = sheetId
    val f = sid?.let { snap?.byCommunity?.get(it) }
    if (sid != null && f != null) {
        DetailSheet(f, ForecastPoints.nameOf(sid), day, hour, daily, { day = it }, { sheetId = null })
    }
}

@Composable
private fun DayRow(snap: ForecastSnapshot, day: Int, selectedId: String?, onDay: (Int) -> Unit) {
    val dates = snap.dates
    val one = selectedId?.let { snap.byCommunity[it] }
    // Los 7 días caben siempre en el ancho (sin recorte ni desplazamiento lateral).
    Row(Modifier.fillMaxWidth().padding(horizontal = Dimens.screenH), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        dates.forEachIndexed { i, date ->
            val days = one?.let { listOf(it) } ?: snap.byCommunity.values.toList()
            val ds = days.mapNotNull { it.days.getOrNull(i) }
            val tMax = ds.map { it.tMax }.filter { !it.isNaN() }.average()
            val tMin = ds.map { it.tMin }.filter { !it.isNaN() }.average()
            val code = if (one != null) one.hourAt(i, 12)?.code ?: one.days[i].code
            else ds.groupingBy { it.code }.eachCount().maxByOrNull { it.value }?.key ?: 3
            val sel = i == day
            val label = ForecastLogic.dayLabel(date, i)
            val desc = "$label, ${WeatherCodes.label(code)}, ${ForecastLogic.deg(tMax)} / ${ForecastLogic.deg(tMin)}"
            Surface(
                onClick = { onDay(i) }, shape = RoundedCornerShape(16.dp),
                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                contentColor = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f).semantics { contentDescription = desc; selected = sel },
            ) {
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label.substringBefore(' '), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    AlertGlyph(WeatherCodes.iconKey(code, true), LocalContentColorOf(sel), Modifier.padding(vertical = 2.dp).size(22.dp))
                    Text(ForecastLogic.deg(tMax), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    Text(ForecastLogic.deg(tMin), style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false, color = LocalContentColorOf(sel).copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun LocalContentColorOf(sel: Boolean): Color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

@Composable
private fun ErrorBar(error: FeedError, hasData: Boolean, loading: Boolean, onRetry: () -> Unit) {
    val msg = when (error) {
        FeedError.RateLimited -> stringResource(if (hasData) R.string.forecast_err_rate_cached else R.string.forecast_err_rate)
        FeedError.Network, FeedError.Timeout -> stringResource(if (hasData) R.string.forecast_err_net_cached else R.string.forecast_err_net)
        else -> stringResource(R.string.forecast_err_generic)
    }
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = Dimens.screenH, vertical = 4.dp), shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(msg, Modifier.weight(1f).padding(vertical = 6.dp), style = MaterialTheme.typography.bodySmall)
            TextButton(onRetry, enabled = !loading) { Text(stringResource(R.string.error_retry)) }
        }
    }
}

@Composable
private fun HourBar(snap: ForecastSnapshot?, nowMs: Long, hour: Int, daily: Boolean, onHour: (Int) -> Unit, onDaily: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Dimens.screenH)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (daily) stringResource(R.string.forecast_day_summary) else "%02d:00".format(hour),
                Modifier.widthIn(min = 64.dp).padding(end = 8.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false,
                color = if (daily) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            val hourDesc = stringResource(R.string.forecast_hour_desc)
            Slider(
                value = hour.toFloat(), onValueChange = { onHour(it.roundToInt()) }, valueRange = 0f..23f, steps = 22,
                modifier = Modifier.weight(1f).semantics { contentDescription = hourDesc },
            )
            FilterPill(
                stringResource(R.string.forecast_day_btn), daily, Icons.Filled.CalendarToday, onDaily,
                Modifier.padding(start = 8.dp),
            )
        }
        if (snap != null) {
            val min = (snap.ageMs(nowMs) / 60_000).toInt()
            Text(
                stringResource(R.string.forecast_updated, if (min < 1) 0 else min),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailSheet(
    f: CommunityForecast, name: String, day: Int, hour: Int, daily: Boolean,
    onDay: (Int) -> Unit, onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.screenH).padding(bottom = 16.dp)) {
            Text(name, style = MaterialTheme.typography.titleLarge)
            val d = f.days.getOrNull(day)
            val h: HourForecast? = if (daily) f.hourAt(day, 12) else f.hourAt(day, hour)
            val dayName = ForecastLogic.dayLabel(d?.date ?: "2000-01-01", day)
            Text(
                if (daily) "$dayName · ${stringResource(R.string.forecast_day_summary)}" else "$dayName · %02d:00".format(hour),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (h != null && d != null) {
                Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AlertGlyph(WeatherCodes.iconKey(h.code, h.isDay), MaterialTheme.colorScheme.onSurface, Modifier.size(56.dp))
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(
                            if (daily) "${ForecastLogic.deg(d.tMax)} / ${ForecastLogic.deg(d.tMin)}" else ForecastLogic.deg(h.temp),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(WeatherCodes.label(h.code), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                val rain = if (daily) stringResource(R.string.forecast_rain, d.precipProbMax, "%.1f".format(d.precipMm))
                else stringResource(R.string.forecast_rain, h.precipProb, "%.1f".format(h.precipMm))
                val wind = if (daily) stringResource(R.string.forecast_wind_max, d.windMaxKmh.roundToInt())
                else stringResource(R.string.forecast_wind, h.windKmh.roundToInt(), h.gustKmh.roundToInt())
                Text(rain, style = MaterialTheme.typography.bodyMedium)
                Text(wind, style = MaterialTheme.typography.bodyMedium)
            }
            Text(stringResource(R.string.forecast_24h), Modifier.padding(top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
            val hours = f.hoursOf(day)
            val ls = rememberLazyListState()
            LaunchedEffect(day) { ls.scrollToItem((hour - 1).coerceIn(0, (hours.size - 1).coerceAtLeast(0))) }
            LazyRow(state = ls, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(hours) { _, x ->
                    val cur = !daily && x.hour == hour
                    Column(
                        Modifier.clip(RoundedCornerShape(12.dp))
                            .background(if (cur) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .width(52.dp).padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("%02d".format(x.hour), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AlertGlyph(WeatherCodes.iconKey(x.code, x.isDay), MaterialTheme.colorScheme.onSurface, Modifier.padding(vertical = 3.dp).size(24.dp))
                        Text(ForecastLogic.deg(x.temp), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Text(stringResource(R.string.forecast_7days), Modifier.padding(top = 14.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
            f.days.forEachIndexed { i, x ->
                val label = ForecastLogic.dayLabel(x.date, i)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (i == day) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                        .clickable { onDay(i) }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, Modifier.width(64.dp), style = MaterialTheme.typography.bodyMedium)
                    AlertGlyph(WeatherCodes.iconKey(f.hourAt(i, 12)?.code ?: x.code, true), MaterialTheme.colorScheme.onSurface, Modifier.size(26.dp))
                    Text(
                        "${ForecastLogic.deg(x.tMax)} / ${ForecastLogic.deg(x.tMin)}", Modifier.weight(1f).padding(start = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        stringResource(R.string.forecast_rain_short, x.precipProbMax, "%.1f".format(x.precipMm)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}
