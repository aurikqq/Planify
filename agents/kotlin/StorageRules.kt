package com.aurikqq.planify

import java.security.MessageDigest

fun storageFingerprint(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

fun togglePlanLine(line: String, prefix: String): String {
    if (prefix.isEmpty()) return line
    val body = line.trimStart()
    if (!body.startsWith(prefix)) return line
    val leading = line.take(line.length - body.length)
    val content = body.removePrefix(prefix)
    return leading + prefix + if (content.startsWith("*")) content.drop(1) else "*$content"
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
            previousRemote[id] == fingerprint(here) -> if (there != null) put(id, there)
            else -> put(id, here)
        }
    }
}
