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
    internal val parsedStart = runCatching { LocalDate.parse(startDate) }.getOrNull()
    val hasSchedule: Boolean
        get() = weekdays.isNotEmpty() || monthDays.isNotEmpty() || workdays || weekends || evenDays || oddDays
}

fun activityOccursOn(activity: ActivityDefinition, date: LocalDate): Boolean {
    val start = activity.parsedStart ?: return false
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

fun addActivityLines(
    plans: String, prefix: String, activities: List<ActivityDefinition>, addedIds: Set<String>,
    onAdded: (String, String) -> Unit = { _, _ -> }
): Pair<String, Set<String>> {
    fun titleOf(line: String) = line.trim().removePrefix(prefix).removePrefix("*").trim()
    val lines = if (plans.isEmpty()) mutableListOf() else plans.lines().toMutableList()
    val titles = lines.mapTo(java.util.TreeSet(String.CASE_INSENSITIVE_ORDER), ::titleOf)
    val added = addedIds.toMutableSet()
    for (activity in activities) {
        if (activity.id in addedIds) continue
        if (activity.title !in titles) {
            val line = "$prefix ${activity.title}".trimStart()
            lines.add(line)
            titles.add(titleOf(line))
            onAdded(activity.id, line)
        }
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
