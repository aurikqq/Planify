package com.aurikqq.planify

import java.time.LocalDate

fun main() {
    val today = LocalDate.of(2026, 11, 28)
    check(summaryDate(today, SUMMARY_TODAY_INDEX) == today)
    check(summaryDate(today, SUMMARY_TODAY_INDEX - 1) == today.minusDays(1))
    check(summaryDate(today, SUMMARY_TODAY_INDEX + 1) == today.plusDays(1))
    check(summaryPlans(today.minusDays(1), today, "stored", "archived") == "archived")
    check(summaryPlans(today.minusDays(1), today, "stored", null) == "stored")
    check(summaryPlans(today, today, "current", "archived") == "current")
    check(summaryPlans(today.plusDays(1), today, "future", "archived") == "future")
    check(summaryPlans(today, today, "", "today history") == "today history")
    check(summaryPlans(today, today, "", null).isEmpty())
    println("Summary rules passed")
}
