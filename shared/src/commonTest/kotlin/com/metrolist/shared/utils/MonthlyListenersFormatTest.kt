package com.metrolist.shared.utils

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MonthlyListenersFormatTest {
    @Test
    fun bareCountIsPreserved() {
        assertEquals("1,234,567", monthlyListenersCount("1,234,567"))
        assertEquals("42", monthlyListenersCount("42"))
    }

    @Test
    fun originalUnitIsKeptVerbatim() {
        assertEquals("220 mln", monthlyListenersCount("220 mln monthly audience"))
        assertEquals("220Mln", monthlyListenersCount("220Mln monthly audience"))
        assertEquals("1,81 Mln", monthlyListenersCount("1,81 Mln monthly audience"))
        assertEquals("42K", monthlyListenersCount("42K listeners"))
        assertEquals("29.1M", monthlyListenersCount("29.1M monthly audience"))
    }

    @Test
    fun fullCountDropsSourceLanguageLabel() {
        assertEquals("1,234,567", monthlyListenersCount("1,234,567 listeners"))
        assertEquals("42", monthlyListenersCount("42 listeners"))
    }

    @Test
    fun localizedDigitsAndSeparatorsArePreserved() {
        assertEquals("١٢٣", monthlyListenersCount("١٢٣ مستمعًا"))
        assertEquals("۱۲۳٬۴۵۶", monthlyListenersCount("۱۲۳٬۴۵۶ شنونده"))
        assertEquals("١٫٢ مليون", monthlyListenersCount("١٫٢ مليون مستمع"))
        assertEquals("1\u202f234", monthlyListenersCount("1\u202f234 auditeurs"))
        assertEquals("१२३", monthlyListenersCount("१२३ श्रोता"))
        assertEquals("42 Monatliche Zuhörer", monthlyAudienceText("42 listeners", "Monatliche Zuhörer"))
        assertEquals("12", monthlyListenersCount("12 monthly listeners"))
        assertEquals("12万", monthlyListenersCount("12万位听众"))
    }

    @Test
    fun missingOrNonNumericValuesReturnNull() {
        assertNull(monthlyListenersCount(null))
        assertNull(monthlyListenersCount(""))
        assertNull(monthlyListenersCount("   "))
        assertNull(monthlyListenersCount("N/A"))
        assertNull(monthlyListenersCount("unknown"))
    }

    @Test
    fun audienceTextAppendsLocalizedLabel() {
        assertEquals("42 monthly audience", monthlyAudienceText("42", "monthly audience"))
        assertEquals("220 mln monthly audience", monthlyAudienceText("220 mln monthly audience", "monthly audience"))
        assertEquals("42K monthly audience", monthlyAudienceText("42K listeners", "monthly audience"))
        assertEquals("29.1M monthly audience", monthlyAudienceText("29.1M monthly audience", "monthly audience"))
    }

    @Test
    fun audienceTextReturnsNullWhenCountIsMissing() {
        assertNull(monthlyAudienceText(null, "monthly audience"))
        assertNull(monthlyAudienceText("", "monthly audience"))
        assertNull(monthlyAudienceText("not a number", "monthly audience"))
    }
}
