package com.meteoalert.miapp.ui

import android.content.SharedPreferences
import com.meteoalert.miapp.ui.theme.AppPalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { DARK, LIGHT, SYSTEM }
enum class TextSize(val scale: Float) { NORMAL(1f), LARGE(1.15f) }

/** Velocidad del radar: ms por fotograma (NORMAL = 700 ms x 1,6). */
enum class RadarSpeed(val frameMs: Long) { NORMAL(1120L), SLOW(1800L) }

/** Preferencias de apariencia y avisos. Por defecto: modo OSCURO, paleta Azul noche, texto normal. */
data class AppSettings(
    val mode: ThemeMode = ThemeMode.DARK,
    val palette: AppPalette = AppPalette.NIGHT_BLUE,
    val textSize: TextSize = TextSize.NORMAL,
    val radar: RadarSpeed = RadarSpeed.NORMAL,
    val notifsEnabled: Boolean = true,
) {
    fun isDark(systemDark: Boolean) = when (mode) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> systemDark }
}

/** Persistencia en SharedPreferences ("ui_prefs", la misma que usa el worker). */
class SettingsStore(private val prefs: SharedPreferences) {
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state

    private inline fun <reified E : Enum<E>> enumOf(key: String, def: E): E {
        val name = prefs.getString(key, null) ?: return def
        return runCatching { enumValueOf<E>(name) }.getOrDefault(def)
    }

    private fun load() = AppSettings(
        enumOf("mode", ThemeMode.DARK), enumOf("palette", AppPalette.NIGHT_BLUE), enumOf("text_size", TextSize.NORMAL),
        enumOf("radar_speed", RadarSpeed.NORMAL), prefs.getBoolean(NOTIFS_KEY, true),
    )

    fun update(f: (AppSettings) -> AppSettings) {
        val s = f(_state.value)
        _state.value = s
        prefs.edit().putString("mode", s.mode.name).putString("palette", s.palette.name).putString("text_size", s.textSize.name)
            .putString("radar_speed", s.radar.name).putBoolean(NOTIFS_KEY, s.notifsEnabled).apply()
    }

    companion object {
        const val NOTIFS_KEY = "notifs_enabled"
    }
}
