package com.carlog.garage.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light Telemetry Palette
private val CobaltPrimaryLight = Color(0xFF1D4ED8)
private val OnCobaltLight = Color(0xFFFFFFFF)
private val CobaltContainerLight = Color(0xFFDBEAFE)
private val OnCobaltContainerLight = Color(0xFF0F2B6B)

private val SlateSecondaryLight = Color(0xFF334155)
private val OnSlateSecondaryLight = Color(0xFFFFFFFF)
private val SlateContainerLight = Color(0xFFE2E8F0)
private val OnSlateContainerLight = Color(0xFF0F172A)

private val AmberTertiaryLight = Color(0xFFB45309)
private val OnAmberTertiaryLight = Color(0xFFFFFFFF)
private val AmberContainerLight = Color(0xFFFEF3C7)
private val OnAmberContainerLight = Color(0xFF78350F)

private val CrimsonErrorLight = Color(0xFFDC2626)
private val OnCrimsonLight = Color(0xFFFFFFFF)
private val CrimsonContainerLight = Color(0xFFFEE2E2)
private val OnCrimsonContainerLight = Color(0xFF7F1D1D)

private val LightBackground = Color(0xFFF4F6FA)
private val LightSurface = Color(0xFFFFFFFF)
private val LightSurfaceVariant = Color(0xFFE8EDF5)
private val LightOnSurface = Color(0xFF0F172A)
private val LightOnSurfaceVariant = Color(0xFF475569)
private val LightOutline = Color(0xFFCBD5E1)
private val LightOutlineVariant = Color(0xFFE2E8F0)

// Dark Cockpit Telemetry Palette
private val CobaltPrimaryDark = Color(0xFF60A5FA)
private val OnCobaltDark = Color(0xFF082047)
private val CobaltContainerDark = Color(0xFF172D54)
private val OnCobaltContainerDark = Color(0xFFDBEAFE)

private val SlateSecondaryDark = Color(0xFF94A3B8)
private val OnSlateSecondaryDark = Color(0xFF0F172A)
private val SlateContainerDark = Color(0xFF1E293B)
private val OnSlateContainerDark = Color(0xFFE2E8F0)

private val AmberTertiaryDark = Color(0xFFF59E0B)
private val OnAmberTertiaryDark = Color(0xFF2E1600)
private val AmberContainerDark = Color(0xFF3D2808)
private val OnAmberContainerDark = Color(0xFFFDE68A)

private val CrimsonErrorDark = Color(0xFFF87171)
private val OnCrimsonDark = Color(0xFF450A0A)
private val CrimsonContainerDark = Color(0xFF45161B)
private val OnCrimsonContainerDark = Color(0xFFFECACA)

private val DarkBackground = Color(0xFF0B0F17)
private val DarkSurface = Color(0xFF131A26)
private val DarkSurfaceVariant = Color(0xFF1C2536)
private val DarkOnSurface = Color(0xFFF1F5F9)
private val DarkOnSurfaceVariant = Color(0xFF94A3B8)
private val DarkOutline = Color(0xFF334155)
private val DarkOutlineVariant = Color(0xFF222E42)

val CarLogLightColorScheme = lightColorScheme(
    primary = CobaltPrimaryLight,
    onPrimary = OnCobaltLight,
    primaryContainer = CobaltContainerLight,
    onPrimaryContainer = OnCobaltContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = OnSlateSecondaryLight,
    secondaryContainer = SlateContainerLight,
    onSecondaryContainer = OnSlateContainerLight,
    tertiary = AmberTertiaryLight,
    onTertiary = OnAmberTertiaryLight,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = OnAmberContainerLight,
    error = CrimsonErrorLight,
    onError = OnCrimsonLight,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = OnCrimsonContainerLight,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF1F5F9),
    surfaceContainerHighest = Color(0xFFE2E8F0)
)

val CarLogDarkColorScheme = darkColorScheme(
    primary = CobaltPrimaryDark,
    onPrimary = OnCobaltDark,
    primaryContainer = CobaltContainerDark,
    onPrimaryContainer = OnCobaltContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = OnSlateSecondaryDark,
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = OnSlateContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = OnAmberTertiaryDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    error = CrimsonErrorDark,
    onError = OnCrimsonDark,
    errorContainer = CrimsonContainerDark,
    onErrorContainer = OnCrimsonContainerDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    surfaceContainerLowest = Color(0xFF080C12),
    surfaceContainerLow = Color(0xFF101622),
    surfaceContainer = Color(0xFF141C2B),
    surfaceContainerHigh = Color(0xFF1B2538),
    surfaceContainerHighest = Color(0xFF243149)
)

@Immutable
data class TelemetryExtendedColors(
    val fuelAccent: Color,
    val fuelContainer: Color,
    val onFuelContainer: Color,
    val positiveAccent: Color,
    val positiveContainer: Color,
    val onPositiveContainer: Color,
    val warningAccent: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val chartGridLine: Color,
    val categoryPalette: List<Color>
)

val LightTelemetryExtendedColors = TelemetryExtendedColors(
    fuelAccent = Color(0xFFD97706),
    fuelContainer = Color(0xFFFEF3C7),
    onFuelContainer = Color(0xFF78350F),
    positiveAccent = Color(0xFF059669),
    positiveContainer = Color(0xFFD1FAE5),
    onPositiveContainer = Color(0xFF065F46),
    warningAccent = Color(0xFFD97706),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF92400E),
    heroGradientStart = Color(0xFF0F1E3A),
    heroGradientEnd = Color(0xFF1D4ED8),
    chartGridLine = Color(0xFFE2E8F0),
    categoryPalette = listOf(
        Color(0xFF1D4ED8),
        Color(0xFFD97706),
        Color(0xFF059669),
        Color(0xFF7C3AED),
        Color(0xFF0891B2),
        Color(0xFFDB2777),
        Color(0xFF475569)
    )
)

val DarkTelemetryExtendedColors = TelemetryExtendedColors(
    fuelAccent = Color(0xFFF59E0B),
    fuelContainer = Color(0xFF3A2708),
    onFuelContainer = Color(0xFFFDE68A),
    positiveAccent = Color(0xFF34D399),
    positiveContainer = Color(0xFF0B3529),
    onPositiveContainer = Color(0xFFA7F3D0),
    warningAccent = Color(0xFFFBBF24),
    warningContainer = Color(0xFF3A280A),
    onWarningContainer = Color(0xFFFDE68A),
    heroGradientStart = Color(0xFF13223F),
    heroGradientEnd = Color(0xFF1E3A8A),
    chartGridLine = Color(0xFF243149),
    categoryPalette = listOf(
        Color(0xFF60A5FA),
        Color(0xFFF59E0B),
        Color(0xFF34D399),
        Color(0xFFA78BFA),
        Color(0xFF22D3EE),
        Color(0xFFF472B6),
        Color(0xFF94A3B8)
    )
)

val LocalTelemetryColors = staticCompositionLocalOf { LightTelemetryExtendedColors }
