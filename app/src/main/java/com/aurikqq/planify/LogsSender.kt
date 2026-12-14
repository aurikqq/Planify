package com.aurikqq.planify

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

object SessionLogRecorder {
    private val started = AtomicBoolean(false)
    private val crashed = AtomicBoolean(false)
    private val pending = java.util.ArrayDeque<String>()
    private var pendingSize = 0
    @Volatile private var store: SessionLogStore? = null

    fun start(app: PlanifyApp) {
        if (!started.compareAndSet(false, true)) return
        val logStore = app.sessionLogStore
        val startTime = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            crashed.set(true)
            try {
                logStore.startSession()
                flush(logStore)
                val trace = StringWriter()
                error.printStackTrace(PrintWriter(trace))
                logStore.appendFinal("\nUncaught exception in ${thread.name}:\n$trace\n")
            } catch (_: Exception) { }
            if (previousHandler != null) previousHandler.uncaughtException(thread, error)
            else Process.killProcess(Process.myPid())
        }
        Thread({
            var process: java.lang.Process? = null
            try {
                logStore.startSession()
                store = logStore
                logStore.append("Session started: $startTime\n")
                process = ProcessBuilder(
                    "logcat", "-b", "main", "-b", "system", "-b", "crash",
                    "--pid=${Process.myPid()}", "-v", "threadtime", "-T", startTime
                ).redirectErrorStream(true).start()
                process.inputStream.bufferedReader().use { reader ->
                    reader.lineSequence().takeWhile { !crashed.get() }.forEach { line ->
                        synchronized(pending) {
                            pending.addLast(line)
                            pendingSize += line.length + 1
                            while (pendingSize > 128 * 1024) pendingSize -= pending.removeFirst().length + 1
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("SessionLogs", "Unable to collect session log", e)
            } finally {
                process?.destroy()
                flush(logStore)
            }
        }, "PlanifyLogReader").apply { isDaemon = true; start() }

        Thread({
            while (!crashed.get()) {
                try { Thread.sleep(8000) } catch (_: InterruptedException) { break }
                store?.let(::flush)
            }
        }, "PlanifyLogWriter").apply { isDaemon = true; start() }
    }

    fun setActive(value: Boolean) {
        if (!value) store?.let { log ->
            Thread({ flush(log) }, "PlanifyLogFlush").apply { isDaemon = true; start() }
        }
    }

    @Synchronized
    private fun flush(log: SessionLogStore) {
        val text = synchronized(pending) {
            if (pending.isEmpty()) return
            val lines = pending.joinToString("\n", postfix = "\n")
            pending.clear()
            pendingSize = 0
            lines
        }
        try { log.append(text) } catch (e: Exception) {
            Log.w("SessionLogs", "Unable to write session log", e)
        }
    }
}

class LogsSenderActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = (applicationContext as PlanifyApp).sessionLogStore
                val file = File(cacheDir, "logcat.txt")
                if (!store.copyPreviousTo(file)) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@LogsSenderActivity, R.string.logs_no_previous, Toast.LENGTH_LONG).show()
                        finish()
                    }
                    return@launch
                }
                val uri = FileProvider.getUriForFile(this@LogsSenderActivity, "$packageName.provider", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                withContext(Dispatchers.Main) {
                    startActivity(Intent.createChooser(send, getString(R.string.logs_shortcut_short_label)))
                    finish()
                }
            } catch (e: Exception) {
                Log.e("SessionLogs", "Unable to share previous logs", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@LogsSenderActivity, R.string.logs_share_failed, Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
    }
}
