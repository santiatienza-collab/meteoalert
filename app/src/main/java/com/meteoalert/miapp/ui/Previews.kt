package com.meteoalert.miapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.AlertsSnapshot
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert
import com.meteoalert.miapp.ui.theme.MeteoalertTheme

private val sample = AlertsSnapshot(
    mapOf(
        "AND" to listOf(
            WeatherAlert(AlertType.HEAT, Severity.RED, "Máxima prevista 44 °C", "2026-07-16T16:00", "2026-07-16T12:00", "2026-07-16T20:00"),
            WeatherAlert(AlertType.STORM, Severity.YELLOW, "Tormentas aisladas", "2026-07-16T21:00"),
        ),
        "GAL" to listOf(WeatherAlert(AlertType.RAIN, Severity.ORANGE, "30 mm/h", "2026-07-16T10:00")),
    ),
    fetchedAtMs = 0L,
)
private val okState = UiState(data = DataState.Success(sample), selectedId = "AND")

@Preview(showBackground = true, name = "Alertas")
@Composable
private fun AlertsPreview() = MeteoalertTheme(dynamicColor = false) {
    AlertsScreen(okState, 120_000L, true, {}, {}, {}, {}, {}, {}, Modifier)
}

@Preview(showBackground = true, name = "Alertas sin conexión")
@Composable
private fun OfflinePreview() = MeteoalertTheme(dynamicColor = false) {
    AlertsScreen(
        okState.copy(data = DataState.Success(sample, com.meteoalert.miapp.data.FeedError.Network)),
        3_600_000L, false, {}, {}, {}, {}, {}, {}, Modifier,
    )
}

@Preview(showBackground = true, name = "Info")
@Composable
private fun InfoPreview() = MeteoalertTheme(dynamicColor = false) { InfoScreen() }

@Preview(showBackground = true, name = "Insignias")
@Composable
private fun BadgesPreview() = MeteoalertTheme(dynamicColor = false) {
    androidx.compose.foundation.layout.Column { Severity.entries.forEach { SeverityBadge(it) } }
}

// MapScreen usa osmdroid (MapView), que no se renderiza en el panel de previews.
