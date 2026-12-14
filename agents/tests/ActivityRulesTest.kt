package com.aurikqq.planify

import java.time.LocalDate

fun main() {
    val weekdays = ActivityDefinition("1", "Read", listOf(1, 2, 3, 4, 5), emptyList(), "2026-11-28")
    check(!activityOccursOn(weekdays, LocalDate.parse("2026-11-29")))
    check(activityOccursOn(weekdays, LocalDate.parse("2026-11-30")))
    check(!activityOccursOn(weekdays, LocalDate.parse("2026-11-27")))
    val month = ActivityDefinition("2", "Pay", emptyList(), listOf(1, 31), "2026-11-28")
    check(activityOccursOn(month, LocalDate.parse("2026-12-01")))
    check(!activityOccursOn(month, LocalDate.parse("2026-12-02")))
    check(activitySuggestions(listOf(weekdays, month), "-- re", "--").map { it.title } == listOf("Read"))
    check(replaceActivityInput("Earlier\n-- re", "--", "Read") == "Earlier\n-- Read")
    check(activitySuggestions(listOf(weekdays), "-- ", "--").isEmpty())
    val result = addActivityLines("-- Manual\n\nOther", "--", listOf(weekdays, month), emptySet())
    check(result.first == "-- Manual\n\nOther\n-- Read\n-- Pay")
    check(addActivityLines(result.first, "--", listOf(weekdays, month), result.second).first == result.first)
    check(addActivityLines("--* Read", "--", listOf(weekdays), emptySet()).first == "--* Read")
    check(addActivityLines("", "--", listOf(weekdays), setOf("1")).first == "")
    println("Activity rules passed")
}
