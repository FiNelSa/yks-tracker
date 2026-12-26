package com.example.yks.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.GregorianCalendar

class StringsTest {
    @Test
    fun noEnglishTextHasTwoTurkishTranslations() {
        val clashes = TR_PAIRS.groupBy({ it.first }, { it.second }).filterValues { it.size > 1 }
        assertEquals(emptyMap<String, List<String>>(), clashes)
    }

    @Test
    fun numbersUseTheDecimalMarkOfTheAppLanguage() {
        assertEquals("30,25", num(30.25, Lang.TR))
        assertEquals("30.25", num(30.25, Lang.EN))
    }

    @Test
    fun examDayShowsTheSameTextInEveryMonthAsBefore() {
        for (lang in Lang.values()) for (month in 0..11) {
            val ms = GregorianCalendar(2026, month, 5, 9, 7).timeInMillis
            assertEquals(SimpleDateFormat("d MMM yyyy, HH:mm", lang.locale).format(Date(ms)), examDay(ms, lang))
        }
    }

    @Test
    fun turkishTextIsCapitalisedWithTurkishRules() {
        assertEquals("GERİ SAYIM", "Geri sayım".uppercase(Lang.TR.locale))
        assertEquals("SETTINGS", "Settings".uppercase(Lang.EN.locale))
    }
}
