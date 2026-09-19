package com.metrolist.shared.api.lyrics

import androidx.compose.ui.text.style.TextAlign
import kotlin.test.Test
import kotlin.test.assertEquals

class LyricsUtilsTest {
    @Test
    fun textAlignmentFollowsConfiguredPosition() {
        assertEquals(TextAlign.Start, LyricsUtils.textAlignment("LEFT"))
        assertEquals(TextAlign.Center, LyricsUtils.textAlignment("CENTER"))
        assertEquals(TextAlign.End, LyricsUtils.textAlignment("RIGHT"))
    }
}
