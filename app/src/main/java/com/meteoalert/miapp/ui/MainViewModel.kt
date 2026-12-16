package com.meteoalert.miapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.AlertsRepository
import com.meteoalert.miapp.data.AlertsResult
import com.meteoalert.miapp.data.CurrentTemperatures
import com.meteoalert.miapp.data.TempPoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val data: DataState = DataState.Loading,
    val refreshing: Boolean = false,
    val temps: List<TempPoint> = emptyList(),
    val selectedId: String? = null,
    val filter: Set<AlertType> = emptySet(),
    val showRadar: Boolean = true,
    val showTemps: Boolean = true,
    val showAlerts: Boolean = true,
)

class MainViewModel(
    private val loadAlerts: (Boolean) -> AlertsResult = AlertsRepository()::getAlerts,
    private val loadTemps: (Boolean) -> List<TempPoint> = CurrentTemperatures()::fetchTemperatures,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init { refresh(force = false) }

    /** [force] = ignora la caché (acción del usuario). Con TTL el repositorio evita peticiones de más. */
    fun refresh(force: Boolean = false) {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            val alerts = withContext(io) { runCatching { loadAlerts(force) }.getOrNull() }
            val temps = withContext(io) { runCatching { loadTemps(force) }.getOrNull() }
            _state.update { s ->
                s.copy(
                    refreshing = false,
                    data = alerts?.let(AlertsLogic::toDataState) ?: s.data.takeIf { it is DataState.Success }
                        ?: DataState.Error(com.meteoalert.miapp.data.FeedError.Network),
                    temps = temps ?: s.temps,
                )
            }
        }
    }

    fun select(id: String?) = _state.update { it.copy(selectedId = id) }
    fun toggleType(t: AlertType) = _state.update { it.copy(filter = AlertsLogic.toggle(it.filter, t)) }
    fun clearFilter() = _state.update { it.copy(filter = emptySet()) }
    fun setRadar(v: Boolean) = _state.update { it.copy(showRadar = v) }
    fun setTemps(v: Boolean) = _state.update { it.copy(showTemps = v) }
    fun setAlerts(v: Boolean) = _state.update { it.copy(showAlerts = v) }
}
