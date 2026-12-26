package com.aurikqq.planify

import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerFormatter
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val russianYearSuffix = Regex("""(?<=\p{Nd})\p{Zs}+г\.""")

internal fun LocalDate.formatDateLabel(formatter: DateTimeFormatter): String =
    format(formatter).replace(russianYearSuffix, "")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberDatePickerLabelFormatter(): DatePickerFormatter = remember {
    val localized = DatePickerDefaults.dateFormatter()
    object : DatePickerFormatter by localized {
        override fun formatDate(dateMillis: Long?, locale: Locale, forContentDescription: Boolean): String? =
            localized.formatDate(dateMillis, locale, forContentDescription)?.replace(russianYearSuffix, "")
    }
}
