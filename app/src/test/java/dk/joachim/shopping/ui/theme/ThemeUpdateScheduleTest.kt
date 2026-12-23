package dk.joachim.shopping.ui.theme

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeUpdateScheduleTest {
    @Test
    fun automaticChecksRespectTheLastSuccessAndClockChanges() {
        val now = 10_000_000L
        assertEquals(0L, ThemeUpdateSchedule.remainingMillis(0L, now))
        assertEquals(0L, ThemeUpdateSchedule.remainingMillis(now + 1, now))
        assertEquals(1L, ThemeUpdateSchedule.remainingMillis(now - 3_599_999L, now))
        assertEquals(0L, ThemeUpdateSchedule.remainingMillis(now - 3_600_000L, now))
        assertEquals(0L, ThemeUpdateSchedule.remainingMillis(now - 4_000_000L, now))
    }

    @Test
    fun profileBypassesTheHourAndSharesAnInFlightCheck() = runBlocking {
        val schedule = ThemeUpdateSchedule()
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        var calls = 0
        val job = launch {
            schedule.run(System.currentTimeMillis()) {
                calls++
                started.complete(Unit)
                finish.await()
                true
            }
        }
        yield()
        assertEquals(0, calls)
        schedule.onProfileEntered()
        withTimeout(2000) { started.await() }
        schedule.onProfileEntered()
        finish.complete(Unit)
        yield()
        job.cancelAndJoin()
        assertEquals(1, calls)
    }
}
