package dk.joachim.shopping.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val SpringLight = lightColorScheme(
    primary = Color(0xFF226B46), onPrimary = Color.White,
    primaryContainer = Color(0xFFC1F3CE), onPrimaryContainer = Color(0xFF07371D),
    secondary = Color(0xFF96405E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E4), onSecondaryContainer = Color(0xFF54162E),
    tertiary = Color(0xFF325E99), tertiaryContainer = Color(0xFFD6E6FF),
    background = Color(0xFFE2F6EA), onBackground = Color(0xFF14392B),
    surface = Color(0xFFFBFFF9), onSurface = Color(0xFF14392B),
    surfaceVariant = Color(0xFFDDEEE2), onSurfaceVariant = Color(0xFF39584B),
    surfaceContainer = Color(0xFFF3FBF0), surfaceContainerHigh = Color(0xFFEDF8E9),
    surfaceContainerHighest = Color(0xFFDCEEE1), outline = Color(0xFF617D6E),
)

internal val SpringDark = darkColorScheme(
    primary = Color(0xFF94E3AE), onPrimary = Color(0xFF00391E),
    primaryContainer = Color(0xFF155134), onPrimaryContainer = Color(0xFFC1F3CE),
    secondary = Color(0xFFFFAFCB), onSecondary = Color(0xFF581832),
    secondaryContainer = Color(0xFF78334F), onSecondaryContainer = Color(0xFFFFD9E4),
    tertiary = Color(0xFFA8CAFF), tertiaryContainer = Color(0xFF204777),
    background = Color(0xFF102920), onBackground = Color(0xFFE0F8E8),
    surface = Color(0xFF19372D), onSurface = Color(0xFFE0F8E8),
    surfaceVariant = Color(0xFF304B40), onSurfaceVariant = Color(0xFFC4DECF),
    surfaceContainer = Color(0xFF183329), surfaceContainerHigh = Color(0xFF213E32),
    surfaceContainerHighest = Color(0xFF2D4D3D), outline = Color(0xFF9AB7A6),
)
