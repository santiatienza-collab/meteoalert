package com.meteoalert.miapp.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.AlertsRepository
import com.meteoalert.miapp.data.AlertsResult
import com.meteoalert.miapp.data.AlertsSnapshot
import com.meteoalert.miapp.data.CurrentTemperatures
import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.FileAlertsStore
import com.meteoalert.miapp.data.TempPoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class UiState(
    val data: DataState = DataState.Loading,
    val refreshing: Boolean = false,
    val temps: List<TempPoint> = emptyList(),
    /** Comunidad expandida en la lista de Alertas. */
    val expandedId: String? = null,
    /** Comunidad seleccionada en el mapa (hoja inferior). */
    val mapSelectedId: String? = null,
    /** Comunidad seguida: recibe notificaciones (persistida por la UI). */
    val followedId: String? = null,
    val filter: Set<AlertType> = emptySet(),
    val showRadar: Boolean = true,
    val showTemps: Boolean = true,
    val showAlerts: Boolean = true,
)

class MainViewModel(
    private val loadAlerts: (Boolean) -> AlertsResult = AlertsRepository()::getAlerts,
    private val loadTemps: (Boolean) -> List<TempPoint> = CurrentTemperatures()::fetchTemperatures,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    /** Última captura en caché (disco) para pintar al arrancar sin esperar a la red. */
    private val lastKnown: () -> AlertsSnapshot? = { null },
) : ViewModel() {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            val cached = withContext(io) { runCatching { lastKnown() }.getOrNull() }
            if (cached != null) _state.update { if (it.data is DataState.Loading) it.copy(data = DataState.Success(cached)) else it }
        }
        refresh(force = false)
    }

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
                        ?: DataState.Error(FeedError.Network),
                    temps = temps ?: s.temps,
                )
            }
        }
    }

    fun expand(id: String?) = _state.update { it.copy(expandedId = id) }
    fun mapSelect(id: String?) = _state.update { it.copy(mapSelectedId = id) }
    fun follow(id: String?) = _state.update { it.copy(followedId = id) }
    fun toggleType(t: AlertType) = _state.update { it.copy(filter = AlertsLogic.toggle(it.filter, t)) }
    fun clearFilter() = _state.update { it.copy(filter = emptySet()) }
    fun setRadar(v: Boolean) = _state.update { it.copy(showRadar = v) }
    fun setTemps(v: Boolean) = _state.update { it.copy(showTemps = v) }
    fun setAlerts(v: Boolean) = _state.update { it.copy(showAlerts = v) }

    companion object {
        /** Repositorio con caché en disco (cacheDir/alerts.json) y fuente oficial + calculada. */
        fun factory(context: Context) = viewModelFactory {
            initializer {
                val repo = AlertsRepository(store = FileAlertsStore(File(context.applicationContext.cacheDir, "alerts.json")))
                MainViewModel(repo::getAlerts, CurrentTemperatures()::fetchTemperatures, lastKnown = repo::lastKnown)
            }
        }
    }
}
