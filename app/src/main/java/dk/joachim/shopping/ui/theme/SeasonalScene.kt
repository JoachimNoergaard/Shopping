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
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

internal val LocalSnowDepth = compositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }

@Composable
internal fun rememberSnowDepth(growthMs: Int): State<Float> {
    val depth = remember(growthMs) { Animatable(0f) }
    LaunchedEffect(depth) { depth.animateTo(1f, tween(growthMs, easing = LinearEasing)) }
    return depth.asState()
}

internal class SeasonalTarget(val preview: Boolean = false) {
    val flight = Animatable(0f)
    var origin = Offset.Zero
    var bounds = Rect.Zero
}

internal val LocalSeasonalTarget = staticCompositionLocalOf { SeasonalTarget() }

@Composable
internal fun AnimatedThemePreview(theme: AppTheme) {
    val duration = LocalThemeSpec.current.durationMs
    val target = remember(theme) { SeasonalTarget(preview = true) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(target, lifecycle, duration) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                target.flight.snapTo(0f)
                target.flight.animateTo(1f, tween(duration, easing = LinearEasing))
                delay(800L)
            }
        }
    }
    CompositionLocalProvider(LocalSeasonalTarget provides target) {
        SeasonalBackground(PaddingValues())
    }
}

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
    val spec = LocalThemeSpec.current
    val enabled = theme != AppTheme.Standard && (theme != AppTheme.Custom || spec.sprites.isNotEmpty())
    val target = remember(spec.id, spec.style, spec.sprites) { SeasonalTarget() }
    val flight = target.flight
    var flightNumber by remember(target) { mutableIntStateOf(0) }
    var entryHeight by remember(theme) { mutableFloatStateOf(0f) }
    val snowball = remember(target) { Animatable(0f) }
    var fromRight by remember(theme) { mutableStateOf(List(3) { false }) }
    var path by remember(theme) { mutableStateOf<FlightPath?>(null) }
    val tapsToFly = remember(target) { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    fun CoroutineScope.fly(manual: Boolean = false) {
        val style = spec.sceneStyle
        if (!manual && !style.autoPlay) return
        fun chooseCourse() {
            flightNumber++
            entryHeight = style.entryHeights.filterNot { it == entryHeight }.randomOrNull() ?: style.entryHeights.first()
            fromRight = List(3) {
                when (style.direction) {
                    FlightDirection.Left -> false
                    FlightDirection.Right -> true
                    FlightDirection.Random -> Random.nextBoolean()
                    FlightDirection.Alternate -> flightNumber % 2 == 0
                }
            }
        }
        if (theme == AppTheme.Winter) {
            if (!manual && snowball.isRunning) return
            // A tap can launch another snowball while the slower wave finishes.
            launch {
                snowball.snapTo(0f)
                chooseCourse()
                val duration = (style["travelMs"] + style["splashMs"]).toInt()
                snowball.animateTo(1f, tween(duration, easing = LinearEasing))
            }
        }
        if (flight.isRunning) return
        launch {
            if (theme != AppTheme.Winter) {
                chooseCourse()
                path = FlightPath.entries.filterNot { it == path }.random()
            }
            flight.snapTo(0f)
            flight.animateTo(1f, tween(spec.durationMs, easing = LinearEasing))
        }
    }

    var previousTheme by remember { mutableStateOf(spec.id) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(target, lifecycle, spec.intervalMs, spec.durationMs) {
        val changed = previousTheme != spec.id
        previousTheme = spec.id
        if (enabled) {
            var previewPending = changed
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (previewPending) {
                    previewPending = false
                    fly(manual = true)
                }
                launch { tapsToFly.collect { fly(manual = true) } }
                while (true) {
                    delay(spec.intervalMs)
                    fly()
                }
            }
        }
    }
    // Observe unhandled taps after the list and its buttons have handled input.
    val taps = if (!enabled || !spec.sceneStyle.tapToPlay) Modifier else Modifier.pointerInput(target) {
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
        if (theme == AppTheme.Winter) {
            if (snowball.isRunning) {
                SnowballFlight(snowball.asState(), entryHeight, mirrored = fromRight.first())
            }
        } else if (enabled && flight.isRunning) {
            val style = spec.sceneStyle
            if (theme == AppTheme.Custom) {
                CustomFlight(flight.asState(), entryHeight, fromRight.first(), path ?: FlightPath.Arch)
                return@Box
            }
            if (theme == AppTheme.Autumn) {
                AutumnGust(flight.asState(), fromRight.first(), flightNumber, entryHeight, path ?: FlightPath.Arch)
                return@Box
            }
            val flock = if (theme == AppTheme.Summer) {
                butterflyFrames()
            } else if (theme == AppTheme.Spring) {
                listOf(
                    flightFrames(
                        "bird_blue_wings_up",
                        "bird_blue_wings_mid",
                        "bird_blue_wings_down",
                    ),
                    flightFrames(
                        "bird_yellow_wings_up",
                        "bird_yellow_wings_mid",
                        "bird_yellow_wings_down",
                    ),
                    flightFrames(
                        "bird_pink_wings_up",
                        "bird_pink_wings_mid",
                        "bird_pink_wings_down",
                    ),
                )
            } else emptyList()
            val winterFrames = when (theme) {
                AppTheme.Christmas -> flightFrames(
                    "santa_sleigh_frame_1",
                    "santa_sleigh_frame_2",
                    "santa_sleigh_frame_3",
                )
                else -> null
            }
            Canvas(Modifier.matchParentSize().systemBarsPadding()) {
                val t = flight.value
                val altitude = entryHeight + (path ?: FlightPath.Arch).offset(t) * style.pathScale
                if (flock.isNotEmpty()) {
                    val intrinsic = flock.first().first().intrinsicSize
                    val scale = if (theme == AppTheme.Summer) {
                        minOf(26.dp.toPx(), size.height / 9f) / intrinsic.height
                    } else minOf(.198f, size.height / (9f * intrinsic.height))
                    val sprite = Size(intrinsic.width * scale, intrinsic.height * scale)
                    val drawSize = sprite * style.flightScale
                    val inset = Offset((sprite.width - drawSize.width) / 2, (sprite.height - drawSize.height) / 2)
                    val flockWidth = sprite.width * 5.5f * style["flockSpacing"]
                    val x = (size.width + flockWidth) * t - flockWidth
                    val y = (size.height - sprite.height * 8f) * altitude
                    flock.forEachIndexed { index, frames ->
                        // Stagger the start and vary the number of wingbeats per flight.
                        val beat = t * (style["wingCycles"] + index - 1) + index / 3f
                        val painter = frames.frameAt(beat)
                        // The middle sprite leads, with the others drifting above and below.
                        val phase = t * 12.56637f + index * 2.1f
                        val lead = when (index) {
                            0 -> .35f
                            1 -> 4.1f
                            else -> 1.1f
                        }
                        val dx = sprite.width * (lead * style["flockSpacing"] + .3f * sin(phase))
                        val dy = sprite.height * (.5f + index * 3f * style["flockSpacing"] + .4f * sin(phase * 1.3f))
                        // Mirror both the sprite and its trajectory around the screen centre.
                        scale(if (fromRight[index]) -1f else 1f, 1f, pivot = center) {
                            translate(x + dx + inset.x, y + dy + inset.y) { with(painter) { draw(drawSize) } }
                        }
                    }
                } else if (winterFrames != null) {
                    val frame = winterFrames.frameAt(t * style["sleighCycles"])
                    val intrinsic = frame.intrinsicSize
                    val aspect = intrinsic.width / intrinsic.height
                    val width = minOf(size.width * style["sleighWidth"] * style.flightScale, intrinsic.width, size.height * .6f)
                    val height = width / aspect
                    val x = (size.width + width) * t - width
                    val y = (size.height - height) * altitude
                    scale(if (fromRight.first()) -1f else 1f, 1f, pivot = center) {
                        translate(x, y) { with(frame) { draw(Size(width, height)) } }
                    }
                }
            }
        }
    }
}


