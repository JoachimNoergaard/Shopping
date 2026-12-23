package dk.joachim.shopping.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// The three poses have different centres within the source sheet.
private val poseX = intArrayOf(90, 548, 1030)
private val colorY = intArrayOf(30, 342, 654)
private val sequence = intArrayOf(0, 1, 2, 1)

private fun DrawScope.leaf(sheet: ImageBitmap, row: Int, pose: Int, at: Offset, baseWidth: Float, angle: Float) {
    val width = baseWidth * .8f
    val height = width * .75f
    rotate(angle, at) {
        drawImage(
            sheet, IntOffset(poseX[pose], colorY[row]), IntSize(400, 300),
            IntOffset((at.x - width / 2).roundToInt(), (at.y - height / 2).roundToInt()),
            IntSize(width.roundToInt(), height.roundToInt()),
        )
    }
}

private data class LeafMotion(val phase: Float, val turns: Float, val lag: Float, val row: Int)

@Composable
internal fun AutumnGust(progress: State<Float>, mirrored: Boolean, number: Int, altitude: Float, path: FlightPath) {
    val style = LocalThemeSpec.current.sceneStyle
    val sheet = themeSheet("autumn_leaves")
    val motions = remember(number) {
        val colors = listOf(0, 1, 2).shuffled()
        colors.map { LeafMotion(Random.nextFloat() * 6.28f, 2f + Random.nextFloat() * 2f, Random.nextFloat() * .15f, it) }
    }
    Canvas(Modifier.fillMaxSize().systemBarsPadding()) {
        val t = progress.value
        val width = minOf(style["leafWidthDp"].dp.toPx(), size.width * .1f) * style.flightScale
        scale(if (mirrored) -1f else 1f, 1f, pivot = center) {
            motions.forEachIndexed { index, motion ->
                val travel = (t - motion.lag) / .85f
                val phase = motion.phase + travel * motion.turns * 6.283185f
                val x = travel * (size.width + 2 * width) - width
                val y = size.height * (.10f + .72f * (altitude + path.offset(t) * style.pathScale) +
                    (index - 1) * .085f + .045f * sin(phase) + .09f * t)
                val pose = sequence[((t * motion.turns + motion.phase) * 4).toInt() % 4]
                leaf(sheet, motion.row, pose, Offset(x, y), width, style["leafRotation"] * sin(phase + 1f))
            }
        }
    }
}

@Composable
internal fun AutumnBackground(padding: PaddingValues, hasFab: Boolean) {
    val target = LocalSeasonalTarget.current
    val tree = themeSheet("autumn_tree")
    val leaves = themeSheet("autumn_leaves")
    val style = LocalThemeSpec.current.sceneStyle
    val colors = LocalSceneColors.current
    val soil = remember { Path() }
    Canvas(Modifier.fillMaxSize().padding(padding).onGloballyPositioned {
        target.origin = it.positionInRoot()
    }) {
        val w = size.width
        val h = size.height
        if (w <= 0 || h <= 0) return@Canvas
        val depth = minOf(style.groundDp.dp.toPx(), h * .14f)
        soil.reset()
        soil.moveTo(0f, h - depth)
        soil.cubicTo(w * .3f, h - depth * 1.45f, w * .6f, h - depth * .65f, w, h - depth)
        soil.lineTo(w, h)
        soil.lineTo(0f, h)
        soil.close()
        drawPath(soil, colors.getValue("soil"))
        fun puddle(x: Float, y: Float, diameter: Float) {
            val water = colors.getValue("puddle")
            drawOval(water, Offset(x, y), Size(diameter, diameter * .20f))
            drawOval(water, Offset(x + diameter * .48f, y - diameter * .04f), Size(diameter * .60f, diameter * .17f))
            drawOval(colors.getValue("reflection").copy(alpha = .7f), Offset(x + diameter * .15f, y + diameter * .07f),
                Size(diameter * .31f, diameter * .035f))
        }
        if (style["puddleCount"] >= 1) puddle(w * .07f, h - depth * .68f, depth * 1.55f)
        if (style["puddleCount"] >= 2) puddle(w * .35f, h - depth * .38f, depth * 1.12f)
        for (i in 0 until style["groundLeaves"].toInt()) {
            val x = w * ((i * 37 % 97) / 97f)
            val y = h - depth * (.1f + (i * 17 % 29) / 32f)
            if (x in w * .07f..w * .25f && y < h - depth * .4f && y > h - depth * .76f) continue
            leaf(leaves, i % 3, (i / 3) % 3, Offset(x, y), depth * (.29f + .06f * (i % 4)), (i * 71 % 180).toFloat())
        }
        val side = if (target.preview) (h * .82f).roundToInt() else minOf(style.bottomSizeDp.dp.toPx(), h * .28f, w * .32f).roundToInt()
        val left = if (target.preview) (w - side) / 2 else (w - side - (style.insetDp.dp + if (hasFab) 66.dp else 0.dp).toPx()).coerceAtLeast(0f)
        val top = h - side - depth * .22f
        target.bounds = Rect(target.origin + Offset(left, top), Size(side.toFloat(), side.toFloat()))
        val frame = sequence[(target.flight.value * style.bottomCycles * 4).toInt() % 4]
        drawImage(tree, IntOffset(frame * 724, 0), IntSize(724, 724),
            IntOffset(left.roundToInt(), top.roundToInt()), IntSize(side, side))
    }
}
