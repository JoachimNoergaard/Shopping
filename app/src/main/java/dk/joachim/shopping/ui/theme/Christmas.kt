package dk.joachim.shopping.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val ChristmasLight = lightColorScheme(
    primary = Color(0xFFA21E37), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDADF), onPrimaryContainer = Color(0xFF60001B),
    secondary = Color(0xFF11604D), onSecondary = Color.White,
    secondaryContainer = Color(0xFFBDEBDD), onSecondaryContainer = Color(0xFF00382D),
    tertiary = Color(0xFF805600), tertiaryContainer = Color(0xFFFFE1A3),
    background = Color(0xFFDCECF7), onBackground = Color(0xFF122F40),
    surface = Color(0xFFF9FCFF), onSurface = Color(0xFF122F40),
    surfaceVariant = Color(0xFFDBE9F1), onSurfaceVariant = Color(0xFF334F5C),
    surfaceContainer = Color(0xFFECF5FB), surfaceContainerHigh = Color(0xFFE7F2FA),
    surfaceContainerHighest = Color(0xFFD6E6F1), outline = Color(0xFF597480),
)

internal val ChristmasDark = darkColorScheme(
    primary = Color(0xFFFFADB6), onPrimary = Color(0xFF66001C),
    primaryContainer = Color(0xFF8F1330), onPrimaryContainer = Color(0xFFFFDADF),
    secondary = Color(0xFF8FE0C5), onSecondary = Color(0xFF00382D),
    secondaryContainer = Color(0xFF155543), onSecondaryContainer = Color(0xFFBDEBDD),
    tertiary = Color(0xFFFFCF78), tertiaryContainer = Color(0xFF614200),
    background = Color(0xFF0B2035), onBackground = Color(0xFFEAF6FF),
    surface = Color(0xFF163149), onSurface = Color(0xFFEAF6FF),
    surfaceVariant = Color(0xFF27445A), onSurfaceVariant = Color(0xFFC1D9E7),
    surfaceContainer = Color(0xFF132D43), surfaceContainerHigh = Color(0xFF1A354E),
    surfaceContainerHighest = Color(0xFF254058), outline = Color(0xFF90AAB9),
)
