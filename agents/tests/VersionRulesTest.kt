package com.aurikqq.planify

fun main() {
    check(!isNewVersionAvailable("2.1.0", "1.9.9"))
    check(isNewVersionAvailable("1.0", "1.0.1"))
    check(!isNewVersionAvailable("1.0.0", "1.0.0-beta"))
    check(isNewVersionAvailable("1.0.0-beta", "1.0.0"))
    check(!isNewVersionAvailable("1.0.0", "invalid"))
    println("Version rules passed")
}
