package dk.joachim.shopping.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

internal val defaultCustomStyle = SceneStyle(
    mode = PaletteMode.System, bottomSizeDp = 112f, insetDp = 12f, groundDp = 40f,
    bottomCycles = 1f, flightScale = 1f, direction = FlightDirection.Alternate,
    entryHeights = listOf(.25f, .45f, .65f), pathScale = 1f,
    autoPlay = true, tapToPlay = true, effects = emptyMap(),
)

@Serializable
data class SpriteGrid(
    val width: Int,
    val height: Int,
    val columns: Int = 1,
    val rows: Int = 1,
    val frames: Int = columns * rows,
    val cycles: Float = 1f,
    val opacity: Float = 1f,
    val repeatX: Boolean = false,
    val splitEntry: Float = 0f,
    val entryDelay: Float = 0f,
    val centerY: Float? = null,
    val lift: Float = .25f,
    val path: List<FlightPoint> = emptyList(),
) {
    internal fun validate() {
        require(width in 1..4096 && height in 1..4096)
        require(columns in 1..64 && rows in 1..64 && frames in 1..minOf(256, columns * rows))
        require(splitEntry in 0f..0.5f && entryDelay in 0f..(1f - 2f * splitEntry))
        require(centerY == null || centerY in 0f..1f)
        require(width % columns == 0 && height % rows == 0)
        require(cycles in 0f..60f && opacity in 0f..1f && lift in 0f..1f)
    }

    internal val aspect get() = (width / columns).toFloat() / (height / rows)

    internal fun tileWidth(depth: Float) = (depth * aspect).roundToInt().coerceAtLeast(1)

    internal fun origin(progress: Float): IntOffset {
        val frame = (cycleProgress(progress, cycles) * frames).toInt().coerceIn(0, frames - 1)
        return IntOffset(frame % columns * (width / columns), frame / columns * (height / rows))
    }
}

private fun DrawScope.sprite(grid: SpriteGrid, image: ImageBitmap, progress: Float, rect: Rect) {
    drawImage(
        image, grid.origin(progress), IntSize(grid.width / grid.columns, grid.height / grid.rows),
        IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
        IntSize(rect.width.roundToInt().coerceAtLeast(1), rect.height.roundToInt().coerceAtLeast(1)),
        alpha = grid.opacity,
    )
}

// Move each half of a paired sprite from its own screen edge and back.
internal fun SpriteGrid.entryOffset(progress: Float, distance: Float): Float {
    if (splitEntry == 0f) return 0f
    val remaining = 1f - (minOf((progress - entryDelay).coerceAtLeast(0f), 1f - progress) / splitEntry).coerceIn(0f, 1f)
    return distance * remaining * remaining
}


// Follow a pass that finishes beyond the left edge, keeping both runners together.
internal fun SpriteGrid.chaseLeft(progress: Float, path: List<FlightPoint>): Boolean =
    splitEntry > 0f && progress >= 1f - splitEntry && path.isNotEmpty() && path.last().x == null

private fun DrawScope.drawPlayers(
    bottom: SpriteGrid, decoration: ImageBitmap, hit: Rect, progress: Float, style: SceneStyle,
    path: List<FlightPoint> = emptyList(),
) {
    val pose = cycleProgress(progress, style.bottomCycles)
    if (bottom.splitEntry == 0f) {
        sprite(bottom, decoration, pose, hit)
    } else if (bottom.chaseLeft(progress, path)) {
        val runners = hit.translate(Offset(-bottom.entryOffset(progress, hit.right), 0f))
        clipRect(right = runners.center.x) { sprite(bottom, decoration, pose, runners) }
        clipRect(left = runners.center.x, right = runners.right) {
            // The right runner faces outwards in the exit frames.
            val pivot = Offset(runners.center.x + runners.width / 4f, runners.center.y)
            scale(-1f, 1f, pivot = pivot) { sprite(bottom, decoration, pose, runners) }
        }
    } else {
        val left = hit.translate(Offset(-bottom.entryOffset(progress, hit.center.x), 0f))
        val right = hit.translate(Offset(bottom.entryOffset(progress, size.width - hit.center.x), 0f))
        clipRect(right = left.center.x) { sprite(bottom, decoration, pose, left) }
        clipRect(left = right.center.x) { sprite(bottom, decoration, pose, right) }
    }
}

private fun DrawScope.drawPass(
    flight: SpriteGrid, moving: ImageBitmap, hit: Rect, progress: Float, style: SceneStyle,
) {
    val height = hit.height * style.flightScale
    val width = height * flight.aspect
    val center = flight.path.positionAt(progress, hit, width / 2)
    val topLeft = center - Offset(width / 2, height / 2)
    sprite(flight, moving, progress, Rect(topLeft, Size(width, height)))
}

