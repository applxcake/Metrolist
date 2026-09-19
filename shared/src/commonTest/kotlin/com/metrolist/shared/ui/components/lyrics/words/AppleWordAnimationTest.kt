package com.metrolist.shared.ui.components.lyrics.words

import kotlin.test.Test
import kotlin.test.assertEquals

class AppleWordAnimationTest {
    @Test
    fun delayedCharactersStillFinishAtWordEnd() {
        assertEquals(0f, appleWordGrowProgress(1_399L, 1_000L, 1_500L, 400L))
        assertEquals(0.5f, appleWordGrowProgress(1_450L, 1_000L, 1_500L, 400L))
        assertEquals(1f, appleWordGrowProgress(1_500L, 1_000L, 1_500L, 400L))
    }
}
