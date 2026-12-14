package com.aurikqq.planify

import java.time.LocalDate

const val SUMMARY_TODAY_INDEX = Int.MAX_VALUE / 2

fun summaryDate(today: LocalDate, index: Int): LocalDate =
    today.plusDays(index.toLong() - SUMMARY_TODAY_INDEX.toLong())

fun summaryPlans(date: LocalDate, today: LocalDate, stored: String, history: String?): String =
    if (date.isBefore(today)) history ?: stored else stored.ifBlank { history ?: "" }

fun summaryCurveOffset(y: Float, height: Float, lag: Float, amplitude: Float): Float {
    if (height <= 0f) return 0f
    val progress = ((y - lag) / height - 0.25f) / 0.5f
    if (progress <= 0f || progress >= 1f) return 0f
    return amplitude * ((1.0 - kotlin.math.cos(2.0 * Math.PI * progress)) / 2.0).toFloat()
}

fun summaryScrollMovement(previousIndex: Int, previousOffset: Int, previousSize: Int,
                          index: Int, offset: Int, size: Int): Float = when (index - previousIndex) {
    0 -> (previousOffset - offset).toFloat()
    1 -> if (previousSize > 0) (previousOffset - previousSize - offset).toFloat() else 0f
    -1 -> if (size > 0) (previousOffset + size - offset).toFloat() else 0f
    else -> 0f
}
