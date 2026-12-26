package com.aurikqq.planify

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class SnowfallTest {
    @Test
    fun motionIsIndependentOfRefreshRateAndClampsLongPauses() {
        for (rate in listOf(60, 90, 120, 144)) {
            val distance = rate * snowMotionStep(1_000_000_000L / rate)
            assertEquals(1920f, distance, 0.01f)
        }
        assertEquals(0f, snowMotionStep(-1), 0f)
        assertEquals(snowMotionStep(32_000_000L), snowMotionStep(500_000_000L), 0f)
    }

    @Test
    fun keyboardResizeDoesNotChangeTheSnowfallSimulation() {
        val full = IntSize(1080, 2400)
        val keyboardOpen = IntSize(1080, 1520)

        assertEquals(full, snowfallSimulationSize(IntSize.Zero, full))
        assertEquals(full, snowfallSimulationSize(full, keyboardOpen))
        assertEquals(full, snowfallSimulationSize(snowfallSimulationSize(full, keyboardOpen), full))
        assertEquals(full, snowfallSimulationSize(full, IntSize.Zero))
    }

    @Test
    fun rotationAndLargerWindowUpdateSnowfallBounds() {
        val portrait = IntSize(1080, 2400)
        val landscape = IntSize(2400, 1080)
        val taller = IntSize(1080, 2600)

        assertEquals(landscape, snowfallSimulationSize(portrait, landscape))
        assertEquals(taller, snowfallSimulationSize(portrait, taller))
    }
}
