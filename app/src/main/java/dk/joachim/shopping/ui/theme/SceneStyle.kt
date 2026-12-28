package dk.joachim.shopping.ui.theme

import kotlinx.serialization.Serializable

enum class PaletteMode { System, Light, Dark }
enum class FlightDirection { Left, Right, Random, Alternate }

@Serializable
data class SceneStyle(
    val mode: PaletteMode,
    val bottomSizeDp: Float,
    val insetDp: Float,
    val groundDp: Float,
    val bottomCycles: Float,
    val flightScale: Float,
    val direction: FlightDirection,
    val entryHeights: List<Float>,
    val pathScale: Float,
    val autoPlay: Boolean,
    val tapToPlay: Boolean,
    val effects: Map<String, Float>,
    val bottomOffsetDp: Float = 0f,
) {
    operator fun get(name: String) = effects.getValue(name)

    internal fun validate(scene: AppTheme) {
        require(bottomSizeDp in 12f..400f && insetDp in 0f..200f && groundDp in 1f..300f)
        require(bottomOffsetDp in -bottomSizeDp..bottomSizeDp)
        require(bottomCycles in 0f..30f && flightScale in .1f..3f && pathScale in 0f..2f)
        require(entryHeights.size in 1..32 && entryHeights.all { it in 0f..1f })
        val checked = mutableSetOf<String>()
        fun checkRange(name: String, range: ClosedFloatingPointRange<Float>, integer: Boolean = false) {
            val value = effects.getValue(name)
            require(value in range && (!integer || value % 1f == 0f)) { "Invalid $scene effect $name" }
            checked.add(name)
        }
        if (scene.hasSnow) {
            checkRange("growthDp", 0f..200f)
            checkRange("growthMs", 100f..3_600_000f, true)
        }
        if (scene == AppTheme.Spring || scene == AppTheme.Summer) {
            checkRange("wingCycles", 1f..60f)
            checkRange("flockSpacing", .25f..2f)
        }
        if (scene == AppTheme.Christmas || (scene == AppTheme.Custom && "starCount" in effects)) {
            checkRange("starOpacity", 0f..1f)
            checkRange("starCount", 0f..500f, true)
            checkRange("twinkleMs", 500f..300_000f, true)
            checkRange("starScale", .1f..4f)
        }
        when (scene) {
            AppTheme.Christmas -> {
                for (key in listOf("treeOpacity", "snowbankOpacity")) checkRange(key, 0f..1f)
                checkRange("sleighWidth", .05f..1f)
                checkRange("sleighCycles", 0f..60f)
            }
            AppTheme.Winter -> {
                checkRange("snowflakeCount", 0f..500f, true)
                checkRange("fallMs", 500f..600_000f, true)
                checkRange("flakeScale", .1f..4f)
                checkRange("flakeOpacity", 0f..1f)
                checkRange("travelMs", 100f..30_000f, true)
                checkRange("splashMs", 100f..30_000f, true)
                checkRange("snowballSizeDp", 8f..300f)
                checkRange("arcHeight", 0f..1f)
            }
            AppTheme.Summer -> {
                checkRange("tideMs", 100f..120_000f, true)
                checkRange("cloudCount", 0f..3f, true)
                checkRange("waveCount", 0f..50f, true)
            }
            AppTheme.Autumn -> {
                checkRange("groundLeaves", 0f..150f, true)
                checkRange("puddleCount", 0f..2f, true)
                checkRange("leafWidthDp", 5f..150f)
                checkRange("leafRotation", 0f..360f)
            }
            else -> Unit
        }
        require(effects.keys == checked) { "Unexpected $scene effects" }
    }
}

internal val ThemeSpec.hasStars get() = style?.effects?.containsKey("starCount") == true

internal val ThemeSpec.sceneColors get() = when (scene) {
    AppTheme.Christmas -> setOf("starGold", "starIce", "groundBack", "groundMiddle", "groundFront")
    AppTheme.Winter -> setOf("groundBack", "groundMiddle", "groundFront", "snowflake")
    AppTheme.Spring -> setOf("groundBack", "groundFront")
    AppTheme.Summer -> setOf("water", "foam", "sand", "cloud")
    AppTheme.Autumn -> setOf("soil", "puddle", "reflection")
    AppTheme.Custom -> if (hasStars) setOf("starGold", "starIce") else emptySet()
    AppTheme.Standard -> emptySet()
}
