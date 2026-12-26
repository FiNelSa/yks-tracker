package com.example.yks.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class StringsTest {
    @Test
    fun noEnglishTextHasTwoTurkishTranslations() {
        val clashes = TR_PAIRS.groupBy({ it.first }, { it.second }).filterValues { it.size > 1 }
        assertEquals(emptyMap<String, List<String>>(), clashes)
    }

    @Test
    fun turkishTextIsCapitalisedWithTurkishRules() {
        assertEquals("GERİ SAYIM", "Geri sayım".uppercase(Lang.TR.locale))
        assertEquals("SETTINGS", "Settings".uppercase(Lang.EN.locale))
    }
}
