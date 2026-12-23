package dk.joachim.shopping.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.key
import androidx.compose.material3.ColorScheme

internal val LocalSceneColors = compositionLocalOf<Map<String, Color>> { emptyMap() }
internal val LocalCatalog = compositionLocalOf<ThemeCatalog> { error("Missing theme catalogue") }
internal val LocalThemeRepository = compositionLocalOf<ThemeRepository> { error("Missing theme repository") }
internal val LocalThemeSpec = compositionLocalOf<ThemeSpec> { error("Missing theme") }
private val LocalSheets = compositionLocalOf<Map<String, ImageBitmap>> { emptyMap() }

@Composable
internal fun themeSheet(slot: String): ImageBitmap = LocalSheets.current.getValue(slot)

@Composable
internal fun themeFrame(slot: String): Painter {
    val image = themeSheet(slot)
    return remember(image) { BitmapPainter(image) }
}

internal val LocalTheme = compositionLocalOf { AppTheme.Standard }

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF692D91), onPrimary = Color.White,
    primaryContainer = Color(0xFFEEDAFF), onPrimaryContainer = Color(0xFF370952),
    secondary = Color(0xFF654882), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7D2FA), onSecondaryContainer = Color(0xFF381852),
    background = Color(0xFFF3EBFB), onBackground = Color(0xFF271C31),
    surface = Color(0xFFFFFBFF), onSurface = Color(0xFF271C31),
    surfaceVariant = Color(0xFFE9DFF1), onSurfaceVariant = Color(0xFF51435E),
    surfaceContainer = Color(0xFFF7F0FD), surfaceContainerHigh = Color(0xFFF0E6FA),
    surfaceContainerHighest = Color(0xFFE9DEF5), outline = Color(0xFF796788),
    error = Red40, errorContainer = Red90, onError = Color.White, onErrorContainer = Red40,
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFDEB5FF), onPrimary = Color(0xFF400D60),
    primaryContainer = Color(0xFF57217B), onPrimaryContainer = Color(0xFFF3DEFF),
    secondary = Color(0xFFD4B9ED), onSecondary = Color(0xFF351D4D),
    secondaryContainer = Color(0xFF503369), onSecondaryContainer = Color(0xFFF2DFFF),
    background = Color(0xFF191220), onBackground = Color(0xFFF4E8FA),
    surface = Color(0xFF291E34), onSurface = Color(0xFFF4E8FA),
    surfaceVariant = Color(0xFF463750), onSurfaceVariant = Color(0xFFD7C5E2),
    surfaceContainer = Color(0xFF251A30), surfaceContainerHigh = Color(0xFF33243F),
    surfaceContainerHighest = Color(0xFF40304C), outline = Color(0xFFAB98B8),
    error = Red80, errorContainer = Red40, onError = Grey10, onErrorContainer = Red90,
)

@Composable
internal fun rememberThemeSheets(
    repository: ThemeRepository,
    catalog: ThemeCatalog,
    theme: ThemeSpec,
    cacheOnly: Boolean = false,
    attempt: Int = 0,
): Map<String, ImageBitmap>? {
    if (theme.assets.isEmpty()) return emptyMap()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return key(theme.id, theme.scene, theme.assets, theme.sprites, catalog.schema, cacheOnly, attempt) {
        produceState<Map<String, ImageBitmap>?>(null, lifecycle) {
            if (cacheOnly) {
                value = repository.sheets(catalog, theme, cacheOnly = true)
            } else {
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    if (value == null) {
                        value = loadThemeWithRetry { repository.sheets(catalog, theme, cacheOnly = false) }
                    }
                }
            }
        }.value
    }
}

@Composable
internal fun ShoppingTheme(
    theme: ThemeSpec,
    sheets: Map<String, ImageBitmap>,
    content: @Composable () -> Unit
) {
    ThemePalette(theme, sheets) {
        SeasonalFlightHost(theme = theme.scene, content = content)
    }
}

@Composable
internal fun ThemePalette(
    theme: ThemeSpec,
    sheets: Map<String, ImageBitmap>,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val dark = theme.useDarkPalette(darkTheme)
    val palette = if (dark) theme.dark else theme.light
    val colors = remember(theme, dark) {
        val base = if (theme.scene == AppTheme.Standard || theme.scene == AppTheme.Custom) {
            if (dark) DarkColorScheme else LightColorScheme
        } else if (dark) darkColorScheme() else lightColorScheme()
        base.withPalette(palette)
    }
    val scenery = remember(theme, dark) {
        theme.sceneColors.associateWith { Color(android.graphics.Color.parseColor(palette.getValue(it))) }
    }
    val depth = if (theme.scene.hasSnow) rememberSnowDepth(theme.sceneStyle["growthMs"].toInt()) else LocalSnowDepth.current
    CompositionLocalProvider(
        LocalSceneColors provides scenery,
        LocalTheme provides theme.scene,
        LocalThemeSpec provides theme,
        LocalSheets provides sheets,
        LocalSnowDepth provides depth,
    ) {
        MaterialTheme(colorScheme = colors, typography = Typography, content = content)
    }
}

private fun ColorScheme.withPalette(colors: Map<String, String>): ColorScheme {
    fun color(name: String, fallback: Color) = colors[name]?.let { Color(android.graphics.Color.parseColor(it)) } ?: fallback
    return copy(
        primary = color("primary", primary),
        onPrimary = color("onPrimary", onPrimary),
        primaryContainer = color("primaryContainer", primaryContainer),
        onPrimaryContainer = color("onPrimaryContainer", onPrimaryContainer),
        tertiary = color("tertiary", tertiary),
        tertiaryContainer = color("tertiaryContainer", tertiaryContainer),
        secondary = color("secondary", secondary),
        onSecondary = color("onSecondary", onSecondary),
        secondaryContainer = color("secondaryContainer", secondaryContainer),
        onSecondaryContainer = color("onSecondaryContainer", onSecondaryContainer),
        background = color("background", background),
        onBackground = color("onBackground", onBackground),
        surface = color("surface", surface),
        onSurface = color("onSurface", onSurface),
        onSurfaceVariant = color("onSurfaceVariant", onSurfaceVariant),
        surfaceVariant = color("surfaceVariant", surfaceVariant),
        surfaceContainer = color("surfaceContainer", surfaceContainer),
        surfaceContainerHigh = color("surfaceContainerHigh", surfaceContainerHigh),
        surfaceContainerHighest = color("surfaceContainerHighest", surfaceContainerHighest),
        outline = color("outline", outline),
    )
}
