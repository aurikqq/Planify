package com.aurikqq.planify

fun main() {
    check(replaceActivityInputAtCursor("-- re\n-- other", 5, "--", "Read") == "-- Read\n-- other")
    check(replaceActivityInputAtCursor("-- re later", 5, "--", "Read") == "-- Read later")
    check(replaceActivityInputAtCursor("First\n  -- re", 13, "--", "Read") == "First\n  -- Read")
    println("Activity cursor rules passed")
}
