package com.meteoalert.miapp.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.meteoalert.miapp.data.AlertSource
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.AlertsSnapshot
import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert
import com.meteoalert.miapp.ui.theme.MeteoalertTheme

private val sample = AlertsSnapshot(
    mapOf(
        "AND" to listOf(
            WeatherAlert(AlertType.HEAT, Severity.RED, "Máxima prevista 44 °C", "2026-07-16T16:00", "2026-07-16T12:00", "2026-07-16T20:00"),
            WeatherAlert(AlertType.STORM, Severity.YELLOW, "Tormentas aisladas", "2026-07-16T21:00"),
        ),
        "GAL" to listOf(
            WeatherAlert(AlertType.RAIN, Severity.ORANGE, "30 mm/h", "2026-07-16T10:00", source = AlertSource.OFFICIAL),
        ),
    ),
    fetchedAtMs = 0L, officialAvailable = true,
)
private val okState = UiState(data = DataState.Success(sample), expandedId = "AND", followedId = "GAL")

@Composable
private fun Alerts(state: UiState, notices: Notices) =
    AlertsScreen(state, 120_000L, notices, {}, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, Modifier)

@Preview(showBackground = true, name = "Alertas")
@Composable
private fun AlertsPreview() = MeteoalertTheme { Alerts(okState, Notices(notifPrompt = true, welcome = true)) }

@Preview(showBackground = true, name = "Alertas oscuro", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AlertsDarkPreview() = MeteoalertTheme(darkTheme = true) { Alerts(okState, Notices()) }

@Preview(showBackground = true, name = "Alertas sin conexión")
@Composable
private fun OfflinePreview() = MeteoalertTheme {
    Alerts(okState.copy(data = DataState.Success(sample, FeedError.Network)), Notices(offline = true))
}

@Preview(showBackground = true, name = "Alertas cargando")
@Composable
private fun LoadingPreview() = MeteoalertTheme { Alerts(UiState(), Notices()) }

@Preview(showBackground = true, name = "Alertas error")
@Composable
private fun ErrorPreview() = MeteoalertTheme { Alerts(UiState(data = DataState.Error(FeedError.Network)), Notices()) }

@Preview(showBackground = true, name = "Info")
@Composable
private fun InfoPreview() = MeteoalertTheme { InfoScreen(false, {}, {}) }

@Preview(showBackground = true, name = "Insignias")
@Composable
private fun BadgesPreview() = MeteoalertTheme {
    Column { Severity.entries.forEach { SeverityBadge(it) } }
}

// MapScreen usa osmdroid (MapView), que no se renderiza en el panel de previews.
