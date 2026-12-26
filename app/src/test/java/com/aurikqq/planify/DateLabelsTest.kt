package com.aurikqq.planify

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class DateLabelsTest {
    private val date = LocalDate.of(2026, 11, 1)

    @Test
    fun russianDatesShowTheYearWithoutItsAbbreviation() {
        val russian = Locale.forLanguageTag("ru-RU")
        val localized = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(russian)
        assertEquals("1 ноября 2026", date.formatDateLabel(localized))

        for (space in listOf(" ", "\u00A0", "\u202F")) {
            val formatter = DateTimeFormatter.ofPattern("d MMMM y${space}'г.', EEEE", russian)
            assertEquals("1 ноября 2026, воскресенье", date.formatDateLabel(formatter))
        }
    }

    @Test
    fun englishDateKeepsItsLocalizedFormat() {
        val english = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.US)
        assertEquals(date.format(english), date.formatDateLabel(english))
    }
}
