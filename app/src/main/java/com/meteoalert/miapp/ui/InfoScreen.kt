package com.meteoalert.miapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.data.Severity

private fun meaning(s: Severity) = when (s) {
    Severity.YELLOW -> "Fenómenos habituales pero potencialmente peligrosos para actividades expuestas. Mantente atento."
    Severity.ORANGE -> "Fenómenos meteorológicos peligrosos. Extrema la precaución y sigue las recomendaciones."
    Severity.RED -> "Fenómenos extremos y de riesgo excepcional. Evita desplazamientos y sigue a las autoridades."
}

@Composable
fun InfoScreen(modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Información", style = MaterialTheme.typography.titleLarge)
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Importante", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Esta app no sustituye a los avisos oficiales de AEMET ni a los servicios de emergencia. " +
                        "Ante una emergencia llama al 112.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        Text("Niveles de aviso", style = MaterialTheme.typography.titleMedium)
        Severity.entries.forEach { s ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SeverityBadge(s)
                Text(meaning(s), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text("Fuentes de datos", style = MaterialTheme.typography.titleMedium)
        Text("• Previsión, temperaturas, oleaje y calima: Open-Meteo (open-meteo.com, CC BY 4.0).", style = MaterialTheme.typography.bodyMedium)
        Text("• Radar de precipitación: RainViewer (rainviewer.com).", style = MaterialTheme.typography.bodyMedium)
        Text("• Mapa base: © colaboradores de OpenStreetMap (openstreetmap.org/copyright).", style = MaterialTheme.typography.bodyMedium)
        Text(
            "Los avisos se calculan a partir de la previsión con umbrales propios y pueden diferir de los oficiales.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
