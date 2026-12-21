package dk.joachim.shopping.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf

enum class AppTheme(val label: String) {
    Standard("Standard"), Spring("Forår"), Christmas("Jul"), Winter("Vinter");

    val hasSnow get() = this == Christmas || this == Winter
}

internal val LocalTheme = compositionLocalOf { AppTheme.Standard }

private val LightColorScheme = lightColorScheme(
    primary = Green40,
    onPrimary = Grey99,
    primaryContainer = Green90,
    onPrimaryContainer = Green10,
    secondary = Teal40,
    onSecondary = Grey99,
    secondaryContainer = Teal90,
    onSecondaryContainer = Grey10,
    error = Red40,
    errorContainer = Red90,
    onError = Grey99,
    onErrorContainer = Red40,
    background = BackgroundLight,
    onBackground = Grey10,
    surface = Grey99,
    onSurface = Grey10,
    surfaceVariant = Grey95,
    onSurfaceVariant = Grey20,
)

private val DarkColorScheme = darkColorScheme(
    primary = Green80,
    onPrimary = Green20,
    primaryContainer = Green30,
    onPrimaryContainer = Green90,
    secondary = Teal80,
    onSecondary = Grey10,
    secondaryContainer = Teal40,
    onSecondaryContainer = Teal90,
    error = Red80,
    errorContainer = Red40,
    onError = Grey10,
    onErrorContainer = Red90,
    background = BackgroundDark,
    onBackground = Grey90,
    surface = SurfaceDark,
    onSurface = Grey90,
    surfaceVariant = Grey20,
    onSurfaceVariant = Grey90,
)

@Composable
fun ShoppingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    theme: AppTheme = AppTheme.Standard,
    content: @Composable () -> Unit
) {
    val colorScheme = when (theme) {
        AppTheme.Standard -> if (darkTheme) DarkColorScheme else LightColorScheme
        AppTheme.Spring -> if (darkTheme) SpringDark else SpringLight
        AppTheme.Christmas, AppTheme.Winter -> if (darkTheme) ChristmasDark else ChristmasLight
    }
    val depth = if (theme.hasSnow) rememberSnowDepth() else LocalSnowDepth.current
    CompositionLocalProvider(LocalTheme provides theme, LocalSnowDepth provides depth) {
        MaterialTheme(colorScheme = colorScheme, typography = Typography) {
            SeasonalFlightHost(theme = theme, content = content)
        }
    }
}
