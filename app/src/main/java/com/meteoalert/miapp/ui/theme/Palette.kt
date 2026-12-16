package com.meteoalert.miapp.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.meteoalert.miapp.R

/** Paletas de la app. [swatch] = muestra en el selector de Opciones. */
enum class AppPalette(val labelRes: Int, val swatch: Color) {
    NIGHT_BLUE(R.string.palette_night_blue, Color(0xFF1F5A93)),
    GRAPHITE(R.string.palette_graphite, Color(0xFF4B5563)),
    SEA_GREEN(R.string.palette_sea_green, Color(0xFF1E8A74)),
    SAND(R.string.palette_sand, Color(0xFFB07A3A)),
}

/** Degradado de las cabeceras (inicio, fin). */
data class HeroColors(val start: Color, val end: Color)

private fun c(v: Long) = Color(v)

private val NightBlueDark = darkColorScheme(
    primary = c(0xFF9CCBFF), onPrimary = c(0xFF06233F), primaryContainer = c(0xFF1B3B5F), onPrimaryContainer = c(0xFFD3E6FF),
    secondary = c(0xFF7FB8EA), onSecondary = c(0xFF06233F), secondaryContainer = c(0xFF19324F), onSecondaryContainer = c(0xFFCFE4FA),
    tertiary = c(0xFF6FD0D9), background = c(0xFF08101D), onBackground = c(0xFFE5ECF6),
    surface = c(0xFF08101D), onSurface = c(0xFFE5ECF6), onSurfaceVariant = c(0xFF9DB0C8),
    surfaceContainerLowest = c(0xFF050B15), surfaceContainerLow = c(0xFF0D1727), surfaceContainer = c(0xFF111D31),
    surfaceContainerHigh = c(0xFF182841), surfaceContainerHighest = c(0xFF20324F), outline = c(0xFF6C809C), outlineVariant = c(0xFF263850),
    error = c(0xFFFFB4AB), errorContainer = c(0xFF5C1A1F), onErrorContainer = c(0xFFFFDAD6),
)
private val NightBlueLight = lightColorScheme(
    primary = Ink, onPrimary = Color.White, primaryContainer = c(0xFFD6E6F7), onPrimaryContainer = c(0xFF0B2745),
    secondary = Sky, onSecondary = Color.White, secondaryContainer = c(0xFFE1EEF9), onSecondaryContainer = Ink,
    tertiary = c(0xFF0E7C86), background = c(0xFFF2F5F9), onBackground = c(0xFF0E1B2C),
    surface = c(0xFFF2F5F9), onSurface = c(0xFF0E1B2C), onSurfaceVariant = c(0xFF4B5B70),
    surfaceContainerLowest = Color.White, surfaceContainerLow = c(0xFFF8FAFC), surfaceContainer = Color.White,
    surfaceContainerHigh = c(0xFFE9EEF5), surfaceContainerHighest = c(0xFFDFE6EF), outline = c(0xFF6F7E93), outlineVariant = c(0xFFD7DFEA),
    error = c(0xFFB3261E), errorContainer = c(0xFFFFDAD6), onErrorContainer = c(0xFF5C0A0A),
)

private fun lightScheme(
    p: Long, pc: Long, opc: Long, s: Long, sc: Long, t: Long, bg: Long, onBg: Long, osv: Long, low: Long, high: Long, highest: Long, o: Long, ov: Long,
) = lightColorScheme(
    primary = c(p), onPrimary = Color.White, primaryContainer = c(pc), onPrimaryContainer = c(opc),
    secondary = c(s), onSecondary = Color.White, secondaryContainer = c(sc), onSecondaryContainer = c(p), tertiary = c(t),
    background = c(bg), onBackground = c(onBg), surface = c(bg), onSurface = c(onBg), onSurfaceVariant = c(osv),
    surfaceContainerLowest = Color.White, surfaceContainerLow = c(low), surfaceContainer = Color.White,
    surfaceContainerHigh = c(high), surfaceContainerHighest = c(highest), outline = c(o), outlineVariant = c(ov),
    error = c(0xFFB3261E), errorContainer = c(0xFFFFDAD6), onErrorContainer = c(0xFF5C0A0A),
)

