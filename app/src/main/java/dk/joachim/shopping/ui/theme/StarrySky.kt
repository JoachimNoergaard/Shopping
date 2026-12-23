package dk.joachim.shopping.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

private data class Star(val x: Float, val y: Float, val phase: Float, val pulses: Int)

@Composable
internal fun StarrySky(padding: PaddingValues) {
    val style = LocalThemeSpec.current.sceneStyle
    val colors = LocalSceneColors.current
    val target = LocalSeasonalTarget.current
    val stars = remember(target, style) {
        val random = Random(24)
        List(style["starCount"].toInt().coerceAtMost(if (target.preview) 24 else 500)) {
            Star(random.nextFloat(), random.nextFloat(), random.nextFloat() * 6.283f, random.nextInt(2, 6))
        }
    }
    val background = androidx.compose.material3.MaterialTheme.colorScheme.background
    val time by rememberInfiniteTransition(label = "Starry sky").animateFloat(
        0f, 1f, infiniteRepeatable(tween(style["twinkleMs"].toInt(), easing = LinearEasing)), label = "Twinkle",
    )
    Canvas(Modifier.fillMaxSize().padding(padding)) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        drawRect(background)
        val brightness = if (target.preview) 1f else style["starOpacity"]
        val starSize = style["starScale"]
        stars.forEachIndexed { index, star ->
            val at = Offset(w * star.x, h * star.y)
            val pulse = .5f + .5f * sin(time * 6.283185f * star.pulses + star.phase)
            val light = if (index % 3 == 0) colors.getValue("starGold") else colors.getValue("starIce")
            val color = light.copy(alpha = (.24f + .7f * pulse) * brightness)
            drawCircle(color, ((.55f + .7f * pulse) * starSize).dp.toPx(), at)
            if (index % 5 == 0) {
                val ray = ((1f + 3.5f * pulse * pulse) * starSize).dp.toPx()
                drawCircle(light.copy(alpha = .1f * pulse * brightness), ray * 1.4f, at)
                drawLine(color, at - Offset(0f, ray), at + Offset(0f, ray), .85.dp.toPx())
                drawLine(color, at - Offset(ray * .75f, 0f), at + Offset(ray * .75f, 0f), .85.dp.toPx())
            }
        }
        }
}
