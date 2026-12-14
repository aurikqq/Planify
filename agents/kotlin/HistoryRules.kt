package com.aurikqq.planify

fun upsertHistory(history: List<Pair<String, String>>, date: String, plans: String): List<Pair<String, String>> {
    var found = false
    val result = history.mapNotNull { entry ->
        if (entry.second != date) entry
        else if (!found) {
            found = true
            plans to date
        } else null
    }.toMutableList()
    if (!found) result.add(plans to date)
    return result
}
