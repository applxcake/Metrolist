/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.sound

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MetroSoundSynthesizerTest {
    @Test
    fun generatesValidPcmData() {
        val pcm = MetroSoundSynthesizer.pcmData
        assertEquals(MetroSoundSynthesizer.SAMPLE_RATE, 22050)
        assertTrue(pcm.isNotEmpty(), "PCM buffer should not be empty")
        assertEquals(0, pcm.size % 2, "PCM 16-bit audio must have even number of bytes")

        var nonZeroCount = 0
        for (i in pcm.indices step 2) {
            val sample = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)).toShort()
            if (sample != 0.toShort()) {
                nonZeroCount++
            }
        }
        assertTrue(nonZeroCount > pcm.size / 4, "Synthesized audio should contain non-silent samples")
    }
}
