package dk.joachim.shopping.ui.theme

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThemeLoadingTest {
    @Test
    fun transientFailureRecoversWithoutRestart() = runBlocking {
        val waits = mutableListOf<Long>()
        var attempts = 0
        val result = loadThemeWithRetry(pause = { waits.add(it) }) {
            if (++attempts == 2) "Spring" else null
        }
        assertEquals("Spring", result)
        assertEquals(listOf(1000L), waits)
    }

    @Test
    fun persistentFailureStopsRetrying() = runBlocking {
        var attempts = 0
        assertNull(loadThemeWithRetry<String>(pause = {}) { attempts++; null })
        assertEquals(3, attempts)
    }

    @Test
    fun switchingThemesCancelsPendingRetry() = runBlocking {
        val waiting = CompletableDeferred<Unit>()
        var attempts = 0
        val previous = launch {
            loadThemeWithRetry<String>(pause = {
                waiting.complete(Unit)
                awaitCancellation()
            }) { attempts++; null }
        }
        waiting.await()
        previous.cancelAndJoin()
        assertEquals(1, attempts)
    }
}
