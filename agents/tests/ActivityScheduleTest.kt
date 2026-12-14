package com.aurikqq.planify

fun main() {
    check(reconcileGeneratedPlans("-- Walk\n-- Other", "-- Walk", "-- Run") == "-- Run\n-- Other")
    check(reconcileGeneratedPlans("-- Walk\n-- Other", "-- Walk", null) == "-- Other")
    check(reconcileGeneratedPlans("--* Walk", "-- Walk", null) == null)
    check(reconcileGeneratedPlans("-- Walk faster", "-- Walk", null) == null)
    check(reconcileGeneratedPlans("-- Walk\n-- Walk", "-- Walk", null) == null)
    println("Activity schedule rules passed")
}
