package com.aurikqq.planify

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.LocalDate
import java.time.Month
import java.util.concurrent.ThreadLocalRandom
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin


internal fun snowMotionStep(elapsedNanos: Long): Float =
    elapsedNanos.coerceIn(0L, 32_000_000L) * (32f * 60f / 1_000_000_000f)

internal val LocalSnowfallCovered = compositionLocalOf { mutableStateOf(false) }

internal val LocalSeasonalEffects = compositionLocalOf { false }

internal fun isHolidaySeason(date: LocalDate): Boolean =
    date.month == Month.DECEMBER || (date.month == Month.JANUARY && date.dayOfMonth <= 14)

@Composable
internal fun SnowfallBackground(modifier: Modifier, topClearance: Dp, overlay: Boolean = false) {
    if (!LocalSeasonalEffects.current || (!overlay && LocalSnowfallCovered.current.value)) return
    var snowflakesState by remember {
        mutableStateOf(SnowflakesState(IntSize.Zero))
    }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snowflakesState.tickNanos = -1
            while (true) {
                withFrameNanos { newTick ->
                    if (snowflakesState.tickNanos < 0) {
                        snowflakesState.tickNanos = newTick
                        return@withFrameNanos
                    }

                    val state = snowflakesState
                    val step = snowMotionStep(newTick - state.tickNanos)
                    state.tickNanos = newTick
                    state.advance(step)
                }
            }
        }
    }

    Spacer(
        modifier
            .onSizeChanged { viewport ->
                val simulation = snowfallSimulationSize(snowflakesState.canvasSize, viewport)
                if (simulation != snowflakesState.canvasSize) snowflakesState = SnowflakesState(simulation)
            }
            .clipToBounds()
            .drawBehind {
                clipRect(top = topClearance.toPx().coerceAtMost(size.height)) {
                    snowflakesState.draw(drawContext.canvas)
                }
            }
    )
}

fun ClosedRange<Float>.random() =
    ThreadLocalRandom.current().nextFloat() * (endInclusive - start) + start

fun Float.random() =
    ThreadLocalRandom.current().nextFloat() * this

fun Int.random() =
    ThreadLocalRandom.current().nextInt(this)

fun IntSize.randomPosition() =
    Offset(width.random().toFloat(), height.random().toFloat())

private const val snowflakeDensity = 0.0135
private val incrementRange = 0.05f..0.07f
private val sizeRange = 5.0f..8.0f
private const val angleSeed = 25.0f
private val angleSeedRange = -angleSeed..angleSeed
private const val angleRange = 0.1f
private const val angleDivisor = 10000.0f
// Keep simulating behind an occluded viewport when the keyboard reduces its height.
internal fun snowfallSimulationSize(previous: IntSize, viewport: IntSize): IntSize = when {
    viewport.width <= 0 || viewport.height <= 0 -> previous
    previous.width != viewport.width -> viewport
    else -> IntSize(viewport.width, maxOf(previous.height, viewport.height))
}

internal class SnowflakesState(val canvasSize: IntSize) {
    var tickNanos = -1L
    val snowflakes = createSnowflakes(canvasSize)

    private var frame by mutableIntStateOf(0)

    fun advance(step: Float) {
        for (i in snowflakes.indices) snowflakes[i].update(step)
        frame++
    }

    fun draw(canvas: Canvas) {
        // Only the drawing phase observes the simulation clock.
        frame
        for (i in snowflakes.indices) snowflakes[i].draw(canvas)
    }

    companion object {

        private fun createSnowflakes(canvasSize: IntSize): List<Snowflake> {
            val canvasArea = canvasSize.width * canvasSize.height
            val normalizedDensity = snowflakeDensity.coerceIn(0.0..1.0) / 500.0
            val snowflakesCount = (canvasArea * normalizedDensity).roundToInt()

            return List(snowflakesCount) {
                Snowflake(
                    incrementFactor = incrementRange.random(),
                    size = sizeRange.random(),
                    canvasSize = canvasSize,
                    position = canvasSize.randomPosition(),
                    angle = angleSeed.random() / angleSeed * angleRange + (PI / 2.0) - (angleRange / 2.0)
                )
            }
        }
    }
}

internal class Snowflake(
    private val incrementFactor: Float,
    private val size: Float,
    private val canvasSize: IntSize,
    position: Offset,
    angle: Double
) {

    private var position = position
    private var dx = cos(angle)
    private var dy = sin(angle)
    private val paint = Paint().apply {
        isAntiAlias = true
        color = Color.White
        style = PaintingStyle.Fill
        alpha = incrementFactor * 10
    }

    fun update(step: Float) {
        val increment = incrementFactor * step
        position = Offset(position.x + (increment * dx).toFloat(), position.y + (increment * dy).toFloat())
        // The random rotation is bounded by 0.0025 rad. Rotate the unit vector
        // directly, retaining the fourth-order term to avoid drift over long sessions.
        val delta = angleSeedRange.random().toDouble() / angleDivisor
        val squared = delta * delta
        val cosine = 1.0 - squared * (0.5 - squared / 24.0)
        val sine = delta * (1.0 - squared / 6.0)
        val nextX = dx * cosine - dy * sine
        dy = dx * sine + dy * cosine
        dx = nextX

        if (position.y > canvasSize.height + size) {
            position = Offset(position.x, -size)
        }
    }

    fun draw(canvas: Canvas) {
        canvas.drawCircle(position, size, paint)
    }
}
