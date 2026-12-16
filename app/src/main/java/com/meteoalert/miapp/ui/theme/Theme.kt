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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.meteoalert.miapp.data.Severity

private val DarkColorScheme = darkColorScheme(primary = BluePrimaryDark, secondary = Color(0xFF9FCAFF), tertiary = Color(0xFF80D8E8))
private val LightColorScheme = lightColorScheme(primary = BluePrimaryLight, secondary = Color(0xFF3F6086), tertiary = Color(0xFF006874))

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp),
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

@Composable
fun MeteoalertTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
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
