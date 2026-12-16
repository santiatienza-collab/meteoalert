package com.meteoalert.miapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meteoalert.miapp.data.OpenMeteoSource
import com.meteoalert.miapp.data.WeatherAlert
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val lat: Double = 40.4168, val lon: Double = -3.7038, // Madrid por defecto
    val loading: Boolean = false, val error: Boolean = false,
    val alerts: List<WeatherAlert> = emptyList(),
)

class MainViewModel(private val source: OpenMeteoSource = OpenMeteoSource()) : ViewModel() {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init { load(_state.value.lat, _state.value.lon) }

    fun load(lat: Double, lon: Double) {
        _state.value = _state.value.copy(lat = lat, lon = lon, loading = true, error = false)
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { source.fetchAlerts(lat, lon) }
            _state.value = _state.value.copy(loading = false, error = r == null, alerts = r ?: emptyList())
        }
    }
}
