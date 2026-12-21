package dk.joachim.shopping.ui.theme

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dk.joachim.shopping.R
import kotlin.math.sin
import kotlin.random.Random

internal val LocalSnowDepth = compositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }

@Composable
internal fun rememberSnowDepth(): State<Float> {
    val depth = remember { Animatable(0f) }
    LaunchedEffect(depth) { depth.animateTo(1f, tween(90000, easing = LinearEasing)) }
    return depth.asState()
}

private class SeasonalTarget {
    val flight = Animatable(1f)
    var origin = Offset.Zero
    var bounds = Rect.Zero
}

private val LocalSeasonalTarget = staticCompositionLocalOf { SeasonalTarget() }

internal enum class FlightPath {
    Arch, Dip, RiseThenDip, DipThenRise, Rolling;

    fun offset(progress: Float): Float {
        val angle = progress * kotlin.math.PI.toFloat()
        return when (this) {
            Arch -> -.14f * sin(angle)
            Dip -> .14f * sin(angle)
            RiseThenDip -> -.10f * sin(2f * angle)
            DipThenRise -> .10f * sin(2f * angle)
            Rolling -> -.075f * sin(3f * angle)
        }
    }
}

@Composable
internal fun SeasonalFlightHost(theme: AppTheme, content: @Composable () -> Unit) {
    val enabled = theme != AppTheme.Standard
    val target = remember(theme) { SeasonalTarget() }
    val flight = target.flight
    val entryHeights = remember { listOf(.20f, .32f, .44f, .56f, .68f) }
    var entryHeight by remember(theme) { mutableFloatStateOf(0f) }
    var snowballNumber by remember(theme) { mutableIntStateOf(0) }
    var birdsFromRight by remember(theme) { mutableStateOf(List(3) { false }) }
    var path by remember(theme) { mutableStateOf<FlightPath?>(null) }
    val tapsToFly = remember(target) { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    fun CoroutineScope.fly() {
        if (flight.isRunning) return
        launch {
            entryHeight = entryHeights.filterNot { it == entryHeight }.random()
            path = FlightPath.entries.filterNot { it == path }.random()
            if (theme == AppTheme.Winter) snowballNumber++
            if (theme == AppTheme.Spring) birdsFromRight = List(3) { Random.nextBoolean() }
            flight.snapTo(0f)
            flight.animateTo(1f, tween(theme.flightDurationMs, easing = LinearEasing))
        }
    }

    if (enabled) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(target, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch { tapsToFly.collect { fly() } }
                while (true) {
                    delay(120_000L)
                    fly()
                }
            }
        }
    }
    // Observe unhandled taps after the list and its buttons have handled input.
    val taps = if (!enabled) Modifier else Modifier.pointerInput(target) {
        awaitEachGesture {
            val down = awaitFirstDown(pass = PointerEventPass.Final)
            if (down.position in target.bounds) {
                val up = waitForUpOrCancellation(pass = PointerEventPass.Final)
                if (up != null && up.position in target.bounds) tapsToFly.tryEmit(Unit)
            }
        }
    }
    Box(Modifier.fillMaxSize().then(taps)) {
        CompositionLocalProvider(LocalSeasonalTarget provides target, content = content)
        if (enabled && flight.isRunning) {
            if (theme == AppTheme.Winter) {
                SnowballFlight(flight.asState(), entryHeight, mirrored = snowballNumber % 2 == 0)
                return@Box
            }
            val birds = if (theme == AppTheme.Spring) {
                listOf(
                    flightFrames(
                        R.drawable.bird_blue_wings_up,
                        R.drawable.bird_blue_wings_mid,
                        R.drawable.bird_blue_wings_down,
                    ),
                    flightFrames(
                        R.drawable.bird_yellow_wings_up,
                        R.drawable.bird_yellow_wings_mid,
                        R.drawable.bird_yellow_wings_down,
                    ),
                    flightFrames(
                        R.drawable.bird_pink_wings_up,
                        R.drawable.bird_pink_wings_mid,
                        R.drawable.bird_pink_wings_down,
                    ),
                )
            } else emptyList()
            val winterFrames = when (theme) {
                AppTheme.Christmas -> flightFrames(
                    R.drawable.santa_sleigh_frame_1,
                    R.drawable.santa_sleigh_frame_2,
                    R.drawable.santa_sleigh_frame_3,
                )
                AppTheme.Standard, AppTheme.Spring, AppTheme.Winter -> null
            }
            Canvas(Modifier.matchParentSize().systemBarsPadding()) {
                val t = flight.value
                val altitude = entryHeight + (path ?: FlightPath.Arch).offset(t)
                if (birds.isNotEmpty()) {
                    val intrinsic = birds.first().first().intrinsicSize
                    val scale = minOf(.198f, size.height / (9f * intrinsic.height))
                    val bird = Size(intrinsic.width * scale, intrinsic.height * scale)
                    val flockWidth = bird.width * 5.5f
                    val x = (size.width + flockWidth) * t - flockWidth
                    val y = (size.height - bird.height * 8f) * altitude
                    birds.forEachIndexed { index, frames ->
                        // Stagger the start and vary the number of wingbeats per flight.
                        val beat = t * (BIRD_CYCLES + index - 1) + index / 3f
                        val painter = frames.frameAt(beat)
                        // The yellow bird leads, with the others drifting above and below.
                        val phase = t * 12.56637f + index * 2.1f
                        val lead = when (index) {
                            0 -> .35f
                            1 -> 4.1f
                            else -> 1.1f
                        }
                        val dx = bird.width * (lead + .3f * sin(phase))
                        val dy = bird.height * (.5f + index * 3f + .4f * sin(phase * 1.3f))
                        // Mirror both the bird and its trajectory around the screen centre.
                        scale(if (birdsFromRight[index]) -1f else 1f, 1f, pivot = center) {
                            translate(x + dx, y + dy) { with(painter) { draw(bird) } }
                        }
                    }
                } else if (winterFrames != null) {
                    val frame = winterFrames.frameAt(t * BIRD_CYCLES / 4f)
                    val intrinsic = frame.intrinsicSize
                    val aspect = intrinsic.width / intrinsic.height
                    val width = minOf(size.width * .58f, intrinsic.width, size.height * .6f)
                    val height = width / aspect
                    val x = (size.width + width) * t - width
                    val y = (size.height - height) * altitude
                    translate(x, y) { with(frame) { draw(Size(width, height)) } }
                }
            }
        }
    }
}

