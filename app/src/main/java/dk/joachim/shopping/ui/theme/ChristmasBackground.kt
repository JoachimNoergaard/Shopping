package dk.joachim.shopping.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// The six trees are unevenly spaced. Register each pose at the trunk base.
private val trunkCenters = intArrayOf(206, 561, 912, 1264, 1618, 1979)
private val frameEdges = intArrayOf(28, 377, 720, 1068, 1426, 1793, 2167)

@Composable
internal fun ChristmasBackground(padding: PaddingValues, hasFab: Boolean) {
    val style = LocalThemeSpec.current.sceneStyle
    val colors = LocalSceneColors.current
    val target = LocalSeasonalTarget.current
    val accumulation = LocalSnowDepth.current
    val bank = remember { Path() }
    val tree = themeSheet("christmas_tree")
    val background = androidx.compose.material3.MaterialTheme.colorScheme.background
    Canvas(Modifier.fillMaxSize().padding(padding).onGloballyPositioned {
        target.origin = it.positionInRoot()
    }) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
    val depth = (style.groundDp + style["growthDp"] * accumulation.value).dp.toPx().coerceAtMost(h * .14f)
        fun drift(level: Float, rise: Float, color: Color) {
            val y = h - level
            bank.reset()
            bank.moveTo(0f, h)
            bank.lineTo(0f, y)
            bank.cubicTo(w * .25f, y - rise, w * .42f, y + rise, w * .66f, y)
            bank.cubicTo(w * .8f, y - rise * .55f, w * .92f, y, w, y)
            bank.lineTo(w, h)
            bank.close()
            drawPath(bank, if (target.preview) color else lerp(background, color, style["snowbankOpacity"]))
        }
        drift(depth * 1.35f, depth * .95f, colors.getValue("groundBack"))
        drift(depth, -depth * .55f, colors.getValue("groundMiddle"))
        val side = if (target.preview) h * .82f else minOf(style.bottomSizeDp.dp.toPx(), h * .32f, w * .36f)
        val inset = style.insetDp.dp + if (hasFab) 66.dp else 0.dp
        val left = if (target.preview) (w - side) / 2 else (w - inset.toPx() - side).coerceAtLeast(0f)
        val top = h - side * .94f - depth * .85f
        target.bounds = Rect(target.origin + Offset(left, top), Size(side, side))
        val frame = if (target.flight.isRunning) {
            (target.flight.value * style.bottomCycles * trunkCenters.size).toInt() % trunkCenters.size
        } else 0
        val start = frameEdges[frame]
        val width = frameEdges[frame + 1] - start
        val scale = side / 510f
        val x = left + side / 2 - (trunkCenters[frame] - start) * scale
        drawImage(
            tree, IntOffset(start, 110), IntSize(width, 510),
            IntOffset(x.roundToInt(), top.roundToInt()), IntSize((width * scale).roundToInt(), side.roundToInt()),
            alpha = if (target.preview) 1f else style["treeOpacity"],
        )
        drift(depth * .68f, depth * .45f, colors.getValue("groundFront"))
    }
}
