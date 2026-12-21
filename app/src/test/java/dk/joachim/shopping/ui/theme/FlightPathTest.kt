package dk.joachim.shopping.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlightPathTest {
    @Test
    fun pathsAreDistinctAndStayOnScreenAtEveryEntryHeight() {
        val paths = FlightPath.entries.map { path ->
            (0..100).map { step -> path.offset(step / 100f) }
        }
        assertEquals(paths.size, paths.distinct().size)
        for (samples in paths) {
            assertEquals(0f, samples.first(), .0001f)
            assertTrue(samples.all { .20f + it >= 0f && .68f + it <= 1f })
        }
    }
}
