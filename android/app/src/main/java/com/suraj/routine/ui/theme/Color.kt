package com.suraj.routine.ui.theme

import androidx.compose.ui.graphics.Color

// openGym Neutral Surface Ramp (Pure Black AMOLED -> Charcoal Cards -> Tonal Stepper Inputs)
val OgBgBlack = Color(0xFF000000)
val OgBgElevated = Color(0xFF0E0E10)
val OgSurface = Color(0xFF1C1C1E)
val OgSurface2 = Color(0xFF2C2C2E)
val OgSurface3 = Color(0xFF3A3A3C)
val OgRaisedLine = Color(0x17FFFFFF)
val OgHairline = Color(0x57545458)

// openGym Accent & iOS Dark System Palette
val OgLime = Color(0xFFA3E635)
val OgLimeSoft = Color(0x28A3E635)
val OgLimeDim = Color(0xFF24330D)
val OgGreen = Color(0xFF30D158)
val OgGreenSoft = Color(0x2630D158)
val OgOrange = Color(0xFFFF9F0A)
val OgOrangeSoft = Color(0x26FF9F0A)
val OgRed = Color(0xFFFF453A)
val OgRedSoft = Color(0x26FF453A)
val OgBlue = Color(0xFF0A84FF)
val OgBlueSoft = Color(0x260A84FF)
val OgYellow = Color(0xFFFFD60A)
val OgPurple = Color(0xFFBF5AF2)

// Text Colors
val OgLabel = Color(0xFFFFFFFF)
val OgLabelDim60 = Color(0x99EBEBF5)
val OgLabelDim32 = Color(0x52EBEBF5)

// Compatibility aliases mapped cleanly to openGym palette
val SurfaceLowest = OgBgBlack
val SurfaceLow = OgBgElevated
val SurfaceDefault = OgSurface
val SurfaceHigh = OgSurface2
val SurfaceHighest = OgSurface3

val DarkBackground = OgBgBlack
val DarkSurface = OgSurface
val DarkSurfaceElevated = OgSurface2
val DarkSurfaceHighlight = OgSurface3

val BrandPrimary = OgLime
val BrandPrimaryLight = OgLime
val BrandPrimaryDark = Color(0xFF65A30D)
val PrimaryContainerDark = OgLimeSoft
val OnPrimaryContainerDark = OgLime

val SecondaryContainerDark = OgSurface2
val OnSecondaryContainerDark = OgLabel
val AccentBlue = OgBlue
val TertiaryContainerDark = OgBlueSoft
val OnTertiaryContainerDark = OgBlue

val TextPrimary = OgLabel
val TextSecondary = OgLabelDim60
val TextTertiary = OgLabelDim32

val BorderHairline = OgHairline
val BorderHairlineHover = OgRaisedLine

val AccentGreen = OgGreen
val GreenContainerDark = OgGreenSoft
val OnGreenContainerDark = OgGreen

val AccentYellow = OgOrange
val YellowContainerDark = OgOrangeSoft

val ErrorRed = OgRed
val ErrorContainerDark = OgRedSoft
val OnErrorContainerDark = OgRed

// Additional openGym semantic shorthand aliases
val PureBlack = OgBgBlack
val SlateContainer = OgSurface
val SlateContainerHigh = OgSurface2
val SlateSurface = OgSurface2
val HairlineBorder = OgRaisedLine
val LimeOnAccent = Color(0xFF0A0F02)
val TextMuted = OgLabelDim60
