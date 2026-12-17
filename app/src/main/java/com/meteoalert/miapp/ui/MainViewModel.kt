package com.meteoalert.miapp.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.meteoalert.miapp.data.AlertsRepository
import com.meteoalert.miapp.data.AlertsResult
import com.meteoalert.miapp.data.AlertsSnapshot
import com.meteoalert.miapp.data.CurrentTemperatures
import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.FileAlertsStore
import com.meteoalert.miapp.data.PrecipForecast
import com.meteoalert.miapp.data.PrecipForecastFeed
import com.meteoalert.miapp.map.ForecastCell
import com.meteoalert.miapp.map.ForecastGrid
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
    /** Previsión de lluvia (+1..+3 h) para la barra de tiempo de 5 h; null si no está disponible. */
    val forecast: ForecastGrid? = null,
    /** Comunidad seleccionada: UNA sola fuente de verdad. Mapa = encuadrada + hoja resumen; Alertas = tarjeta expandida. */
    val selectedId: String? = null,
    /** Filtro de comunidad de la lista de Alertas (null = toda España). */
    val areaId: String? = null,
    /** Peticion de desplazar la lista de Alertas hasta la comunidad seleccionada (contador, se consume al hacerlo). */
    val scrollPending: Boolean = false,
    /** Comunidad seguida: recibe notificaciones (persistida por la UI). */
    val followedId: String? = null,
    /** Tipos de aviso ocultos (claves normalizadas): compartido por el filtro de Alertas y la hoja de capas del mapa. */
    val hiddenTypes: Set<String> = emptySet(),
    val showRadar: Boolean = true,
    val showTemps: Boolean = true,
    val showAlerts: Boolean = true,
)

class MainViewModel(
    private val loadAlerts: (Boolean) -> AlertsResult = AlertsRepository(budget = { com.meteoalert.miapp.data.RequestBudget.shared })::getAlerts,
    private val loadTemps: (Boolean) -> List<TempPoint> = CurrentTemperatures()::fetchTemperatures,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val loadForecast: (Boolean) -> PrecipForecast? = PrecipForecastFeed()::fetch,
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
            val forecast: ForecastGrid? = null
            _state.update { s ->
                s.copy(
                    refreshing = false,
                    data = alerts?.let(AlertsLogic::toDataState) ?: s.data.takeIf { it is DataState.Success }
                        ?: DataState.Error(FeedError.Network),
                    temps = temps ?: s.temps,
                    forecast = forecast ?: s.forecast,
                )
            }
        }
    }

    /** Selecciona (o deselecciona) la comunidad; el mapa la encuadra y Alertas la expande. */
    fun select(id: String?) = _state.update { it.copy(selectedId = id) }

    /** Selector de comunidad de Alertas: filtra la lista y selecciona. Null = toda España (la seleccion se conserva). */
    fun setArea(id: String?) = _state.update { it.copy(areaId = id, selectedId = id ?: it.selectedId) }

    /** «Ver avisos» desde el mapa / notificacion: selecciona y pide desplazar la lista hasta la comunidad. */
    fun openInAlerts(id: String) = _state.update { s ->
        val snap = (s.data as? DataState.Success)?.snapshot
        s.copy(selectedId = id, areaId = AlertsLogic.areaForOpen(snap, id, s.hiddenTypes), scrollPending = true)
    }

    fun scrollConsumed() = _state.update { it.copy(scrollPending = false) }

    fun setHiddenTypes(h: Set<String>) = _state.update { it.copy(hiddenTypes = h) }
    fun follow(id: String?) = _state.update { it.copy(followedId = id) }
    fun clearFilters() = _state.update { it.copy(hiddenTypes = emptySet(), areaId = null) }
    fun setRadar(v: Boolean) = _state.update { it.copy(showRadar = v) }
    fun setTemps(v: Boolean) = _state.update { it.copy(showTemps = v) }
    fun setAlerts(v: Boolean) = _state.update { it.copy(showAlerts = v) }

    companion object {
        /** Repositorio con caché en disco (cacheDir/alerts.json) y fuente oficial + calculada. */
        fun factory(context: Context) = viewModelFactory {
            initializer {
                val repo = AlertsRepository(store = FileAlertsStore(File(context.applicationContext.cacheDir, "alerts.json")), budget = { com.meteoalert.miapp.data.RequestBudget.shared })
                MainViewModel(repo::getAlerts, CurrentTemperatures()::fetchTemperatures, lastKnown = repo::lastKnown)
            }
        }
    }
}

/** Adapta la previsión de data/ a la capa del mapa (map/ no depende de data/). */
internal fun PrecipForecast.toGrid() = ForecastGrid(baseTimeMs, stepDeg, cells.map { ForecastCell(it.lat, it.lon, it.mm) })
