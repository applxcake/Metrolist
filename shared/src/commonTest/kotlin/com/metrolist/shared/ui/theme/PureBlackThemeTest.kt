package com.metrolist.shared.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PureBlackThemeTest {
    @Test
    fun blackCanvasPreservesElevatedSurfaceContrast() {
        val original = darkColorScheme()
        val result = original.pureBlack()

        assertEquals(Color.Black, result.surface)
        assertEquals(Color.Black, result.background)
        assertEquals(Color.Black, result.surfaceContainerLowest)
        listOf(
            original.surfaceContainerLow to result.surfaceContainerLow,
            original.surfaceContainer to result.surfaceContainer,
            original.surfaceContainerHigh to result.surfaceContainerHigh,
            original.surfaceContainerHighest to result.surfaceContainerHighest,
            original.surfaceVariant to result.surfaceVariant,
        ).forEach { (expected, actual) ->
            assertEquals(expected, actual)
            assertNotEquals(result.background, actual)
        }
        assertEquals(original.onSurface, result.onSurface)
        assertEquals(original.primary, result.primary)
    }
}
