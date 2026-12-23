package dk.joachim.shopping.ui.theme

import java.time.LocalDate
import java.time.MonthDay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class AppTheme {
    Standard, Spring, Summer, Autumn, Christmas, Winter, Custom;

    val hasSnow get() = this == Winter || this == Christmas
}

@Serializable
data class ThemeSpec(
    val id: String,
    val label: String,
    val scene: AppTheme = AppTheme.Custom,
    val sprites: Map<String, SpriteGrid> = emptyMap(),
    val enabled: Boolean = true,
    val suggestOn: String? = null,
    val intervalMs: Long = 120_000L,
    val durationMs: Int = 4000,
    val light: Map<String, String> = emptyMap(),
    val dark: Map<String, String> = emptyMap(),
    val style: SceneStyle? = null,
    val assets: Map<String, String> = emptyMap(),
) {
    val sceneStyle get() = if (scene == AppTheme.Custom) style ?: defaultCustomStyle else requireNotNull(style)
    internal val sheets get() = if (scene == AppTheme.Custom) {
        sprites.mapValues { (_, grid) -> grid.width to grid.height }
    } else scene.sheets

    fun useDarkPalette(systemDark: Boolean) = when (style?.mode) {
        PaletteMode.Dark -> true
        PaletteMode.Light -> false
        else -> systemDark
    }
}

@Serializable
internal data class ThemeCatalog(val schema: Int, val revision: Int, val themes: List<ThemeSpec>) {
    val available get() = themes.filter { it.enabled && it.assets.keys == it.sheets.keys }

    fun assetPath(theme: ThemeSpec, slot: String): String {
        val hash = theme.assets.getValue(slot)
        return "assets/${theme.id.lowercase()}/$slot.png?v=$hash"
    }

    fun selected(id: String?) = available.firstOrNull { it.id == id }
        ?: themes.first { it.scene == AppTheme.Standard }

    fun suggestion(today: LocalDate, current: ThemeSpec, lastShown: String?): ThemeSpec? {
        if (today.toString() == lastShown) return null
        return available.firstOrNull {
            it.id != current.id && it.suggestOn == MonthDay.from(today).toString().removePrefix("--")
        }
    }

    companion object {
        private val idPattern = Regex("[A-Za-z][A-Za-z0-9_-]{0,47}")
        private val color = Regex("#[0-9a-fA-F]{6}")
        private val digest = Regex("[0-9a-f]{64}")

        fun parse(source: String): ThemeCatalog {
            val catalog = Json.decodeFromString<ThemeCatalog>(source)
            val entries = catalog.themes
            require(catalog.schema in 1..3 && catalog.revision > 0 && entries.size in 1..32)
            require(entries.distinctBy { it.id.lowercase() }.size == entries.size)
            val standard = entries.single { it.scene == AppTheme.Standard }
            require(standard.id == "Standard" && standard.enabled && standard.suggestOn == null)
            val dates = catalog.available.mapNotNull { it.suggestOn }
            require(dates.distinct().size == dates.size)
            entries.forEach { theme ->
                require(idPattern.matches(theme.id) && theme.label.isNotBlank() && theme.label.length <= 40)
                require(theme.intervalMs in 10_000L..3_600_000L && theme.durationMs in 500..10_000)
                theme.suggestOn?.let { MonthDay.parse("--$it") }
                require((theme.light.values + theme.dark.values).all { color.matches(it) })
                if (theme.scene == AppTheme.Custom) {
                    require(catalog.schema == 3)
                    require(theme.light.keys.containsAll(theme.sceneColors) && theme.dark.keys.containsAll(theme.sceneColors))
                    require(theme.sprites.keys.all { it in setOf("ground", "bottom", "flight") })
                    theme.sprites.forEach { (slot, grid) ->
                        grid.validate()
                        if (grid.path.isNotEmpty()) {
                            require(slot == "flight" && "bottom" in theme.sprites)
                            grid.path.validatePath()
                        }
                    }
                    require(theme.sprites.values.sumOf { it.width * it.height } <= 6_000_000)
                    theme.sceneStyle.validate(theme.scene)
                } else {
                    require(theme.sprites.isEmpty())
                }
                if (theme.scene == AppTheme.Standard) {
                    require(theme.style == null)
                } else if (theme.scene != AppTheme.Custom) {
                    require(catalog.schema == 3)
                    theme.sceneStyle.validate(theme.scene)
                    val required = theme.sceneColors + standard.light.keys + setOf("tertiary", "tertiaryContainer")
                    require(theme.light.keys.containsAll(required) && theme.dark.keys.containsAll(required))
                }
                require(theme.assets.keys.all { it in theme.sheets })
                require(theme.assets.values.all { digest.matches(it) })
            }
            return catalog
        }
    }
}

internal val AppTheme.sheets: Map<String, Pair<Int, Int>>
    get() = when (this) {
        AppTheme.Standard, AppTheme.Custom -> emptyMap()
        AppTheme.Spring -> buildMap {
            put("spring_tree_flight", 2172 to 724)
            for (color in listOf("blue", "yellow", "pink")) {
                for (pose in listOf("up", "mid", "down")) {
                    put("bird_${color}_wings_$pose", 330 to 300)
                }
            }
        }
        AppTheme.Summer -> mapOf("beach_lounger" to (2172 to 724), "butterfly_flight" to (1536 to 1024))
        AppTheme.Autumn -> mapOf("autumn_tree" to (2172 to 724), "autumn_leaves" to (1536 to 1024))
        AppTheme.Christmas -> buildMap {
            put("christmas_tree", 2172 to 724)
            for (frame in 1..3) put("santa_sleigh_frame_$frame", 900 to 300)
        }
        AppTheme.Winter -> buildMap {
            put("snowball_storyboard", 2172 to 724)
            for (frame in 1..3) put("snowman_wave_$frame", 300 to 300)
        }
    }
