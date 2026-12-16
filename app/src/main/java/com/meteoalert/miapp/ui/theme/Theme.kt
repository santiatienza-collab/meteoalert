package com.meteoalert.miapp.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.data.Severity

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9CCBFF), onPrimary = Color(0xFF06233F),
    primaryContainer = Color(0xFF1B3B5F), onPrimaryContainer = Color(0xFFD3E6FF),
    secondary = Color(0xFF7FB8EA), onSecondary = Color(0xFF06233F),
    secondaryContainer = Color(0xFF19324F), onSecondaryContainer = Color(0xFFCFE4FA),
    tertiary = Color(0xFF6FD0D9), background = Color(0xFF08101D), onBackground = Color(0xFFE5ECF6),
    surface = Color(0xFF08101D), onSurface = Color(0xFFE5ECF6), onSurfaceVariant = Color(0xFF9DB0C8),
    surfaceContainerLowest = Color(0xFF050B15), surfaceContainerLow = Color(0xFF0D1727),
    surfaceContainer = Color(0xFF111D31), surfaceContainerHigh = Color(0xFF182841),
    surfaceContainerHighest = Color(0xFF20324F), outline = Color(0xFF6C809C), outlineVariant = Color(0xFF263850),
    error = Color(0xFFFFB4AB), errorContainer = Color(0xFF5C1A1F), onErrorContainer = Color(0xFFFFDAD6),
)
private val LightColorScheme = lightColorScheme(
    primary = Ink, onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E6F7), onPrimaryContainer = Color(0xFF0B2745),
    secondary = Sky, onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1EEF9), onSecondaryContainer = Ink,
    tertiary = Color(0xFF0E7C86), background = Color(0xFFF2F5F9), onBackground = Color(0xFF0E1B2C),
    surface = Color(0xFFF2F5F9), onSurface = Color(0xFF0E1B2C), onSurfaceVariant = Color(0xFF4B5B70),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFE9EEF5),
    surfaceContainerHighest = Color(0xFFDFE6EF), outline = Color(0xFF6F7E93), outlineVariant = Color(0xFFD7DFEA),
    error = Color(0xFFB3261E), errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF5C0A0A),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp),
)

/** Colores de severidad fijos (no dinámicos: el significado amarillo/naranja/rojo no debe cambiar). */
@Composable
fun severityColors(s: Severity): SeverityColors {
    val dark = isSystemInDarkTheme()
    return when (s) {
        Severity.YELLOW -> if (dark) SeverityYellowDark else SeverityYellowLight
        Severity.ORANGE -> if (dark) SeverityOrangeDark else SeverityOrangeLight
        Severity.RED -> if (dark) SeverityRedDark else SeverityRedLight
    }
}

/** Gradiente de la cabecera "hero" (tinta -> cielo). */
@Composable
fun heroBrush(): Brush {
    val dark = isSystemInDarkTheme()
    return Brush.linearGradient(listOf(if (dark) HeroStartDark else HeroStartLight, if (dark) HeroEndDark else HeroEndLight))
}

/** [dynamicColor] desactivado por defecto: la identidad (tinta + cielo) es propia de la app. */
@Composable
fun MeteoalertTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    MaterialTheme(colorScheme = colorScheme, typography = Typography, shapes = AppShapes, content = content)
}
