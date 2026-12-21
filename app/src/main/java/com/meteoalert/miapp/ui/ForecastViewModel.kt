package com.meteoalert.miapp.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.ForecastRepository
import com.meteoalert.miapp.data.ForecastResult
import com.meteoalert.miapp.data.ForecastSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.TimeZone

data class ForecastUiState(
    val snapshot: ForecastSnapshot? = null,
    val loading: Boolean = false,
    /** Error de la última carga (si hay [snapshot], son los últimos datos guardados). */
    val error: FeedError? = null,
)

class ForecastViewModel(private val repo: ForecastRepository) : ViewModel() {
    private val _state = MutableStateFlow(ForecastUiState())
    val state: StateFlow<ForecastUiState> = _state

    /** Una sola petición como máximo (el repositorio aplica TTL de 30 min y separación entre forzados). */
    fun refresh(force: Boolean = false) {
        if (_state.value.loading) return
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { repo.get(force) }
            _state.update {
                when (r) {
                    is ForecastResult.Success -> ForecastUiState(r.data, false, null)
                    is ForecastResult.Error -> ForecastUiState(r.cached ?: it.snapshot, false, r.error)
                }
            }
        }
    }

    companion object {
        fun factory(context: Context) = viewModelFactory {
            initializer { ForecastViewModel(ForecastRepository(communities = com.meteoalert.miapp.data.ForecastPoints.all, file = File(context.applicationContext.cacheDir, "forecast7d.json"), budget = { com.meteoalert.miapp.data.RequestBudget.shared })) }
        }
    }
}

/** Lógica pura de la pestaña Previsión (testeable). */
object ForecastLogic {
    private val names = arrayOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")

    /** «Hoy», «Mañ.», «Mié 19». */
    fun dayLabel(date: String, index: Int): String = when (index) {
        0 -> "Hoy"
        1 -> "Mañ."
        else -> {
            val c = Calendar.getInstance().apply { clear(); set(date.substring(0, 4).toInt(), date.substring(5, 7).toInt() - 1, date.substring(8, 10).toInt()) }
            "${names[c.get(Calendar.DAY_OF_WEEK) - 1]} ${date.substring(8, 10).toInt()}"
        }
    }

    fun madridHour(nowMs: Long = System.currentTimeMillis()): Int =
        Calendar.getInstance(TimeZone.getTimeZone("Europe/Madrid")).apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)

    fun deg(v: Double) = if (v.isNaN()) "–" else "${Math.round(v)}°"
}
