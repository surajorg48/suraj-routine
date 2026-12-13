package com.suraj.routine.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalAccentColor = compositionLocalOf { OgLime }

fun accentColorFromChoice(choice: String): Color = when (choice) {
    "orange" -> OgOrange
    "blue" -> OgBlue
    "green" -> OgGreen
    "red" -> OgRed
    else -> OgLime
}

@Composable
fun SurajRoutineTheme(
    accentChoice: String = "lime",
    content: @Composable () -> Unit
) {
    val activeAccent = accentColorFromChoice(accentChoice)
    val scheme = darkColorScheme(
        primary = activeAccent,
        onPrimary = Color.Black,
        primaryContainer = activeAccent.copy(alpha = 0.16f),
        onPrimaryContainer = activeAccent,
        secondary = OgOrange,
        onSecondary = Color.Black,
        secondaryContainer = OgSurface2,
        onSecondaryContainer = OgLabel,
        tertiary = OgBlue,
        onTertiary = Color.Black,
        tertiaryContainer = OgBlueSoft,
        onTertiaryContainer = OgBlue,
        background = OgBgBlack,
        onBackground = OgLabel,
        surface = OgSurface,
        onSurface = OgLabel,
        surfaceVariant = OgSurface2,
        onSurfaceVariant = OgLabelDim60,
        surfaceContainerLowest = OgBgBlack,
        surfaceContainerLow = OgBgElevated,
        surfaceContainer = OgSurface,
        surfaceContainerHigh = OgSurface2,
        surfaceContainerHighest = OgSurface3,
        outline = OgRaisedLine,
        outlineVariant = OgHairline,
        error = OgRed,
        onError = Color.Black,
        errorContainer = OgRedSoft,
        onErrorContainer = OgRed
    )

    CompositionLocalProvider(LocalAccentColor provides activeAccent) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ExpressiveTypography,
            shapes = ExpressiveShapes,
            content = content
        )
    }
}