internal fun cycleProgress(progress: Float, cycles: Float): Float {
    val position = progress * cycles
    return if (progress == 1f && cycles > 0f && position % 1f == 0f) 1f else position % 1f
}

private fun List<Painter>.frameAt(cycles: Float) = this[(cycles * size).toInt() % size]

@Composable
private fun flightFrames(first: String, mid: String, last: String): List<Painter> {
    val middle = themeFrame(mid)
    return listOf(themeFrame(first), middle, themeFrame(last), middle)
}

@Composable
private fun springTreeFrames(): List<Painter> {
    val sheet = themeSheet("spring_tree_flight")
    return remember(sheet) {
        // Keep the trunk aligned and include the bird beyond the first lower cell.
        List(8) { index ->
            val x = 56 + (index % 4) * 543
            BitmapPainter(sheet, IntOffset(x, index / 4 * 362), IntSize(minOf(502, sheet.width - x), 362))
        }
    }
}

private data class Flake(val x: Float, val y: Float, val depth: Int, val phase: Float)

@Composable
internal fun SeasonalBackground(padding: PaddingValues, hasFab: Boolean = false) {
    val spec = LocalThemeSpec.current
    if (spec.scene == AppTheme.Standard) return
    // Recreate the canvas and its animation state without resetting navigation.
    key(spec.id, spec.scene, spec.assets) {
        if (spec.hasStars) StarrySky(padding)
        SeasonalArtwork(padding, hasFab)
    }
}

