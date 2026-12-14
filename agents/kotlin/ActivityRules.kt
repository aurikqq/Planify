package com.aurikqq.planify

import java.time.LocalDate

data class ActivityDefinition(
    val id: String,
    val title: String,
    val weekdays: List<Int>,
    val monthDays: List<Int>,
    val startDate: String,
    val workdays: Boolean = false,
    val weekends: Boolean = false,
    val evenDays: Boolean = false,
    val oddDays: Boolean = false
) {
    val hasSchedule: Boolean
        get() = weekdays.isNotEmpty() || monthDays.isNotEmpty() || workdays || weekends || evenDays || oddDays
}

fun activityOccursOn(activity: ActivityDefinition, date: LocalDate): Boolean {
    val start = runCatching { LocalDate.parse(activity.startDate) }.getOrNull() ?: return false
    return !date.isBefore(start) &&
        (date.dayOfWeek.value in activity.weekdays ||
            (activity.workdays && date.dayOfWeek.value <= 5) ||
            (activity.weekends && date.dayOfWeek.value >= 6) ||
            date.dayOfMonth in activity.monthDays ||
            (if (date.dayOfMonth % 2 == 0) activity.evenDays else activity.oddDays))
}

private fun activityInput(input: String, prefix: String): String {
    val line = input.substringAfterLast('\n').trimStart()
    return (if (prefix.isNotEmpty() && line.startsWith(prefix)) line.removePrefix(prefix) else line).trim()
}

fun activitySuggestions(activities: List<ActivityDefinition>, input: String, prefix: String): List<ActivityDefinition> {
    val query = activityInput(input, prefix)
    if (query.isBlank()) return emptyList()
    return activities.filter { it.title.startsWith(query, ignoreCase = true) && !it.title.equals(query, ignoreCase = true) }
}

fun replaceActivityInput(input: String, prefix: String, title: String): String {
    val index = input.lastIndexOf('\n')
    val previous = if (index >= 0) input.substring(0, index + 1) else ""
    val line = input.substring(index + 1)
    val leading = line.takeWhile { it.isWhitespace() }
    val marker = if (prefix.isNotEmpty() && line.trimStart().startsWith(prefix)) "$prefix " else ""
    return previous + leading + marker + title
}

fun addActivityLines(plans: String, prefix: String, activities: List<ActivityDefinition>, addedIds: Set<String>): Pair<String, Set<String>> {
    val lines = if (plans.isEmpty()) mutableListOf() else plans.lines().toMutableList()
    val added = addedIds.toMutableSet()
    activities.filter { it.id !in added }.forEach { activity ->
        val exists = lines.any { line ->
            line.trim().removePrefix(prefix).removePrefix("*").trim().equals(activity.title, ignoreCase = true)
        }
        if (!exists) lines.add("$prefix ${activity.title}".trimStart())
        added.add(activity.id)
    }
    return lines.joinToString("\n") to added
}

fun reconcileGeneratedPlans(plans: String, original: String, replacement: String?): String? {
    val lines = plans.lines().toMutableList()
    if (lines.count { it == original } != 1) return null
    val index = lines.indexOf(original)
    if (replacement == null) lines.removeAt(index) else lines[index] = replacement
    return lines.joinToString("\n")
}

fun replaceActivityInputAtCursor(input: String, cursor: Int, prefix: String, title: String): String {
    val position = cursor.coerceIn(0, input.length)
    val lineStart = input.lastIndexOf('\n', position - 1) + 1
    val typed = input.substring(lineStart, position)
    val leading = typed.takeWhile { it.isWhitespace() }
    val marker = if (prefix.isNotEmpty() && typed.trimStart().startsWith(prefix)) "$prefix " else ""
    return input.substring(0, lineStart) + leading + marker + title + input.substring(position)
}


fun activityCompletion(input: String, prefix: String, title: String): String {
    val query = activityInput(input, prefix)
    if (query.isEmpty() || !title.startsWith(query, ignoreCase = true)) return ""
    val alreadyTyped = query.length + input.takeLastWhile { it == ' ' || it == '\t' }.length
    val typed = input.takeLast(alreadyTyped)
    return if (title.startsWith(typed, ignoreCase = true)) title.drop(alreadyTyped) else ""
}


fun changeTrackedActivityLine(plans: String, original: String, renamed: String, prefix: String, remove: Boolean): String? {
    val lines = plans.lines().toMutableList()
    val checked = if (prefix.isNotEmpty() && original.startsWith(prefix))
        "$prefix*${original.removePrefix(prefix)}" else null
    val matches = lines.indices.filter { lines[it] == original || lines[it] == checked }
    if (matches.size != 1) return null
    val index = matches.single()
    val completed = lines[index] == checked
    if (remove) {
        if (completed) return null
        lines.removeAt(index)
    } else {
        lines[index] = if (completed) "$prefix*${renamed.removePrefix(prefix)}" else renamed
    }
    return lines.joinToString("\n")
}
