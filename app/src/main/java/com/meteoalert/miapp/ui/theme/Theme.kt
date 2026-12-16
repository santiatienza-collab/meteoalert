package com.meteoalert.miapp.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.data.Severity

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp),
)

/** Modo oscuro efectivo (puede diferir del sistema por la preferencia del usuario). */
val LocalDarkTheme = staticCompositionLocalOf { true }
val LocalHeroColors = staticCompositionLocalOf { HeroColors(HeroStartDark, HeroEndDark) }

/** Colores de severidad fijos (no dinámicos: el significado amarillo/naranja/rojo no debe cambiar). */
@Composable
fun severityColors(s: Severity): SeverityColors {
    val dark = LocalDarkTheme.current
    return when (s) {
        Severity.YELLOW -> if (dark) SeverityYellowDark else SeverityYellowLight
        Severity.ORANGE -> if (dark) SeverityOrangeDark else SeverityOrangeLight
        Severity.RED -> if (dark) SeverityRedDark else SeverityRedLight
    }
}

/** Gradiente de la cabecera "hero" de la paleta activa. */
@Composable
fun heroBrush(): Brush = LocalHeroColors.current.let { Brush.linearGradient(listOf(it.start, it.end)) }

/** Tema de la app: modo (claro/oscuro), paleta y multiplicador del tamaño de texto. */
@Composable
fun MeteoalertTheme(
    darkTheme: Boolean = true,
    palette: AppPalette = AppPalette.NIGHT_BLUE,
    fontScaleMultiplier: Float = 1f,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme, LocalHeroColors provides heroFor(palette, darkTheme),
        LocalDensity provides Density(density.density, density.fontScale * fontScaleMultiplier),
    ) {
        MaterialTheme(colorScheme = schemeFor(palette, darkTheme), typography = Typography, shapes = AppShapes, content = content)
    }
}
