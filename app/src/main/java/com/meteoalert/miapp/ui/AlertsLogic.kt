package com.meteoalert.miapp.ui

import com.meteoalert.miapp.data.AlertText
import com.meteoalert.miapp.data.AlertType
import com.meteoalert.miapp.data.AlertsResult
import com.meteoalert.miapp.data.AlertsSnapshot
import com.meteoalert.miapp.data.Communities
import com.meteoalert.miapp.data.Community
import com.meteoalert.miapp.data.FeedError
import com.meteoalert.miapp.data.Provinces
import com.meteoalert.miapp.data.Severity
import com.meteoalert.miapp.data.WeatherAlert
import com.meteoalert.miapp.map.AlertIcons
import com.meteoalert.miapp.map.MapAlert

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

    /** Clave normalizada del tipo (la misma que usa el mapa y los filtros). */
    fun typeKey(t: AlertType): String = AlertIcons.normalize(t.name)

    /** Alertas visibles de una comunidad (sin los tipos ocultos), más graves primero. */
    private fun visible(snap: AlertsSnapshot, id: String, hidden: Set<String>): List<WeatherAlert> =
        AlertText.collapseWaves(snap.alertsFor(id).filter { typeKey(it.type) !in hidden })
            .sortedWith(compareByDescending<WeatherAlert> { it.severity.ordinal }.thenBy { it.startIso })

    /**
     * Filas de la lista de Alertas. Sin [areaId]: solo comunidades con avisos visibles (más grave primero, luego más avisos, luego nombre).
     * Con [areaId]: solo esa comunidad (aunque no tenga avisos, para mostrar el estado vacío).
     */
    fun rows(
        snap: AlertsSnapshot?, hidden: Set<String> = emptySet(), areaId: String? = null,
        communities: List<Community> = Communities.all,
    ): List<CommunityRow> {
        if (snap == null) return emptyList()
        val all = communities.map { CommunityRow(it, visible(snap, it.id, hidden)) }
        if (areaId != null) return all.filter { it.community.id == areaId }
        return all.filter { it.alerts.isNotEmpty() }
            .sortedWith(
                compareByDescending<CommunityRow> { it.maxSeverity?.ordinal ?: -1 }
                    .thenByDescending { it.alerts.size }
                    .thenBy { it.community.name },
            )
    }

    /** Severidad máxima visible por comunidad (sin los tipos ocultos): colorea el relleno del mapa y el selector. */
    fun severityMap(snap: AlertsSnapshot?, hidden: Set<String>, communities: List<Community> = Communities.all): Map<String, Severity?> {
        if (snap == null) return emptyMap()
        return communities.associate { c -> c.id to visible(snap, c.id, hidden).maxByOrNull { it.severity.ordinal }?.severity }
    }

    /** Provincias de una comunidad (solo si tiene varias) con sus avisos visibles; con avisos primero, más graves arriba. */
    fun provinceRows(snap: AlertsSnapshot?, hidden: Set<String>, communityId: String): List<ProvinceRow> =
        Provinces.ofCommunity(communityId).map { p ->
            ProvinceRow(
                p, snap?.byProvince?.get(p.id).orEmpty().filter { typeKey(it.type) !in hidden }
                    .sortedByDescending { it.severity.ordinal },
            )
        }.sortedWith(compareByDescending<ProvinceRow> { it.max?.ordinal ?: -1 }.thenBy { it.province.name })

    /** Alertas por provincia para el mapa (id de grupo «PROV:COM/Provincia»); solo de la comunidad indicada. */
    fun provinceMapAlerts(snap: AlertsSnapshot?, communityId: String?): List<MapAlert> =
        if (snap == null || communityId == null) emptyList()
        else Provinces.ofCommunity(communityId).flatMap { p ->
            snap.byProvince[p.id].orEmpty().map { MapAlert("PROV:" + p.id, it.type.name, it.severity, null, null) }
        }

    /** Alertas para el mapa con tipo, severidad y punto del fenómeno (mar para el oleaje). */
    fun mapAlerts(snap: AlertsSnapshot?): List<MapAlert> =
        snap?.byCommunity.orEmpty().flatMap { (id, l) -> l.map { MapAlert(id, it.type.name, it.severity, it.lat, it.lon) } }

    /**
     * Al abrir una comunidad desde el mapa: si tiene avisos visibles aparece en la lista general (se expande y se desplaza);
     * si no, se filtra por ella para mostrar «Sin avisos en X».
     */
    fun areaForOpen(snap: AlertsSnapshot?, id: String, hidden: Set<String>): String? =
        if (snap != null && visible(snap, id, hidden).isNotEmpty()) null else id

    /** Posición de [id] entre las filas (para desplazar la lista) o -1. */
    fun indexOfRow(rows: List<CommunityRow>, id: String?): Int = rows.indexOfFirst { it.community.id == id }

    /** Un único aviso informativo a la vez: sin conexión > permiso de notificaciones > bienvenida. */
    fun activeNotice(offline: Boolean, notifPrompt: Boolean, welcome: Boolean): NoticeKind? = when {
        offline -> NoticeKind.OFFLINE
        notifPrompt -> NoticeKind.NOTIFS
        welcome -> NoticeKind.WELCOME
        else -> null
    }

    /** Resumen global para la cabecera: nº de avisos, comunidades afectadas y el más grave. */
    fun hero(snap: AlertsSnapshot?, communities: List<Community> = Communities.all): HeroSummary {
        val rows = rows(snap, emptySet(), null, communities)
        val worst = rows.firstOrNull()?.let { it.community to it.alerts.first() }
        return HeroSummary(rows.sumOf { it.alerts.size }, rows.size, worst)
    }


    /** Tipos presentes en el snapshot (claves normalizadas), en el orden de [AlertIcons.all]. */
    fun availableTypes(snap: AlertsSnapshot?): List<AlertIcons.Info> {
        val present = snap?.byCommunity?.values?.flatten()?.map { typeKey(it.type) }?.toSet().orEmpty()
        return AlertIcons.all.filter { it.key in present }
    }

    /** Conmuta la visibilidad de un tipo. */
    fun toggleHidden(hidden: Set<String>, key: String): Set<String> = if (key in hidden) hidden - key else hidden + key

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

enum class NoticeKind { OFFLINE, NOTIFS, WELCOME }

data class HeroSummary(val alertCount: Int, val communityCount: Int, val worst: Pair<Community, WeatherAlert>?)
