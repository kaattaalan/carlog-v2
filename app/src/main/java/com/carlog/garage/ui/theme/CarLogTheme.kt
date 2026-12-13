package com.carlog.garage.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

private val CarLogShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CarLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CarLogDarkColorScheme else CarLogLightColorScheme
    val extendedColors = if (darkTheme) DarkTelemetryExtendedColors else LightTelemetryExtendedColors

    CompositionLocalProvider(LocalTelemetryColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CarLogTypography,
            shapes = CarLogShapes,
            content = content
        )
    }
}

object CarLogThemeExtras {
    val colors: TelemetryExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTelemetryColors.current
}
