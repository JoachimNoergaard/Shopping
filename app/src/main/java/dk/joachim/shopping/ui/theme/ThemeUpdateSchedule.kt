package dk.joachim.shopping.ui.theme

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

internal class ThemeUpdateSchedule {
    private val profileVisits = Channel<Unit>(Channel.CONFLATED)

    fun onProfileEntered() {
        profileVisits.trySend(Unit)
    }

    // One foreground loop owns downloads. A visit during a check shares its result.
    suspend fun run(lastSuccess: Long, check: suspend () -> Boolean) {
        var wait = remainingMillis(lastSuccess, System.currentTimeMillis())
        while (true) {
            if (wait > 0) withTimeoutOrNull(wait) { profileVisits.receive() }
            wait = if (check()) INTERVAL_MS else RETRY_MS
            profileVisits.tryReceive()
        }
    }

    companion object {
        private const val INTERVAL_MS = 60 * 60 * 1000L
        private const val RETRY_MS = 60 * 1000L

        fun remainingMillis(lastSuccess: Long, now: Long): Long {
            if (lastSuccess <= 0 || lastSuccess > now) return 0
            return (INTERVAL_MS - (now - lastSuccess)).coerceAtLeast(0)
        }
    }
}
