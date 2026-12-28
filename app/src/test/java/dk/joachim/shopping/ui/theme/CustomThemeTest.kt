package dk.joachim.shopping.ui.theme

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.geometry.Rect
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomThemeTest {
    @Test
    fun runnersFollowLeftwardPassOnlyDuringExit() {
        val grid = SpriteGrid(344, 274, splitEntry = 1f / 7f)
        val pass = listOf(FlightPoint(0f, .5f, .8f), FlightPoint(1f, null, .3f))
        assertTrue(!grid.chaseLeft(.1f, pass))
        assertTrue(!grid.chaseLeft(.84f, pass))
        assertTrue(grid.chaseLeft(.86f, pass))
        assertTrue(!grid.chaseLeft(.95f, emptyList()))
        assertTrue(!grid.chaseLeft(.95f, pass.reversed()))
        assertEquals(380f, grid.entryOffset(1f, 380f), .001f)
    }

    private val hash = "a".repeat(64)

    private fun parse(grid: String) = ThemeCatalog.parse("""
        {"schema":3,"revision":12,"themes":[
            {"id":"Standard","scene":"Standard","label":"Standard"},
            {"id":"Orchid","label":"Orkidé","light":{"primary":"#6D2266"}},
            {"id":"NightSky","label":"Nattehimmel","suggestOn":"08-12",
             "sprites":{"flight":$grid},"assets":{"flight":"$hash"}},
            {"id":"Hidden","label":"Skjult","enabled":false}
        ]}
    """.trimIndent())

    @Test
    fun newIdsDriveOrderingSelectionSuggestionsAndDownloads() {
        val catalog = parse("""{"width":600,"height":200,"columns":3,"rows":2,"frames":5}""")
        assertEquals(listOf("Standard", "Orchid", "NightSky"), catalog.available.map { it.id })
        assertEquals("Standard", catalog.selected("Hidden").id)
        assertEquals("Standard", catalog.selected("Christmas").id)
        val current = catalog.selected("Orchid")
        assertEquals("#6D2266", current.light["primary"])
        val sky = catalog.selected("NightSky")
        assertEquals(sky, catalog.suggestion(LocalDate.of(2028, 8, 12), current, null))
        assertEquals("assets/nightsky/flight.png?v=$hash", catalog.assetPath(sky, "flight"))
        assertEquals(600 to 200, sky.sheets["flight"])
        val grid = sky.sprites.getValue("flight")
        assertEquals(IntOffset(0, 100), grid.origin(.65f))
        assertEquals(IntOffset(200, 100), grid.origin(1f))
    }

    @Test
    fun repeatedGroundUsesFullWidthTilesAndClipsTheLastOne() {
        val grid = SpriteGrid(967, 369, repeatX = true)
        val step = grid.tileWidth(240f)
        assertEquals(629, step)
        assertEquals(listOf(0, 629), (0 until 780 step step).toList())
        assertEquals(listOf(0, 629, 1258), (0 until 1800 step step).toList())
        assertEquals(1, grid.tileWidth(0f))
    }

    @Test
    fun customStarsRequireBothColoursAndCompleteTiming() {
        val theme = parse("""{"width":60,"height":20}""").selected("NightSky")
        val effects = mapOf("starCount" to 90f, "starOpacity" to .3f, "starScale" to 1f, "twinkleMs" to 12000f)
        val stars = theme.copy(style = theme.sceneStyle.copy(effects = effects))
        assertTrue(theme.sceneColors.isEmpty())
        assertEquals(setOf("starGold", "starIce"), stars.sceneColors)
        stars.sceneStyle.validate(stars.scene)
        val incomplete = stars.sceneStyle.copy(effects = effects - "twinkleMs")
        assertTrue(runCatching { incomplete.validate(stars.scene) }.isFailure)
    }

    @Test
    fun ballEntersAndExitsAtScreenEdgeRegardlessOfPlayerPosition() {
        val path = listOf(FlightPoint(0f, null, .8f), FlightPoint(.5f, .25f, .8f), FlightPoint(1f, null, .5f))
        path.validatePath()
        for (left in listOf(20f, 900f)) {
            val anchor = Rect(left, 0f, left + 200f, 100f)
            assertEquals(-10f, path.positionAt(0f, anchor, 10f).x, .01f)
            assertEquals(left + 50f, path.positionAt(.5f, anchor, 10f).x, .01f)
            assertEquals(-10f, path.positionAt(1f, anchor, 10f).x, .01f)
        }
        assertTrue(runCatching { path.reversed().validatePath() }.isFailure)
    }

    @Test
    fun pairedPlayersClearBothEdgesAndStayStillDuringPasses() {
        val grid = SpriteGrid(448, 192, splitEntry = .125f)
        for (distance in listOf(125f, 320f, 980f)) {
            assertEquals(distance, grid.entryOffset(0f, distance), .001f)
            assertEquals(0f, grid.entryOffset(.125f, distance), .001f)
            assertEquals(0f, grid.entryOffset(.875f, distance), .001f)
            assertEquals(distance, grid.entryOffset(1f, distance), .001f)
        }
    }

    @Test
    fun ballHasAHeadStartBeforePlayersEnter() {
        val grid = SpriteGrid(276, 220, splitEntry = .125f, entryDelay = .125f, centerY = .5f)
        grid.validate()
        assertEquals(200f, grid.entryOffset(.125f, 200f), .001f)
        assertEquals(0f, grid.entryOffset(.25f, 200f), .001f)
        assertEquals(200f, grid.entryOffset(1f, 200f), .001f)
    }

    @Test
    fun rejectsUnsafeAndIncompleteGridDefinitions() {
        for (grid in listOf(
            """{"width":4096,"height":4096}""",
            """{"width":50,"height":20,"columns":3}""",
            """{"width":50,"height":20,"frames":2}""",
            """{"width":50,"height":20,"rows":0}""",
            """{"width":50,"height":20,"opacity":1.5}""",
        )) assertTrue(runCatching { parse(grid) }.isFailure)
    }
}
