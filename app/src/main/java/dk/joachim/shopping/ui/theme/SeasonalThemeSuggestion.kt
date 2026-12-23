package dk.joachim.shopping.ui.theme

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.LocalDate

private const val LAST_SUGGESTION = "last_theme_suggestion"

@Composable
internal fun SeasonalThemeSuggestion(
    appearance: SharedPreferences,
    current: ThemeSpec,
    onSelect: (ThemeSpec) -> Unit,
) {
    val catalog = LocalCatalog.current
    if (catalog.available.size == 1) return
    var pendingId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDate by rememberSaveable { mutableStateOf<String?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val today = LocalDate.now()
        if (pendingDate != today.toString()) {
            val lastShown = appearance.getString(LAST_SUGGESTION, null)
            pendingId = catalog.suggestion(today, current, lastShown)?.id
            pendingDate = today.toString()
            if (pendingId != null) appearance.edit().putString(LAST_SUGGESTION, pendingDate).apply()
        }
    }
    val theme = catalog.available.firstOrNull { it.id == pendingId } ?: return
    ThemeSuggestionDialog(theme, onDismiss = { pendingId = null }, onSelect = onSelect)
}

@Composable
private fun ThemeSuggestionDialog(
    theme: ThemeSpec,
    onDismiss: () -> Unit,
    onSelect: (ThemeSpec) -> Unit,
) {
    val sheets = rememberThemeSheets(LocalThemeRepository.current, LocalCatalog.current, theme, cacheOnly = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = if (sheets == null) null else ({
            ThemePalette(theme, sheets) {
                Box(
                    Modifier.fillMaxWidth().height(132.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    AnimatedThemePreview(theme.scene)
                }
            }
        }),
        title = { Text("Skift til temaet ${theme.label}?") },
        text = { Text("Du kan altid skifte tema igen under Profil.") },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onSelect(theme)
            }) { Text("Skift tema") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Nej tak") }
        },
    )
}