private fun darkScheme(
    p: Long, onP: Long, pc: Long, opc: Long, s: Long, sc: Long, t: Long, bg: Long, onBg: Long, osv: Long,
    lowest: Long, low: Long, cont: Long, high: Long, highest: Long, o: Long, ov: Long,
) = darkColorScheme(
    primary = c(p), onPrimary = c(onP), primaryContainer = c(pc), onPrimaryContainer = c(opc),
    secondary = c(s), onSecondary = c(onP), secondaryContainer = c(sc), onSecondaryContainer = c(opc), tertiary = c(t),
    background = c(bg), onBackground = c(onBg), surface = c(bg), onSurface = c(onBg), onSurfaceVariant = c(osv),
    surfaceContainerLowest = c(lowest), surfaceContainerLow = c(low), surfaceContainer = c(cont),
    surfaceContainerHigh = c(high), surfaceContainerHighest = c(highest), outline = c(o), outlineVariant = c(ov),
    error = c(0xFFFFB4AB), errorContainer = c(0xFF5C1A1F), onErrorContainer = c(0xFFFFDAD6),
)

fun schemeFor(p: AppPalette, dark: Boolean): ColorScheme = when (p) {
    AppPalette.NIGHT_BLUE -> if (dark) NightBlueDark else NightBlueLight
    AppPalette.GRAPHITE -> if (dark) darkScheme(
        0xFFC9D1DC, 0xFF1B2028, 0xFF2D343E, 0xFFE1E6ED, 0xFFA5B0BE, 0xFF262C35, 0xFF6FD0D9, 0xFF0F1115, 0xFFE6E8EC, 0xFFA3ABB7,
        0xFF0A0B0E, 0xFF14171C, 0xFF1A1E24, 0xFF232830, 0xFF2C323B, 0xFF757E8B, 0xFF2A3038,
    ) else lightScheme(
        0xFF2F3640, 0xFFE1E4E9, 0xFF1B1F25, 0xFF5A6472, 0xFFE9ECF0, 0xFF0E7C86, 0xFFF4F5F7, 0xFF15181D, 0xFF4F5864,
        0xFFFAFAFB, 0xFFEBEDF0, 0xFFE1E4E9, 0xFF737C88, 0xFFDADDE2,
    )
    AppPalette.SEA_GREEN -> if (dark) darkScheme(
        0xFF8FD8C4, 0xFF00382E, 0xFF164A40, 0xFFCFF2E8, 0xFF74BBA8, 0xFF153A33, 0xFF7CCBE3, 0xFF07130F, 0xFFE2EFEB, 0xFF9AB3AB,
        0xFF040C09, 0xFF0B1B16, 0xFF10241E, 0xFF173129, 0xFF1E3D34, 0xFF688278, 0xFF1F3A32,
    ) else lightScheme(
        0xFF0B5D4F, 0xFFD2EEE6, 0xFF05302A, 0xFF2E8B78, 0xFFDDF1EB, 0xFF1B6E8C, 0xFFF1F7F5, 0xFF0D1F1B, 0xFF486059,
        0xFFF7FBFA, 0xFFE6EFEC, 0xFFDAE6E2, 0xFF6B8079, 0xFFD3E1DC,
    )
    AppPalette.SAND -> if (dark) darkScheme(
        0xFFE6BE84, 0xFF3F2705, 0xFF4E3510, 0xFFF8E3C4, 0xFFD1A870, 0xFF3A2A12, 0xFF7FCBCF, 0xFF14100A, 0xFFF0E8DC, 0xFFB5A794,
        0xFF0D0A06, 0xFF1B160E, 0xFF221C13, 0xFF2D251A, 0xFF382F21, 0xFF8C7D68, 0xFF3A3123,
    ) else lightScheme(
        0xFF7A4B12, 0xFFF3E1C8, 0xFF3B2305, 0xFF9A6A2B, 0xFFF6EAD8, 0xFF2F6F73, 0xFFF8F3EA, 0xFF231A0E, 0xFF65584A,
        0xFFFCF9F3, 0xFFF0E8DA, 0xFFE8DECB, 0xFF8A7B68, 0xFFE3D9C7,
    )
}

fun heroFor(p: AppPalette, dark: Boolean): HeroColors = when (p) {
    AppPalette.NIGHT_BLUE -> if (dark) HeroColors(HeroStartDark, HeroEndDark) else HeroColors(HeroStartLight, HeroEndLight)
    AppPalette.GRAPHITE -> if (dark) HeroColors(c(0xFF1A1E24), c(0xFF3A424D)) else HeroColors(c(0xFF2B323C), c(0xFF59636F))
    AppPalette.SEA_GREEN -> if (dark) HeroColors(c(0xFF0A2F29), c(0xFF17695A)) else HeroColors(c(0xFF0A4A40), c(0xFF2E8B78))
    AppPalette.SAND -> if (dark) HeroColors(c(0xFF3B2A12), c(0xFF7D5420)) else HeroColors(c(0xFF7A4B12), c(0xFFA06A2A))
}
