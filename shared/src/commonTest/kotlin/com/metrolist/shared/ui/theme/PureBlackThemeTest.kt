package com.metrolist.shared.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PureBlackThemeTest {
    @Test
    fun pureBlackSetsAllSurfacesAndContainersToPitchBlack() {
        val original = darkColorScheme()
        val result = original.pureBlack()

        assertEquals(Color.Black, result.surface)
        assertEquals(Color.Black, result.background)
        assertEquals(Color.Black, result.surfaceDim)
        assertEquals(Color.Black, result.surfaceBright)
        assertEquals(Color.Black, result.surfaceContainerLowest)
        assertEquals(Color.Black, result.surfaceContainerLow)
        assertEquals(Color.Black, result.surfaceContainer)
        assertEquals(Color.Black, result.surfaceContainerHigh)
        assertEquals(Color.Black, result.surfaceContainerHighest)
        assertEquals(Color.Black, result.surfaceVariant)
        assertEquals(original.onSurface, result.onSurface)
        assertEquals(original.primary, result.primary)
    }
}
