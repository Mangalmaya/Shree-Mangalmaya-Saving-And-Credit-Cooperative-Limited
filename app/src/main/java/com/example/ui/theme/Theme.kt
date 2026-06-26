package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = GoldAmber,
    onPrimary = Color.White,
    secondary = GoldAccent,
    onSecondary = Color.White,
    tertiary = TextGold,
    background = DarkEspresso,
    onBackground = TextLight,
    surface = SurfaceStone,
    onSurface = TextLight,
    surfaceVariant = SurfaceStoneElevated,
    onSurfaceVariant = TextLight,
    error = ErrorRed,
    onError = Color.White
)

private val DarkColorScheme = LightColorScheme

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false, // Default to false for the gorgeous light Vibrant Palette!
    dynamicColor: Boolean = false, // Disable dynamic colors to keep our emerald-lime aesthetic intact
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
