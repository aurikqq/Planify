package com.aurikqq.planify

import org.junit.Assert.assertEquals
import org.junit.Test

class PlansNotificationTest {
    @Test
    fun keepsPlainTextAndConvertsOnlyUnfinishedPrefixedItems() {
        val plans = "План 1\r\n  >> запись 1\r\n>>* сделано\nобычный >>* текст\n>>\n\nПлан 2"

        assertEquals(
            "План 1\n- запись 1\nобычный >>* текст\nПлан 2",
            formatNotificationPlans(plans, ">>")
        )
    }

    @Test
    fun keepsAsterisksWithoutAPrefixAndHidesAllCompletedItems() {
        assertEquals("* обычный текст", formatNotificationPlans("* обычный текст", ""))
        assertEquals("", formatNotificationPlans("--* первый\n  --* второй\n\n", "--"))
    }

    @Test
    fun trimsTheCompleteNotificationAtTheSystemLimitAndAddsAnEllipsis() {
        val introAndPlans = "Вот, что у тебя запланировано:\nплан 1\n- запись 1\n"
        val fitting = introAndPlans.padEnd(1024, 'п')

        assertEquals(fitting, limitNotificationText(fitting))
        assertEquals(fitting.take(1021) + "...", limitNotificationText(fitting + "лан"))
    }

    @Test
    fun leavesAnEmojiWholeAtTheTruncationBoundary() {
        val start = "п".repeat(1020)

        assertEquals(start + "...", limitNotificationText(start + "📅планы"))
    }
}
