package dk.joachim.shopping.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.draw.scale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dk.joachim.shopping.R
import kotlin.math.roundToInt

private const val TRAVEL_MS = 1440
internal const val SNOWBALL_DURATION_MS = TRAVEL_MS + 1120

// The sprites are unevenly spaced. Anchor each crop at its leading edge.
private data class BallFrame(val left: Int, val right: Int, val centerY: Int, val diameter: Int)

private val flightCells = listOf(
    BallFrame(0, 192, 224, 82),
    BallFrame(495, 830, 217, 146),
    BallFrame(1070, 1522, 199, 192),
    BallFrame(1635, 2159, 191, 230),
)

private val splashCells = listOf(
    BallFrame(22, 495, 190, 220),
    BallFrame(565, 969, 188, 220),
    BallFrame(1242, 1642, 188, 220),
    BallFrame(1792, 2172, 188, 220),
)

@Composable
internal fun SnowballFlight(progress: State<Float>, entryHeight: Float, mirrored: Boolean) {
    val sheet = ImageBitmap.imageResource(R.drawable.snowball_storyboard)
    Canvas(Modifier.fillMaxSize().systemBarsPadding().scale(if (mirrored) -1f else 1f, 1f)) {
        val t = progress.value
        val impact = TRAVEL_MS.toFloat() / SNOWBALL_DURATION_MS
        val travel = (t / impact).coerceAtMost(1f)
        val splash = ((t - impact) / (1f - impact)).coerceIn(0f, 1f)
        val column = if (t < impact) (travel * 4).toInt().coerceAtMost(3) else
            when {
                splash < .13f -> 0
                splash < .3f -> 1
                splash < .54f -> 2
                else -> 3
            }
        val cell = if (t < impact) flightCells[column] else splashCells[column]
        val diameter = minOf(82.dp.toPx(), size.width * .22f, size.height * .18f) * .4489f
        val scale = diameter * (.42f + .58f * travel) / cell.diameter
        val x = size.width * travel
        val y = size.height * (entryHeight - .36f * travel * (1f - travel))
        val cropWidth = cell.right - cell.left
        val width = (cropWidth * scale).roundToInt()
        drawImage(
            image = sheet,
            srcOffset = IntOffset(cell.left, if (t < impact) 0 else 362),
            srcSize = IntSize(cropWidth, 362),
            dstOffset = IntOffset(
                x.roundToInt() - width,
                (y - cell.centerY * scale).roundToInt(),
            ),
            dstSize = IntSize(width, (362 * scale).roundToInt()),
            alpha = ((1f - splash) * 3f).coerceAtMost(1f),
        )
    }
}
