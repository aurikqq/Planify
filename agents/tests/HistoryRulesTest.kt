package com.aurikqq.planify

fun main() {
    val history = listOf("old" to "today", "other" to "yesterday", "duplicate" to "today")
    check(upsertHistory(history, "today", "new") == listOf("new" to "today", "other" to "yesterday"))
    check(upsertHistory(history, "next", "plan").last() == ("plan" to "next"))
    println("History rules passed")
}
