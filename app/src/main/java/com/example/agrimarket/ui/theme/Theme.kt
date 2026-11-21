
package com.example.agrimarket.ui.theme

import androidx.compose.ui.graphics.Color
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val AgriLightColorScheme = lightColorScheme(
    primary = AgriGreen,
    onPrimary = AgriWhite,
    primaryContainer = AgriPaleGreen,
    onPrimaryContainer = AgriDarkGreen,
    secondary = AgriGold,
    onSecondary = AgriDarkGreen,
    background = AgriBackground,
    onBackground = AgriTextPrimary,
    surface = AgriWhite,
    onSurface = AgriTextPrimary,
    error = AgriError
)

private val AgriDarkColorScheme = darkColorScheme(
    primary = Color(0xFF9BCBA8),
    onPrimary = Color(0xFF12351F),
    primaryContainer = Color(0xFF245C3A),
    onPrimaryContainer = Color(0xFFD8F0DD),
    secondary = Color(0xFFF2C16D),
    background = Color(0xFF121812),
    onBackground = Color(0xFFE4E9E1),
    surface = Color(0xFF1A211B),
    onSurface = Color(0xFFE4E9E1),
    error = Color(0xFFFFB4AB)
)

@Composable
fun SmartAgriculturalMarketplaceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        AgriDarkColorScheme
    } else {
        AgriLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
