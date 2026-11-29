package com.android.nafijrahaman.tepantor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TepantorColorScheme = darkColorScheme(
    primary = GoldenHorizon,
    onPrimary = DuskObsidian,
    primaryContainer = TerracottaSun,
    onPrimaryContainer = HorizonSand,
    secondary = EnchantedTeal,
    onSecondary = DuskObsidian,
    secondaryContainer = DuskSurfaceVariant,
    onSecondaryContainer = HorizonSand,
    tertiary = FrontierCyan,
    onTertiary = DuskObsidian,
    background = DuskObsidian,
    onBackground = HorizonSand,
    surface = DuskSurface,
    onSurface = HorizonSand,
    surfaceVariant = DuskSurfaceVariant,
    onSurfaceVariant = HorizonMist,
    outline = MutedOutline,
    error = CrimsonScarf,
    onError = HorizonSand
)

@Composable
fun TepantorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TepantorColorScheme,
        typography = TepantorTypography,
        content = content
    )
}
