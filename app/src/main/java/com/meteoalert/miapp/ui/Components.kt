package com.meteoalert.miapp.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.R
import com.meteoalert.miapp.data.AlertSource
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.map.AlertGlyph
import com.meteoalert.miapp.ui.theme.ScreenTitleStyle
import androidx.compose.material.icons.filled.Settings
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.ui.theme.severityColors

/** Márgenes y ritmo comunes a las tres pestañas. */
object Dimens {
    val screenH = 16.dp
    val gap = 12.dp
    val navHeight = 64.dp
}

fun Severity.icon(): ImageVector = when (this) {
    Severity.YELLOW -> Icons.Filled.Info
    Severity.ORANGE -> Icons.Filled.Warning
    Severity.RED -> Icons.Filled.Report
}

/** Etiqueta de severidad: icono + texto (no depende solo del color). */
@Composable
fun SeverityBadge(s: Severity, modifier: Modifier = Modifier) {
    val levelDesc = stringResource(R.string.level_desc, s.label)
    val c = severityColors(s)
    Surface(
        modifier = modifier.semantics { contentDescription = levelDesc },
        color = c.container, contentColor = c.onContainer, shape = RoundedCornerShape(50),
    ) {
        Row(Modifier.padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(s.icon(), contentDescription = null, Modifier.size(14.dp))
            Text(" ${s.label}", style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/** Insignia de origen: «Oficial» (AEMET) vs «Previsión». */
@Composable
fun SourceBadge(source: AlertSource, modifier: Modifier = Modifier) {
    val official = source == AlertSource.OFFICIAL
    val color = if (official) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.clip(RoundedCornerShape(50)).border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(if (official) Icons.Filled.Verified else Icons.Filled.Cloud, null, Modifier.size(12.dp), tint = color)
        Text(
            stringResource(if (official) R.string.badge_official else R.string.badge_forecast),
            style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1,
        )
    }
}

/** Cruceta de cierre estándar: objetivo táctil 48 dp, descripción «Cerrar». */
@Composable
fun CloseButton(
    onClick: () -> Unit, modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    IconButton(onClick, modifier.size(48.dp)) {
        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Píldora de filtro fina con zona táctil de 48 dp. */
@Composable
fun FilterPill(label: String, selected: Boolean, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(bg)
                .border(1.dp, if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = fg)
            Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
        }
    }
}

/** Efecto shimmer para esqueletos de carga. */
@Composable
fun Modifier.shimmer(): Modifier {
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "x")
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val hi = MaterialTheme.colorScheme.surfaceContainerHighest
    return this.background(
        Brush.linearGradient(listOf(base, hi, base), start = Offset(x * 1400f - 400f, 0f), end = Offset(x * 1400f, 200f)),
    )
}

@Composable
fun SkeletonBlock(height: Dp, modifier: Modifier = Modifier, widthFraction: Float = 1f) {
    Box(modifier.fillMaxWidth(widthFraction).height(height).clip(RoundedCornerShape(10.dp)).shimmer())
}

/** Círculo tintado con un icono dentro. */
@Composable
fun IconDisc(icon: ImageVector, container: Color, tint: Color, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(modifier.size(size).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.55f), tint = tint)
    }
}

/** Icono del tipo de aviso (mismo dibujo que el mapa), para listas, detalle y filtros. */
@Composable
fun TypeGlyph(type: AlertType, tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) =
    AlertGlyph(type.name, tint, modifier.size(size))

/** Círculo tintado con el icono del tipo de aviso. */
@Composable
fun TypeDisc(type: AlertType, container: Color, tint: Color, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(modifier.size(size).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
        AlertGlyph(type.name, tint, Modifier.size(size * 0.6f))
    }
}

/** Botón discreto de Opciones, igual en las tres pestañas (objetivo táctil 48 dp). */
@Composable
fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    IconButton(onClick, modifier.size(48.dp)) {
        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_desc), tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** Título de pantalla (marca): mismo estilo en Mapa, Alertas e Info. */
@Composable
fun ScreenTitle(color: Color, modifier: Modifier = Modifier) {
    Text(stringResource(R.string.brand), modifier, style = ScreenTitleStyle, color = color, maxLines = 1)
}
