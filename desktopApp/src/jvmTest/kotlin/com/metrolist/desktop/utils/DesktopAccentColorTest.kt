package com.metrolist.desktop.utils

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.ui.theme.DefaultThemeColor
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopAccentColorTest {
    @Test
    fun absentOrInaccessibleAccentKeepsConfiguredColor() {
        assertEquals(DefaultThemeColor, resolveDesktopSeedColor(DefaultThemeColor, true) { error("missing value") })
        val custom = Color.Red
        assertEquals(custom, resolveDesktopSeedColor(custom, true) { error("must not query") })
        assertEquals(DefaultThemeColor, resolveDesktopSeedColor(DefaultThemeColor, false) { error("must not query") })
        assertEquals(Color(0xff123456), resolveDesktopSeedColor(DefaultThemeColor, true) { 0xff563412.toInt() })
    }
}
