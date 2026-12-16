package com.meteoalert.miapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.R
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.map.CommunityPicker
import com.meteoalert.miapp.ui.theme.AppPalette

/** Hoja de Opciones: modo, apariencia (paleta + tamaño de texto), radar, notificaciones y ayudas. Todo se aplica y guarda al instante. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings, onSettings: ((AppSettings) -> AppSettings) -> Unit,
    notifsGranted: Boolean, onRequestNotifs: () -> Unit,
    followedId: String?, severityByCommunity: Map<String, Severity?>, onFollow: (String?) -> Unit,
    onResetTips: () -> Unit, onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)

            Section(R.string.settings_mode)
            Segmented(
                ThemeMode.entries, settings.mode, { m -> onSettings { it.copy(mode = m) } },
                { stringResource(when (it) { ThemeMode.DARK -> R.string.mode_dark; ThemeMode.LIGHT -> R.string.mode_light; ThemeMode.SYSTEM -> R.string.mode_auto }) },
            )

            Section(R.string.settings_appearance)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AppPalette.entries.forEach { p -> PaletteSwatch(p, p == settings.palette, Modifier.weight(1f)) { onSettings { it.copy(palette = p) } } }
            }
            Label(R.string.settings_text_size)
            Segmented(
                TextSize.entries, settings.textSize, { t -> onSettings { it.copy(textSize = t) } },
                { stringResource(if (it == TextSize.NORMAL) R.string.text_normal else R.string.text_large) },
            )
            Label(R.string.settings_radar_speed)
            Segmented(
                RadarSpeed.entries, settings.radar, { r -> onSettings { it.copy(radar = r) } },
                { stringResource(if (it == RadarSpeed.NORMAL) R.string.radar_normal else R.string.radar_slow) },
            )

            Section(R.string.settings_notifs)
            val on = settings.notifsEnabled && notifsGranted
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Switch) {
                    val next = !on
                    onSettings { it.copy(notifsEnabled = next) }
                    if (next && !notifsGranted) onRequestNotifs()
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_notifs_switch), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(if (settings.notifsEnabled && !notifsGranted) R.string.settings_notifs_blocked else R.string.settings_notifs_sub),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(on, null)
            }
            Label(R.string.settings_followed)
            Surface(
                Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                CommunityPicker(followedId, severityByCommunity, onFollow, Modifier.fillMaxWidth(), embedded = true, allLabel = stringResource(R.string.settings_followed_none))
            }

            var done by remember { mutableStateOf(false) }
            TextButton({ onResetTips(); done = true }, Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(if (done) R.string.settings_tips_done else R.string.settings_tips))
            }
        }
    }
}

@Composable
private fun Section(res: Int) {
    Text(stringResource(res).uppercase(), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Label(res: Int) {
    Text(stringResource(res), style = MaterialTheme.typography.labelLarge)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Segmented(options: List<T>, selected: T, onSelect: (T) -> Unit, label: @Composable (T) -> String) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, o ->
            SegmentedButton(
                selected = o == selected, onClick = { onSelect(o) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size), modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(label(o), maxLines = 1) }
        }
    }
}

/** Muestra de paleta: círculo con el color primario (claro) y una marca si está elegida. */
@Composable
private fun PaletteSwatch(p: AppPalette, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val name = stringResource(p.labelRes)
    Column(
        modifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.small).clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected; contentDescription = name }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val ring = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant
        Box(
            Modifier.size(44.dp).clip(CircleShape).border(if (selected) 3.dp else 1.dp, ring, CircleShape).padding(5.dp).clip(CircleShape)
                .background(p.swatch),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = androidx.compose.ui.graphics.Color.White) }
        Text(name, style = MaterialTheme.typography.labelMedium, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
    }
}
