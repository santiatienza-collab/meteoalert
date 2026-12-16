package com.meteoalert.miapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.R
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.ui.theme.heroBrush
import com.meteoalert.miapp.ui.theme.severityColors

@Composable
fun InfoScreen(
    notifGranted: Boolean, onEnableNotifs: () -> Unit, onResetTips: () -> Unit,
    modifier: Modifier = Modifier, scroll: ScrollState = rememberScrollState(),
    topInset: Dp = 0.dp, bottomInset: Dp = 0.dp,
) {
    val h = Modifier.padding(horizontal = Dimens.screenH)
    Column(
        modifier.verticalScroll(scroll).padding(top = topInset + 8.dp, bottom = bottomInset + 16.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.gap),
    ) {
        // Cabecera con el mismo lenguaje que la de Alertas: gradiente + cifra grande.
        Column(
            h.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(heroBrush()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.info_title).uppercase(), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Call, null, Modifier.size(32.dp), tint = Color.White)
                Text(stringResource(R.string.info_112_title), style = MaterialTheme.typography.headlineMedium, color = Color.White)
            }
            Text(stringResource(R.string.info_112_body), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
        }
        SectionTitle(stringResource(R.string.info_levels), h)
        Severity.entries.forEach { s -> LevelCard(s, h) }
        SectionTitle(stringResource(R.string.info_notifs), h)
        Card2(h) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconDisc(Icons.Filled.Notifications, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    stringResource(if (notifGranted) R.string.info_notifs_on else R.string.info_notifs_off),
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (!notifGranted) Button(onEnableNotifs, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.info_notifs_action)) }
        }
        SectionTitle(stringResource(R.string.info_sources), h)
        Card2(h) {
            listOf(R.string.src_openmeteo, R.string.src_aemet, R.string.src_rainviewer, R.string.src_osm, R.string.src_esri).forEach {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.padding(top = 8.dp).size(6.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.secondary))
                    Text(stringResource(it), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Text(
            stringResource(R.string.info_disclaimer), h, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onResetTips, h.heightIn(min = 48.dp)) { Text(stringResource(R.string.info_reset_tips)) }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier) {
    Text(text.uppercase(), modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Card2(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } }
}

@Composable
private fun LevelCard(s: Severity, modifier: Modifier) {
    val c = severityColors(s)
    Surface(
        modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(c.accent))
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SeverityBadge(s)
                Text(
                    stringResource(
                        when (s) { Severity.YELLOW -> R.string.info_yellow; Severity.ORANGE -> R.string.info_orange; Severity.RED -> R.string.info_red },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
