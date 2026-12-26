package com.aurikqq.planify

import java.security.MessageDigest

private const val HEX = "0123456789abcdef"

fun storageFingerprint(value: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
    return buildString(64) {
        for (byte in digest) {
            val unsigned = byte.toInt() and 255
            append(HEX[unsigned ushr 4])
            append(HEX[unsigned and 15])
        }
    }
}

internal fun planItemContent(line: String, prefix: String): String? {
    val body = line.trimStart()
    return if (prefix.isNotEmpty() && body.startsWith(prefix)) body.drop(prefix.length) else null
}

fun togglePlanLine(line: String, prefix: String): String {
    val content = planItemContent(line, prefix) ?: return line
    val leadingWithPrefix = line.dropLast(content.length)
    return leadingWithPrefix + if (content.startsWith("*")) content.drop(1) else "*$content"
}

fun <T> mergeCloudSnapshot(
    local: Map<String, T>,
    remote: Map<String, T>,
    previousRemote: Map<String, String>,
    deletedLocally: Set<String>,
    fingerprint: (T) -> String
): Map<String, T> = buildMap {
    for (id in local.keys + remote.keys) {
        if (id in deletedLocally) continue
        val here = local[id]
        val there = remote[id]
        when {
            here == null -> if (there != null) put(id, there)
            here == there || (id in previousRemote && previousRemote[id] == fingerprint(here)) -> if (there != null) put(id, there)
            else -> put(id, here)
        }
    }
}

// Listeners may publish many keys before StateFlow collectors resume.
// Swap the pending set quickly so UI callbacks never wait for decoding or sorting.
internal class ChangedKeys {
    private var pending = mutableSetOf<String>()

    @Synchronized fun mark(key: String) {
        pending.add(key)
    }

    @Synchronized fun take(): Set<String> = pending.also { pending = mutableSetOf() }
}

internal data class HistoryIndex(
    val rows: List<Pair<String, String>>,
    val byDate: Map<java.time.LocalDate, Pair<String, String>>
) {
    fun withEdits(changes: Map<String, String>): HistoryIndex {
        if (changes.isEmpty()) return this
        fun replace(row: Pair<String, String>) = changes[row.second]?.let { it to row.second } ?: row
        return HistoryIndex(rows.map(::replace), byDate.mapValues { replace(it.value) })
    }
}

internal fun indexHistory(entries: Map<String, String>, format: java.time.format.DateTimeFormatter): HistoryIndex {
    val sorted = entries.map { (key, plans) ->
        val date = runCatching { java.time.LocalDate.parse(key.substringBefore('#'), format) }
            .getOrDefault(java.time.LocalDate.MIN)
        date to (plans to key)
    }.sortedByDescending { it.first }
    val byDate = sorted.asReversed().filter { it.first != java.time.LocalDate.MIN && '#' !in it.second.second }.toMap()
    return HistoryIndex(sorted.map { it.second }, byDate)
}
