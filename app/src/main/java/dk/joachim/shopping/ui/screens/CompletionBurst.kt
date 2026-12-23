package dk.joachim.shopping.ui.screens

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import dk.joachim.shopping.data.GroceryItem
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val hearts = listOf("❤", "♥", "❣", "💕", "💓", "💗", "💖", "💘", "💝", "💞", "💟", "💌",
    "🩷", "🧡", "💛", "💚", "💙", "🩵", "💜", "🤎", "🖤", "🩶", "🤍", "💔", "😍", "🥰", "😻", "🫶")
private val kisses = listOf("💋", "😘", "😗", "😙", "😚", "😽", "💏")

internal fun GroceryItem.completionEmojis(): List<String> {
    if (isChecked) return emptyList()
    val text = name + comment.orEmpty()
    return buildList {
        if (hearts.any { it in text }) add("❤️")
        if (kisses.any { it in text }) add("💋")
    }
}

// Each completion needs a distinct composition key, even for identical emojis.
internal class BurstEvent(val emojis: List<String>)

private data class Spark(val angle: Float, val speed: Float, val size: Float, val delay: Float, val spin: Float)

@Composable
internal fun CompletionBurst(emojis: List<String>, onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    val sparks = remember {
        List(24) { i ->
            Spark(((i + Random.nextFloat()) * PI / 12).toFloat(), .55f + Random.nextFloat() * .45f,
                20f + Random.nextFloat() * 18f, Random.nextFloat() * .14f, Random.nextFloat() * 100f - 50f)
        }
    }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1250, easing = LinearEasing))
        onFinished()
    }
    Canvas(Modifier.fillMaxSize()) {
        val canvas = drawContext.canvas.nativeCanvas
        sparks.forEachIndexed { i, spark ->
            val t = ((progress.value - spark.delay) / (1f - spark.delay)).coerceIn(0f, 1f)
            if (t == 0f) return@forEachIndexed
            val radius = spark.speed * t * (2f - t)
            val x = center.x + cos(spark.angle) * radius * size.width * .53f
            val y = center.y + (sin(spark.angle) * radius * .4f - .3f * t + .37f * t * t) * size.height
            paint.textSize = spark.size.dp.toPx() * (t * 8f).coerceAtMost(1f)
            paint.alpha = (255 * ((1f - t) * 2.5f).coerceAtMost(1f)).toInt()
            canvas.save()
            canvas.rotate(spark.spin * t, x, y)
            canvas.drawText(emojis[i % emojis.size], x, y - (paint.ascent() + paint.descent()) / 2, paint)
            canvas.restore()
        }
    }
}
