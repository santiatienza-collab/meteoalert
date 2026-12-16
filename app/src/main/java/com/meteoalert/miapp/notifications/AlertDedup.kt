package com.meteoalert.miapp.notifications

import com.meteoalert.miapp.data.Severity

/** Decide qué alertas son nuevas o han empeorado. Lógica pura. */
class AlertDedup(initial: Map<String, Severity> = emptyMap()) {
    private val seen = initial.toMutableMap()

    /** true si debe notificarse (no vista, o severidad mayor que la notificada). */
    fun shouldNotify(key: String, severity: Severity): Boolean {
        val prev = seen[key]
        if (prev != null && prev.ordinal >= severity.ordinal) return false
        seen[key] = severity
        return true
    }

    /** Olvida alertas que ya no están activas, para poder re-avisar si vuelven. */
    fun retainOnly(activeKeys: Set<String>) {
        seen.keys.retainAll(activeKeys)
    }
}
