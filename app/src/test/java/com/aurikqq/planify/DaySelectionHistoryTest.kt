package com.aurikqq.planify

import com.aurikqq.planify.viewmodels.DaySelectionHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DaySelectionHistoryTest {
    @Test
    fun deletingTheSelectedDayReturnsToTheLastVisitedDay() {
        val history = DaySelectionHistory()
        history.onSelection("today", "friday")
        history.onSelection("friday", "wednesday")
        history.onSelection("wednesday", "monday")

        assertEquals("wednesday", history.onRemoval("monday", "monday", "today", setOf("wednesday", "friday")))
        assertEquals("friday", history.onRemoval("wednesday", "wednesday", "today", setOf("friday")))
        assertEquals("today", history.onRemoval("friday", "friday", "today", emptySet()))
    }

    @Test
    fun deletedOrUnavailableDaysAreSkippedWithoutChangingTheCurrentSelection() {
        val history = DaySelectionHistory()
        history.onSelection("today", "monday")
        history.onSelection("monday", "wednesday")
        history.onSelection("wednesday", "friday")

        assertNull(history.onRemoval("wednesday", "friday", "today", setOf("friday", "monday")))
        assertEquals("monday", history.onRemoval("friday", "friday", "today", setOf("monday")))
        history.clear()
        assertEquals("today", history.onRemoval("monday", "monday", "today", emptySet()))
    }
}
