package com.meteoalert.miapp.ui

import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.AlertsResult
import com.meteoalert.miapp.data.AlertsSnapshot
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.Community
import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert

/** Estado de carga de las alertas. [Success.offlineError] != null = datos en caché por fallo de red. */
sealed interface DataState {
    data object Loading : DataState
    data class Success(val snapshot: AlertsSnapshot, val offlineError: FeedError? = null) : DataState
    data class Error(val error: FeedError) : DataState
}

data class CommunityRow(val community: Community, val alerts: List<WeatherAlert>) {
    val maxSeverity: Severity? get() = alerts.maxByOrNull { it.severity.ordinal }?.severity
}

/** Lógica pura (testeable) de la UI. */
object AlertsLogic {
    fun toDataState(r: AlertsResult): DataState = when (r) {
        is AlertsResult.Success -> DataState.Success(r.data)
        is AlertsResult.Error ->
            if (r.cached != null) DataState.Success(r.cached, r.error) else DataState.Error(r.error)
    }

    /**
     * Filas por comunidad: más grave primero, luego más alertas, luego nombre.
     * Con filtro no vacío solo quedan alertas de esos tipos y se omiten comunidades sin ellas.
     */
    fun rows(
        snap: AlertsSnapshot?, filter: Set<AlertType>,
        communities: List<Community> = Communities.all,
    ): List<CommunityRow> {
        if (snap == null) return emptyList()
        return communities.map { c ->
            val list = snap.alertsFor(c.id)
                .filter { filter.isEmpty() || it.type in filter }
                .sortedWith(compareByDescending<WeatherAlert> { it.severity.ordinal }.thenBy { it.startIso })
            CommunityRow(c, list)
        }
            .filter { filter.isEmpty() || it.alerts.isNotEmpty() }
            .sortedWith(
                compareByDescending<CommunityRow> { it.maxSeverity?.ordinal ?: -1 }
                    .thenByDescending { it.alerts.size }
                    .thenBy { it.community.name },
            )
    }


    /** Resumen global para la cabecera: nº de avisos, comunidades afectadas y el más grave. */
    fun hero(snap: AlertsSnapshot?, communities: List<Community> = Communities.all): HeroSummary {
        val rows = rows(snap, emptySet(), communities).filter { it.alerts.isNotEmpty() }
        val worst = rows.firstOrNull()?.let { it.community to it.alerts.first() }
        return HeroSummary(rows.sumOf { it.alerts.size }, rows.size, worst)
    }
    /** Tipos presentes en el snapshot, en orden del enum. */
    fun availableTypes(snap: AlertsSnapshot?): List<AlertType> {
        val present = snap?.byCommunity?.values?.flatten()?.map { it.type }?.toSet().orEmpty()
        return AlertType.entries.filter { it in present }
    }

    fun toggle(filter: Set<AlertType>, t: AlertType): Set<AlertType> = if (t in filter) filter - t else filter + t

    /** Alertas que merecen notificación (naranja o roja). */
    fun notifiable(alerts: List<WeatherAlert>): List<WeatherAlert> =
        alerts.filter { it.severity.ordinal >= Severity.ORANGE.ordinal }

    fun alertKey(communityId: String, type: AlertType) = "$communityId:${type.name}"
    fun communityOfKey(key: String): String = key.substringBefore(':')

    fun ageMinutes(nowMs: Long, fetchedMs: Long): Long = maxOf(0L, (nowMs - fetchedMs) / 60_000L)

    fun ageLabel(minutes: Long): String = when {
        minutes < 1 -> "actualizado ahora"
        minutes < 60 -> "actualizado hace $minutes min"
        else -> "actualizado hace ${minutes / 60} h"
    }

    /** "2026-12-16T14:00" -> "16/12 14:00". */
    fun formatIso(iso: String): String {
        val (d, t) = iso.split('T').let { it.getOrElse(0) { "" } to it.getOrElse(1) { "" } }
        val p = d.split('-')
        if (p.size != 3) return iso
        return "${p[2]}/${p[1]} ${t.take(5)}".trim()
    }

    fun formatRange(a: WeatherAlert): String =
        if (a.startIso == a.endIso) formatIso(a.startIso) else "${formatIso(a.startIso)} – ${formatIso(a.endIso)}"
}

data class HeroSummary(val alertCount: Int, val communityCount: Int, val worst: Pair<Community, WeatherAlert>?)
