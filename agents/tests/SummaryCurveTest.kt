package com.aurikqq.planify

fun main() {
    check(summaryCurveOffset(0f, 100f, 0f, 20f) == 0f)
    check(summaryCurveOffset(20f, 100f, 0f, 20f) == 0f)
    check(kotlin.math.abs(summaryCurveOffset(50f, 100f, 0f, 20f) - 20f) < 0.001f)
    check(kotlin.math.abs(summaryCurveOffset(80f, 100f, 0f, 20f)) < 0.001f)
    check(summaryCurveOffset(100f, 100f, 0f, 20f) == 0f)
    check(summaryCurveOffset(60f, 100f, 10f, 20f) > summaryCurveOffset(60f, 100f, 0f, 20f))
    println("Summary curve tests passed")
}
