package com.tuneflow.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// TuneFlow — Midnight Audio brand palette.
val SpotifyBlack = Color(0xFF080611)
val SpotifySurface = Color(0xFF121020)
val SpotifyElevated = Color(0xFF1B1830)
val SpotifyHighlight = Color(0xFF292344)
val SpotifyGreen = Color(0xFF8B3DFF) // Kept for source compatibility; now the brand purple.
val SpotifyGreenBright = Color(0xFFB78AFF)
val SpotifyWhite = Color(0xFFF8F6FF)
val SpotifyGray = Color(0xFFB7B1C9)
val SpotifyDarkGray = Color(0xFF625A78)
val SpotifyError = Color(0xFFFF647C)
val TuneFlowCyan = Color(0xFF65D9FF)

private val TuneFlowColorScheme = darkColorScheme(
    primary = SpotifyGreen,
    onPrimary = SpotifyWhite,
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
    onError = SpotifyWhite
)

private val TuneFlowTypography = Typography(
    headlineLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        color = SpotifyWhite
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        color = SpotifyWhite
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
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
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = SpotifyWhite
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = SpotifyGray
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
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