@Composable
internal fun CustomBackground(padding: PaddingValues, hasFab: Boolean) {
    val spec = LocalThemeSpec.current
    val target = LocalSeasonalTarget.current
    val style = spec.sceneStyle
    val ground = spec.sprites["ground"]
    val bottom = spec.sprites["bottom"]
    val flight = spec.sprites["flight"]?.takeIf { it.path.isNotEmpty() }
    val moving = flight?.let { themeSheet("flight") }
    val strip = ground?.let { themeSheet("ground") }
    val decoration = bottom?.let { themeSheet("bottom") }
    Canvas(Modifier.fillMaxSize().padding(padding).onGloballyPositioned {
        target.origin = it.positionInRoot()
    }) {
        val progress = if (target.flight.isRunning) target.flight.value else 0f
        val depth = minOf(style.groundDp.dp.toPx(), size.height * .25f)
        val base = Rect(0f, size.height - depth, size.width, size.height)
        if (ground != null && strip != null) {
            if (ground.repeatX) {
                val tileWidth = ground.tileWidth(depth)
                clipRect {
                    for (left in 0 until size.width.roundToInt() step tileWidth) {
                        val tile = Rect(left.toFloat(), base.top, (left + tileWidth).toFloat(), base.bottom)
                        sprite(ground, strip, progress, tile)
                    }
                }
            } else sprite(ground, strip, progress, base)
        }
        // The pitch stays behind the screen content even when the players move above it.
        if (bottom?.centerY != null && !target.preview) {
            target.bounds = base.translate(target.origin)
            return@Canvas
        }
        var hit = base
        if (bottom != null && decoration != null) {
            val inset = if (target.preview) 0f else style.insetDp.dp.toPx() + if (hasFab) 66.dp.toPx() else 0f
            val h = minOf(style.bottomSizeDp.dp.toPx(), size.height * .8f,
                (size.width - inset).coerceAtLeast(1f) / bottom.aspect)
            val w = h * bottom.aspect
            val x = if (bottom.splitEntry > 0) (size.width - inset - w) / 2 else if (target.preview) (size.width - w) / 2 else size.width - w - inset
            val y = size.height - h - depth * (ground?.lift ?: 0f)
            hit = Rect(Offset(x, y), Size(w, h))
            drawPlayers(bottom, decoration, hit, progress, style, flight?.path.orEmpty())
        }
        if (flight != null && moving != null && target.flight.isRunning) {
            drawPass(flight, moving, hit, progress, style)
        }
        target.bounds = (if (bottom != null && bottom.splitEntry > 0f) base else hit).translate(target.origin)
    }
}

@Composable
internal fun CustomFlight(progress: State<Float>, entry: Float, mirrored: Boolean, path: FlightPath) {
    val spec = LocalThemeSpec.current
    val grid = spec.sprites["flight"] ?: return
    val image = themeSheet("flight")
    if (grid.path.isNotEmpty()) {
        val bottom = spec.sprites["bottom"] ?: return
        val centerY = bottom.centerY ?: return
        val players = themeSheet("bottom")
        val style = spec.sceneStyle
        Canvas(Modifier.fillMaxSize().systemBarsPadding()) {
            val h = minOf(style.bottomSizeDp.dp.toPx(), size.height * .8f, size.width / bottom.aspect)
            val w = h * bottom.aspect
            val top = (size.height * centerY - h / 2).coerceIn(0f, size.height - h)
            val hit = Rect(Offset((size.width - w) / 2, top), Size(w, h))
            drawPlayers(bottom, players, hit, progress.value, style, grid.path)
            drawPass(grid, image, hit, progress.value, style)
        }
        return
    }
    val style = spec.sceneStyle
    Canvas(Modifier.fillMaxSize().systemBarsPadding()) {
        val t = progress.value
        val h = minOf(64.dp.toPx() * style.flightScale, size.height * .3f, size.width * .7f / grid.aspect)
        val w = h * grid.aspect
        val x = (size.width + w) * t - w
        val y = (size.height - h) * (entry + path.offset(t) * style.pathScale).coerceIn(0f, 1f)
        scale(if (mirrored) -1f else 1f, 1f, pivot = center) {
            sprite(grid, image, t, Rect(Offset(x, y), Size(w, h)))
        }
    }
}

// Coordinates and arc height are fractions of the bottom sprite. A null x
// places the sprite fully outside the left screen edge on any display.
@Serializable
data class FlightPoint(val time: Float, val x: Float?, val y: Float, val arc: Float = 0f)

internal fun List<FlightPoint>.validatePath() {
    require(size in 2..64 && first().time == 0f && last().time == 1f)
    require(zipWithNext().all { (a, b) -> a.time < b.time })
    require(all { (it.x == null || it.x in 0f..1f) && it.y in -2f..2f && it.arc in -2f..2f })
}

internal fun List<FlightPoint>.positionAt(t: Float, anchor: Rect, radius: Float): Offset {
    val end = indexOfFirst { it.time >= t }.coerceAtLeast(1)
    val a = this[end - 1]
    val b = this[end]
    val u = (t - a.time) / (b.time - a.time)
    fun x(point: FlightPoint) = point.x?.let { anchor.left + it * anchor.width } ?: -radius
    val y = a.y + (b.y - a.y) * u - b.arc * 4f * u * (1f - u)
    return Offset(x(a) + (x(b) - x(a)) * u, anchor.top + y * anchor.height)
}
