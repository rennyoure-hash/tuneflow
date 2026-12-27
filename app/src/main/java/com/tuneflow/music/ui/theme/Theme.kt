package com.tuneflow.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// TuneFlow — restrained AMOLED palette with a soft mint accent.
val SpotifyBlack = Color(0xFF080B0A)
val SpotifySurface = Color(0xFF111614)
val SpotifyElevated = Color(0xFF1A211E)
val SpotifyHighlight = Color(0xFF26312C)
val SpotifyGreen = Color(0xFF60E6AE)
val SpotifyGreenBright = Color(0xFF79F0BC)
val SpotifyWhite = Color(0xFFF4F7F5)
val SpotifyGray = Color(0xFFA5B0AA)
val SpotifyDarkGray = Color(0xFF59665F)
val SpotifyError = Color(0xFFFF727C)
val TuneFlowCyan = Color(0xFF82CFC2)

private val TuneFlowColorScheme = darkColorScheme(
    primary = SpotifyGreen,
    onPrimary = SpotifyBlack,
    secondary = SpotifyGreenBright,
    onSecondary = SpotifyBlack,
    tertiary = TuneFlowCyan,
    onTertiary = SpotifyBlack,
    background = SpotifyBlack,
    onBackground = SpotifyWhite,
    surface = SpotifySurface,
    onSurface = SpotifyWhite,
    surfaceVariant = SpotifyElevated,
    onSurfaceVariant = SpotifyGray,
    outline = SpotifyDarkGray,
    error = SpotifyError,
    onError = SpotifyBlack
)

private val TuneFlowTypography = Typography(
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        color = SpotifyWhite
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        color = SpotifyWhite
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        color = SpotifyWhite
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = SpotifyWhite
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = SpotifyWhite
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = SpotifyGray
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = SpotifyGray
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = SpotifyGray
    )
)

@Composable
fun TuneFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TuneFlowColorScheme,
        typography = TuneFlowTypography,
        content = content
    )
}
