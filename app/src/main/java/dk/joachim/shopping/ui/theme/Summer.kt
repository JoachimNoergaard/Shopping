package dk.joachim.shopping.ui.theme

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun butterflyFrames(): List<List<Painter>> {
    val sheet = themeSheet("butterfly_flight")
    return remember(sheet) {
        // Align the bodies in the three poses despite uneven spacing on the sheet.
        listOf(0, 323, 644).map { y ->
            fun pose(x: Int) = BitmapPainter(sheet, IntOffset(x, y), IntSize(458, 320))
            val middle = pose(562)
            listOf(pose(115), middle, pose(1031), middle)
        }
    }
}

@Composable
internal fun BeachBackground(padding: PaddingValues, hasFab: Boolean) {
    val target = LocalSeasonalTarget.current
    val lounger = themeSheet("beach_lounger")
    val style = LocalThemeSpec.current.sceneStyle
    val colors = LocalSceneColors.current
    val tide by rememberInfiniteTransition(label = "Tide").animateFloat(
        0f, 1f, infiniteRepeatable(tween(style["tideMs"].toInt()), RepeatMode.Reverse), label = "Shore",
    )
    val shore = remember { Path() }
    Canvas(Modifier.fillMaxSize().padding(padding).onGloballyPositioned {
        target.origin = it.positionInRoot()
    }) {
        val w = size.width
        val h = size.height
        if (w <= 0 || h <= 0) return@Canvas
        val beach = minOf(style.groundDp.dp.toPx(), h * .22f)
        val water = colors.getValue("water")
        val foam = colors.getValue("foam")
        val sand = colors.getValue("sand")
        val cloudColor = colors.getValue("cloud")
        fun cloud(position: Float, lift: Float, span: Float) {
            val x = w * position + tide * 3.dp.toPx()
            val y = h - beach * (1f + lift)
            val radius = minOf(beach, w * .18f) * span
            drawOval(cloudColor, Offset(x - radius, y - radius * .21f), Size(radius * 2f, radius * .42f))
            drawCircle(cloudColor, radius * .34f, Offset(x - radius * .22f, y - radius * .21f))
            drawCircle(cloudColor, radius * .24f, Offset(x + radius * .24f, y - radius * .14f))
        }
        if (style["cloudCount"] >= 1) cloud(.09f, .29f, .21f)
        if (style["cloudCount"] >= 2) cloud(.24f, .56f, .27f)
        if (style["cloudCount"] >= 3) cloud(.37f, .18f, .15f)
        drawRect(Brush.verticalGradient(listOf(water, foam), h - beach, h),
            Offset(0f, h - beach), Size(w, beach))
        fun shoreline(y: Float, color: Color) {
            shore.reset()
            shore.moveTo(0f, y)
            shore.cubicTo(w * .2f, y - beach * .32f, w * .3f, y + beach * .16f, w * .5f, y)
            shore.cubicTo(w * .71f, y - beach * .21f, w * .84f, y + beach * .16f, w, y - beach * .08f)
            shore.lineTo(w, h)
            shore.lineTo(0f, h)
            shore.close()
            drawPath(shore, color)
        }
        val edge = h - beach * (.48f + tide * .07f)
        shoreline(edge - 3.dp.toPx(), foam)
        shoreline(edge, sand)
        for (i in 0 until style["waveCount"].toInt()) {
            val x = w * ((i * 37 % 97) / 100f) + tide * 5.dp.toPx()
            val y = h - beach * (.78f + .06f * (i % 3))
            drawLine(foam.copy(alpha = .8f), Offset(x, y), Offset(x + (5 + i % 4 * 3).dp.toPx(), y),
                1.dp.toPx(), StrokeCap.Round)
        }
        val side = if (target.preview) (h * .82f).roundToInt() else minOf(style.bottomSizeDp.dp.toPx(), h * .28f, w * .32f).roundToInt()
        val left = if (target.preview) (w - side) / 2 else (w - side - (style.insetDp.dp + if (hasFab) 66.dp else 0.dp).toPx()).coerceAtLeast(0f)
        val top = h - side - beach * .12f
        target.bounds = Rect(target.origin + Offset(left, top), Size(side.toFloat(), side.toFloat()))
        val frame = when ((cycleProgress(target.flight.value, style.bottomCycles) * 8).toInt()) {
            0 -> 0
            1, 3, 5 -> 1
            else -> 2
        }
        drawImage(lounger, IntOffset(frame * 724, 0), IntSize(724, 724),
            IntOffset(left.roundToInt(), top.roundToInt()), IntSize(side, side))
    }
}
