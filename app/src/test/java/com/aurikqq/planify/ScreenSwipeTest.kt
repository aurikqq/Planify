package com.aurikqq.planify

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenSwipeTest {
    @Test
    fun slowDragCommitsOnlyPastTheDistanceThreshold() {
        assertFalse(shouldCompleteSwipe(100f, 400f, 0f, 16f, 420f))
        assertTrue(shouldCompleteSwipe(150f, 400f, 0f, 16f, 420f))
    }

    @Test
    fun quickFlickCommitsAfterTheMinimumButReversalCancels() {
        assertFalse(shouldCompleteSwipe(12f, 400f, 500f, 16f, 420f))
        assertTrue(shouldCompleteSwipe(40f, 400f, 500f, 16f, 420f))
        assertFalse(shouldCompleteSwipe(200f, 400f, -500f, 16f, 420f))
    }
}
