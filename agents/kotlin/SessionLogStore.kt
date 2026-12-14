package com.aurikqq.planify

import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class SessionLogStore(private val directory: File, private val maxBytes: Int = 2 * 1024 * 1024) {
    private val current = File(directory, "current.log")
    private val previous = File(directory, "previous.log")
    private var started = false
    private var finished = false

    @Synchronized
    fun startSession() {
        if (started) return
        check(directory.exists() || directory.mkdirs())
        if (current.isFile && current.length() > 0) {
            val temp = File(directory, "previous.tmp")
            current.copyTo(temp, overwrite = true)
            try {
                Files.move(temp.toPath(), previous.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), previous.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }
        current.writeText("")
        started = true
    }

    @Synchronized
    fun append(text: String) {
        if (!started) return
        RandomAccessFile(current, "rw").use { file ->
            file.seek(file.length())
            file.write(text.toByteArray(Charsets.UTF_8))
            if (file.length() > maxBytes) {
                val keep = minOf(file.length(), maxBytes.toLong() / 2).toInt()
                val tail = ByteArray(keep)
                file.seek(file.length() - keep)
                file.readFully(tail)
                val newline = tail.indexOf('\n'.code.toByte())
                val start = if (newline >= 0) newline + 1 else 0
                file.setLength(0)
                file.write(tail, start, tail.size - start)
            }
        }
    }

    @Synchronized
    fun replaceSnapshot(text: String) {
        if (!started || finished) return
        val bytes = text.toByteArray(Charsets.UTF_8)
        val offset = (bytes.size - maxBytes).coerceAtLeast(0)
        val nextLine = if (offset == 0) -1 else bytes.indexOfFirstFrom(offset, '\n'.code.toByte())
        val start = if (nextLine >= 0) nextLine + 1 else offset
        val temp = File(directory, "current.tmp")
        temp.writeBytes(bytes.copyOfRange(start, bytes.size))
        try {
            Files.move(temp.toPath(), current.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(temp.toPath(), current.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun ByteArray.indexOfFirstFrom(start: Int, value: Byte): Int {
        for (index in start until size) if (this[index] == value) return index
        return -1
    }

    @Synchronized
    fun appendFinal(text: String) {
        if (!started || finished) return
        append(text)
        finished = true
    }

    @Synchronized
    fun previousFile(): File? {
        val file = if (!started && current.isFile && current.length() > 0) current else previous
        return file.takeIf { it.isFile && it.length() > 0 }
    }

    @Synchronized
    fun copyPreviousTo(target: File): Boolean {
        val source = previousFile() ?: return false
        source.copyTo(target, overwrite = true)
        return true
    }
}
