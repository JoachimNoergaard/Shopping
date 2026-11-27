package dk.joachim.shopping.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
internal fun Modifier.twoFingerSwipe(towardLeft: Boolean, onSwipe: () -> Unit): Modifier {
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    return pointerInput(towardLeft) {
        val direction = if (towardLeft) -1 else 1
        val touchSlop = viewConfiguration.touchSlop
        val swipeDistance = max(56.dp.toPx(), touchSlop * 2)
        awaitEachGesture {
            val firstDown = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (firstDown.type != PointerType.Touch) return@awaitEachGesture

            // Wait for a second finger without taking over a one-finger drag.
            var event = currentEvent
            var fingers = event.changes.filter { it.pressed }
            while (fingers.size == 1) {
                if ((fingers.single().position - firstDown.position).getDistance() > touchSlop) {
                    return@awaitEachGesture
                }
                event = awaitPointerEvent(PointerEventPass.Initial)
                fingers = event.changes.filter { it.pressed }
            }
            if (fingers.size != 2 || fingers.any { it.type != PointerType.Touch }) {
                return@awaitEachGesture
            }
            // Cancel child taps and long presses once two fingers are down.
            event.changes.forEach { it.consume() }
            val (first, second) = fingers
            var claimed = false
            var crossedThreshold = false
            do {
                event = awaitPointerEvent(PointerEventPass.Initial)
                val firstChange = event.changes.firstOrNull { it.id == first.id }
                val secondChange = event.changes.firstOrNull { it.id == second.id }
                if (event.changes.any { it.pressed && it.id != first.id && it.id != second.id }) {
                    event.changes.forEach { it.consume() }
                    return@awaitEachGesture
                }
                if (event.changes.any { it.isConsumed }) return@awaitEachGesture
                if (!crossedThreshold && firstChange?.pressed == true && secondChange?.pressed == true) {
                    val firstDelta = firstChange.position - first.position
                    val secondDelta = secondChange.position - second.position
                    val horizontal = min(firstDelta.x * direction, secondDelta.x * direction)
                    val vertical = max(abs(firstDelta.y), abs(secondDelta.y))
                    if (horizontal > touchSlop && horizontal > vertical * 1.5f) {
                        claimed = true
                        crossedThreshold = horizontal >= swipeDistance
                    }
                }
                if (claimed) event.changes.forEach { it.consume() }
                if (!claimed && (firstChange?.pressed != true || secondChange?.pressed != true)) {
                    return@awaitEachGesture
                }
            } while (event.changes.any { it.pressed })

            if (crossedThreshold) currentOnSwipe()
        }
    }
}