private val AppTheme.flightDurationMs: Int
    get() = if (this == AppTheme.Winter) SNOWBALL_DURATION_MS else 4000

private const val BIRD_CYCLES = 13

private fun List<Painter>.frameAt(cycles: Float) = this[(cycles * size).toInt() % size]

@Composable
private fun flightFrames(first: Int, mid: Int, last: Int): List<Painter> {
    val middle = painterResource(mid)
    return listOf(painterResource(first), middle, painterResource(last), middle)
}

private data class Flake(val x: Float, val y: Float, val depth: Int, val phase: Float)

@Composable
internal fun SeasonalBackground(padding: PaddingValues, hasFab: Boolean = false) {
    if (LocalTheme.current == AppTheme.Standard) return
    val spring = LocalTheme.current == AppTheme.Spring
    val dark = isSystemInDarkTheme()
    val waveCycles = LocalTheme.current.flightDurationMs * .6f / 1000f
    val wave = if (spring) null else flightFrames(
        R.drawable.snowman_wave_1,
        R.drawable.snowman_wave_2,
        R.drawable.snowman_wave_3,
    )
    val resting = wave?.get(1) ?: painterResource(R.drawable.spring_tree)
    val flakes = if (spring) emptyList() else remember {
        val random = Random(25)
        List(104) { Flake(random.nextFloat(), random.nextFloat(), random.nextInt(1, 4), random.nextFloat() * 6.28f) }
    }
    val cycle = if (spring) null else rememberInfiniteTransition(label = "Snow").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(60000, easing = LinearEasing)),
        label = "Fall",
    )
    val accumulation = LocalSnowDepth.current
    val bank = remember { Path() }
    val target = LocalSeasonalTarget.current
    Canvas(Modifier.fillMaxSize().padding(padding).onGloballyPositioned {
        target.origin = it.positionInRoot()
    }) {
        val w = size.width
        val h = size.height
        if (w <= 0 || h <= 0) return@Canvas
        val time = cycle?.value ?: 0f
        for (flake in flakes) {
            val x = flake.x * w + 10.dp.toPx() * sin(time * 25.132742f + flake.phase)
            val y = ((flake.y + time * flake.depth) % 1f) * h
            drawCircle(
                Color.White.copy(alpha = if (dark) 0.17f * flake.depth else 0.34f + 0.22f * flake.depth),
                (0.75f + flake.depth * 0.64f).dp.toPx(), Offset(x, y),
            )
        }
        val ground = (if (spring) 18.dp else (12f + accumulation.value * 30f).dp).toPx().coerceAtMost(h * .12f)
        fun drift(level: Float, rise: Float, color: Color) {
            bank.reset()
            bank.moveTo(0f, h)
            bank.lineTo(0f, h - level)
            bank.cubicTo(w * .25f, h - level - rise, w * .46f, h - level + rise, w * .69f, h - level)
            bank.cubicTo(w * .83f, h - level - rise * .55f, w * .9f, h - level, w, h - level)
            bank.lineTo(w, h)
            bank.close()
            drawPath(bank, color)
        }
        if (spring) {
            drift(ground + 8.dp.toPx(), 26.dp.toPx(), if (dark) Color(0xFF245337) else Color(0xFFC6EBA8))
            drift(ground, -12.dp.toPx(), if (dark) Color(0xFF32683E) else Color(0xFFA8DA87))
        } else {
            drift(ground + 10.dp.toPx(), 25.dp.toPx(), if (dark) Color(0xFF244560) else Color(0xFFBBD8ED))
            drift(ground, -14.dp.toPx(), if (dark) Color(0xFF355975) else Color(0xFFF3FAFF))
        }
        val height = minOf(100.dp.toPx(), h * .25f, w * .27f)
        val decoration = if (wave != null && target.flight.isRunning) {
            // Start at the resting pose and wave at 0.6 cycles per second.
            wave.frameAt(target.flight.value * waveCycles + .25f)
        } else resting
        val width = height * decoration.intrinsicSize.width / decoration.intrinsicSize.height
        val inset = if (hasFab) 82.dp else 16.dp
        val left = (w - inset.toPx() - width).coerceAtLeast(0f)
        val top = h - ground - height + 6.dp.toPx()
        target.bounds = Rect(target.origin + Offset(left, top), Size(width, height))
        translate(left, top) {
            with(decoration) { draw(Size(width, height)) }
        }
        if (!spring) drift(ground * .77f, 9.dp.toPx(), if (dark) Color(0xFF41627D) else Color.White)
    }
}
