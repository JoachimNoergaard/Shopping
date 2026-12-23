package dk.joachim.shopping.ui.theme

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeasonalThemeSuggestionTest {
    private val source = requireNotNull(javaClass.getResourceAsStream("/catalog/manifest.json")).bufferedReader().use { it.readText() }
    private val catalog = ThemeCatalog.parse(source)

    private fun suggestedTheme(date: LocalDate, current: AppTheme, last: String?) =
        catalog.suggestion(date, catalog.selected(current.name), last)?.scene

    @Test
    fun bundledAndIncompleteThemesCannotProvideSeasonalFallbacks() {
        val bundled = ThemeCatalog.parse(requireNotNull(javaClass.getResourceAsStream("/manifest.json"))
            .bufferedReader().use { it.readText() })
        assertEquals(listOf("Standard"), bundled.themes.map { it.id })
        assertEquals(AppTheme.Standard, bundled.selected("Winter").scene)
        assertNull(bundled.suggestion(LocalDate.of(2028, 12, 1), bundled.selected(null), null))
        val partial = catalog.copy(themes = catalog.themes.map { it.copy(assets = it.assets - "snowman_wave_2") })
        assertEquals(AppTheme.Standard, partial.selected("Winter").scene)
        assertEquals(AppTheme.Spring, partial.selected("Spring").scene)
    }

    @Test
    fun serverReleaseContainsAllFramesWithMatchingHashesAndSizes() {
        for (theme in catalog.themes) {
            assertEquals(theme.sheets.keys, theme.assets.keys)
            for ((slot, digest) in theme.assets) {
                val path = catalog.assetPath(theme, slot)
                assertEquals("assets/${theme.id.lowercase()}/$slot.png?v=$digest", path)
                val bytes = requireNotNull(javaClass.getResourceAsStream("/" + path.substringBefore('?')))
                    .use { it.readBytes() }
                assertEquals(digest, java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
                    .joinToString("") { "%02x".format(it) })
                val image = javax.imageio.ImageIO.read(bytes.inputStream())
                assertEquals(theme.sheets[slot], image.width to image.height)
                org.junit.Assert.assertTrue(image.colorModel.hasAlpha())
            }
        }
    }

    @Test
    fun keepsSavedSelectionsAndFallsBackForUnknownOrDisabledIds() {
        for (theme in catalog.available) assertEquals(theme, catalog.selected(theme.id))
        assertEquals(AppTheme.Standard, catalog.selected("removed").scene)
        val disabled = catalog.copy(themes = catalog.themes.map {
            if (it.scene == AppTheme.Spring) it.copy(enabled = false) else it
        })
        assertEquals(AppTheme.Standard, disabled.selected("Spring").scene)
        assertNull(disabled.suggestion(LocalDate.of(2028, 3, 1), disabled.selected(null), null))
    }

    private fun withTreeOpacity(value: Float): String {
        val edited = catalog.copy(themes = catalog.themes.map { theme ->
            if (theme.id != "Christmas") theme else {
                val style = theme.sceneStyle
                theme.copy(style = style.copy(effects = style.effects + ("treeOpacity" to value)))
            }
        })
        return kotlinx.serialization.json.Json.encodeToString(ThemeCatalog.serializer(), edited)
    }

    @Test
    fun christmasBrightnessChangesIndependentlyWithoutReplacingImages() {
        val original = catalog.selected("Christmas")
        val edited = withTreeOpacity(.82f)
        val updated = ThemeCatalog.parse(edited).selected("Christmas")
        assertEquals(.82f, updated.sceneStyle["treeOpacity"])
        assertEquals(original.sceneStyle["starOpacity"], updated.sceneStyle["starOpacity"])
        assertEquals(original.sceneStyle["snowbankOpacity"], updated.sceneStyle["snowbankOpacity"])
        assertEquals(original.assets, updated.assets)
    }

    @Test
    fun rejectsMalformedSettingsBeforeReplacingCachedCatalog() {
        for (bad in listOf(
            source.replace("03-01", "02-31"),
            source.replace("treeOpacity", "unknownEffect"),
            withTreeOpacity(1.5f),
            source.replace("snowflakeCount", "misspelling"),
            source.replace("\"travelMs\": 720", "\"travelMs\": 0"),
            source.replace("\"mode\": \"Dark\"", "\"mode\": \"invalid\""),
            source.replace("03-01", "06-01"),
            source.replace("120000", "-1"),
            source.replace("#692D91", "#bad"),
            source.replaceFirst("{}", """{"bad":"../invalid"}"""),
        )) {
            org.junit.Assert.assertTrue(runCatching { ThemeCatalog.parse(bad) }.isFailure)
        }
    }

    @Test
    fun suggestsOnlyOnTheFiveScheduledDays() {
        val dates = mapOf(
            "2028-03-01" to AppTheme.Spring,
            "2028-06-01" to AppTheme.Summer,
            "2028-09-01" to AppTheme.Autumn,
            "2028-12-01" to AppTheme.Christmas,
            "2028-12-27" to AppTheme.Winter,
        )
        for (day in 1..366) {
            val date = LocalDate.ofYearDay(2028, day)
            assertEquals(dates[date.toString()], suggestedTheme(date, AppTheme.Standard, null))
        }
    }

    @Test
    fun skipsActiveThemeAndRepeatedPromptsButAllowsNextYear() {
        val date = LocalDate.of(2027, 12, 27)
        assertNull(suggestedTheme(date, AppTheme.Winter, null))
        assertNull(suggestedTheme(date, AppTheme.Christmas, date.toString()))
        assertEquals(AppTheme.Winter, suggestedTheme(date.plusYears(1), AppTheme.Christmas, date.toString()))
    }
}
