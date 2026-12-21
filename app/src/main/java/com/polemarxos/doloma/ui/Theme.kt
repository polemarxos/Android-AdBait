package com.polemarxos.doloma.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.polemarxos.doloma.data.ThemeMode

private val Light = lightColorScheme(
    primary = Color(0xFF9A4F00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC2),
    onPrimaryContainer = Color(0xFF311400),
    secondary = Color(0xFF6F5B4C),
    secondaryContainer = Color(0xFFFADDC9),
    onSecondaryContainer = Color(0xFF27180D),
    tertiary = Color(0xFF55642F),
    error = Color(0xFFC0262D),
    background = Color(0xFFFFF8F5),
    surface = Color(0xFFFFF8F5),
    surfaceContainer = Color(0xFFF7ECE5),
    surfaceContainerHigh = Color(0xFFF1E6DF),
    surfaceContainerLow = Color(0xFFFDF2EB),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFFB77C),
    onPrimary = Color(0xFF502400),
    primaryContainer = Color(0xFF713700),
    onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = Color(0xFFDDC1AE),
    secondaryContainer = Color(0xFF56443A),
    onSecondaryContainer = Color(0xFFFADDC9),
    tertiary = Color(0xFFBDCE8E),
    error = Color(0xFFFFB3AE),
    background = Color(0xFF16131C),
    surface = Color(0xFF16131C),
    surfaceContainer = Color(0xFF221E29),
    surfaceContainerHigh = Color(0xFF2C2834),
    surfaceContainerLow = Color(0xFF1C1823),
)

/** Colours that mean the same in light and dark: green = blocked, red = got through. */
val Good = Color(0xFF2E9D5B)
val Bad = Color(0xFFE5383B)
val Amber = Color(0xFFFFB020)

@Composable
fun DolomaTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