@Composable
private fun SeasonalArtwork(padding: PaddingValues, hasFab: Boolean) {
    if (LocalTheme.current == AppTheme.Custom) return CustomBackground(padding, hasFab)
    if (LocalTheme.current == AppTheme.Christmas) return ChristmasBackground(padding, hasFab)
    if (LocalTheme.current == AppTheme.Autumn) return AutumnBackground(padding, hasFab)
    if (LocalTheme.current == AppTheme.Summer) return BeachBackground(padding, hasFab)
    val spring = LocalTheme.current == AppTheme.Spring
    val style = LocalThemeSpec.current.sceneStyle
    val colors = LocalSceneColors.current
    val dark = LocalThemeSpec.current.useDarkPalette(isSystemInDarkTheme())
    val wave = if (spring) null else flightFrames(
        "snowman_wave_1",
        "snowman_wave_2",
        "snowman_wave_3",
    )
    val tree = if (spring) springTreeFrames() else emptyList()
    val flakes = if (spring) emptyList() else remember(style) {
        val random = Random(25)
        List(style["snowflakeCount"].toInt()) { Flake(random.nextFloat(), random.nextFloat(), random.nextInt(1, 4), random.nextFloat() * 6.28f) }
    }
    val cycle = if (spring) null else rememberInfiniteTransition(label = "Snow").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(style["fallMs"].toInt(), easing = LinearEasing)),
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
                colors.getValue("snowflake").copy(alpha = style["flakeOpacity"] *
                    (if (dark) 0.17f * flake.depth else 0.34f + 0.22f * flake.depth)),
                ((0.75f + flake.depth * 0.64f) * style["flakeScale"]).dp.toPx(), Offset(x, y),
            )
        }
        val ground = (if (spring) style.groundDp.dp else (style.groundDp + accumulation.value * style["growthDp"]).dp).toPx().coerceAtMost(h * .12f)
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
            drift(ground + 8.dp.toPx(), 26.dp.toPx(), colors.getValue("groundBack"))
            drift(ground, -12.dp.toPx(), colors.getValue("groundFront"))
        } else {
            drift(ground + 10.dp.toPx(), 25.dp.toPx(), colors.getValue("groundBack"))
            drift(ground, -14.dp.toPx(), colors.getValue("groundMiddle"))
        }
        val height = if (target.preview) h * .70f else minOf(style.bottomSizeDp.dp.toPx(), h * .25f, w * .27f)
        val decoration = when {
            wave == null -> tree[(cycleProgress(target.flight.value, style.bottomCycles) * tree.size).toInt().coerceAtMost(tree.lastIndex)]
            target.flight.isRunning -> wave.frameAt(target.flight.value * style.bottomCycles + .25f)
            else -> wave[1]
        }
        val aspect = if (spring) 502f / 362f else decoration.intrinsicSize.width / decoration.intrinsicSize.height
        val width = height * aspect
        val inset = style.insetDp.dp + if (hasFab) 66.dp else 0.dp
        val left = if (target.preview) (w - width) / 2 else (w - inset.toPx() - width).coerceAtLeast(0f)
        val top = h - ground - height + (6f + style.bottomOffsetDp).dp.toPx()
        target.bounds = Rect(target.origin + Offset(left, top), Size(width, height))
        translate(left, top) {
            with(decoration) { draw(Size(height * intrinsicSize.width / intrinsicSize.height, height)) }
        }
        if (!spring) drift(ground * .77f, 9.dp.toPx(), colors.getValue("groundFront"))
    }
}
