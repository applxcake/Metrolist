package com.metrolist.shared.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ThemeSeedColorTest {
    @Test
    fun legacySignedArgbSeedKeepsItsRgbValue() {
        assertEquals(Color(0xFF336699.toInt()), parseThemeSeedColor(-13_408_615L))
    }

    @Test
    fun malformedSeedValuesRemainFinite() {
        listOf(Long.MIN_VALUE, Long.MAX_VALUE).forEach { value ->
            val color = parseThemeSeedColor(value)
            assertFalse(color.red.isNaN())
            assertFalse(color.green.isNaN())
            assertFalse(color.blue.isNaN())
        }
    }
}
