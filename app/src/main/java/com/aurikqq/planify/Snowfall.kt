package com.aurikqq.planify

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.layout.onSizeChanged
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
import kotlin.time.Duration.Companion.nanoseconds

private const val baseSpeedPxAt60Fps = 4
private const val baseFrameDurationMillis = 2

internal val LocalSeasonalEffects = compositionLocalOf { false }

internal fun isHolidaySeason(date: LocalDate): Boolean =
    date.month == Month.DECEMBER || (date.month == Month.JANUARY && date.dayOfMonth <= 14)

internal fun Modifier.snowfall() = composed {
    if (!LocalSeasonalEffects.current) return@composed this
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

                    val elapsedMillis =
                        (newTick - snowflakesState.tickNanos)
                            .nanoseconds.inWholeMilliseconds
                            .coerceAtMost(32)
                    snowflakesState.tickNanos = newTick

                    snowflakesState.snowflakes.forEach {
                        it.update(elapsedMillis)
                    }
                }
            }
        }
    }

    onSizeChanged { viewport ->
        val simulation = snowfallSimulationSize(snowflakesState.canvasSize, viewport)
        if (simulation != snowflakesState.canvasSize) snowflakesState = SnowflakesState(simulation)
    }
        .clipToBounds()
        .drawWithContent {
            snowflakesState.draw(drawContext.canvas)
            drawContent()
        }
}

fun ClosedRange<Float>.random() =
    ThreadLocalRandom.current().nextFloat() * (endInclusive - start) + start

fun Float.random() =
    ThreadLocalRandom.current().nextFloat() * this

fun Int.random() =
    ThreadLocalRandom.current().nextInt(this)

fun IntSize.randomPosition() =
    Offset(width.random().toFloat(), height.random().toFloat())

private const val snowflakeDensity = 0.012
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

    fun draw(canvas: Canvas) {
        snowflakes.forEach { it.draw(canvas) }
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

private val snowflakePaint by lazy {
    Paint().apply {
        isAntiAlias = true
        color = Color.White
        style = PaintingStyle.Fill
    }
}

internal class Snowflake(
    private val incrementFactor: Float,
    private val size: Float,
    private val canvasSize: IntSize,
    position: Offset,
    angle: Double
) {

    private var position by mutableStateOf(position)
    private var angle by mutableDoubleStateOf(angle)
    private var alp = incrementFactor * 10

    fun update(elapsedMillis: Long) {
        val increment = incrementFactor * (elapsedMillis / baseFrameDurationMillis) * baseSpeedPxAt60Fps
        val xDelta = (increment * cos(angle)).toFloat()
        val yDelta = (increment * sin(angle)).toFloat()
        position = Offset(position.x + xDelta, position.y + yDelta)
        angle += angleSeedRange.random() / angleDivisor

        if (position.y > canvasSize.height + size) {
            position = Offset(position.x, -size)
        }
    }

    fun draw(canvas: Canvas) {
        canvas.drawCircle(position, size, snowflakePaint.apply { alpha = alp })
    }
}