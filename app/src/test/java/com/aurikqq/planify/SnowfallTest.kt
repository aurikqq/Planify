package com.aurikqq.planify

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class SnowfallTest {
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
