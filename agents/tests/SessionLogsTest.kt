package com.aurikqq.planify

import java.io.File

fun main(args: Array<String>) {
    val dir = File(args.single()).apply { mkdirs() }
    val first = SessionLogStore(dir, 1024)
    check(first.previousFile() == null)
    first.startSession()
    first.append("first launch\n")
    check(first.previousFile() == null)
    val coldShortcut = SessionLogStore(dir, 1024)
    check(coldShortcut.previousFile()?.readText() == "first launch\n")
    val second = SessionLogStore(dir, 1024)
    second.startSession()
    second.append("second launch\n")
    check(second.previousFile()?.readText() == "first launch\n")
    second.startSession()
    check(second.previousFile()?.readText() == "first launch\n")
    val crashDir = File(dir, "crash").apply { mkdirs() }
    val crash = SessionLogStore(crashDir, 1024)
    crash.startSession()
    crash.replaceSnapshot("before crash\n")
    crash.appendFinal("fatal exception\n")
    crash.replaceSnapshot("stale snapshot\n")
    check(File(crashDir, "current.log").readText() == "before crash\nfatal exception\n")
    val bounded = SessionLogStore(File(dir, "bounded").apply { mkdirs() }, 120)
    bounded.startSession()
    repeat(25) { bounded.append("entry-${it.toString().padStart(2, '0')}\n") }
    val boundedText = File(dir, "bounded/current.log").readText()
    check(boundedText.length <= 120 && boundedText.contains("entry-24"))
    println("Session log tests passed")
}
