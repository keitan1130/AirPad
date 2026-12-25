package com.keitan1130.airpad.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import com.keitan1130.airpad.feature.settings.*

private val Night = darkColorScheme(
    primary = Color(0xFFC1ACFF), onPrimary = Color(0xFF281750),
    primaryContainer = Color(0xFF49377D), onPrimaryContainer = Color(0xFFE9DEFF),
    secondaryContainer = Color(0xFF383649), onSecondaryContainer = Color(0xFFE5E1F7),
    tertiary = Color(0xFF86E3CE), onTertiary = Color(0xFF00382F),
    surface = Color(0xFF101016), onSurface = Color(0xFFF4F1FF),
    surfaceContainerLow = Color(0xFF1B1A24), surfaceContainer = Color(0xFF22212C),
    surfaceContainerHigh = Color(0xFF2D2B3B), surfaceContainerHighest = Color(0xFF383649),
    onSurfaceVariant = Color(0xFFC7C3D8), outlineVariant = Color(0xFF49465C)
)

private val Day = lightColorScheme(
    primary = Color(0xFF6340C3), onPrimary = Color.White,
    primaryContainer = Color(0xFFE7DEFF), onPrimaryContainer = Color(0xFF351B79),
    secondaryContainer = Color(0xFFE5E2F2), onSecondaryContainer = Color(0xFF39354A),
    tertiary = Color(0xFF006B60), onTertiary = Color.White,
    surface = Color(0xFFF5F4FC), onSurface = Color(0xFF201D30),
    surfaceContainerLow = Color(0xFFFCFBFF), surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEEEBFA), surfaceContainerHighest = Color(0xFFE4E0F3),
    onSurfaceVariant = Color(0xFF514E63), outlineVariant = Color(0xFFD7D2E6)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AirPadTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val prefs = LocalPreferences.current
    val dark = when (prefs[Option.Theme]) {
        1 -> false
        2 -> darkTheme
        else -> true
    }
    val palette = if (android.os.Build.VERSION.SDK_INT >= 31 && prefs.on(Option.Dynamic)) {
        if (dark) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
    } else if (dark) Night else Day
    val view = LocalView.current
    androidx.compose.runtime.SideEffect {
        val window = (view.context as? android.app.Activity)?.window
        if (window != null) {
            androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialExpressiveTheme(
        colorScheme = if (prefs[Option.Theme] == 3) palette.copy(
            surface = Color.Black, surfaceContainerLow = Color.Black
        ) else palette,
        typography = Typography,
        content = content
    )
}
