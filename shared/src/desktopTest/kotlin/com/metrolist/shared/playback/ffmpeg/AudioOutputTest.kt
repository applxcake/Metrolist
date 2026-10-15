package com.metrolist.shared.playback.ffmpeg

import javax.sound.sampled.Mixer
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertSame

class AudioOutputTest {
    private val loopback = mixer("Loopback [plughw:1,0]")
    private val hardware = mixer("Speakers [plughw:0,0]")
    private val systemDefault = mixer("ALSA playback [default]")

    @Test
    fun selectsSystemDefaultAheadOfHardwareAndLoopback() {
        assertSame(
            systemDefault,
            systemDefaultAudioMixer("Linux", null, listOf(loopback, hardware, systemDefault)) { true },
        )
    }

    @Test
    fun skipsDefaultDevicesWithoutPlaybackSupport() {
        val captureDefault = mixer("ALSA capture [default]")
        assertSame(
            systemDefault,
            systemDefaultAudioMixer("Linux", null, listOf(captureDefault, systemDefault)) { it === systemDefault },
        )
        assertNull(systemDefaultAudioMixer("Linux", null, listOf(captureDefault)) { false })
    }

    @Test
    fun preservesExplicitJavaSoundSelection() {
        assertNull(systemDefaultAudioMixer("Linux", "#Speakers", listOf(systemDefault)) { true })
    }

    @Test
    fun preservesSelectionOnOtherPlatforms() {
        for (osName in listOf("Windows 11", "Mac OS X")) {
            assertNull(systemDefaultAudioMixer(osName, null, listOf(systemDefault)) { true })
        }
    }

    @Test
    fun preservesJavaSoundFallbackWhenDefaultIsAbsent() {
        assertNull(systemDefaultAudioMixer("Linux", null, listOf(loopback, hardware)) { true })
        assertNull(systemDefaultAudioMixer("Linux", null, emptyList()) { true })
    }

    private fun mixer(name: String): Mixer.Info = object : Mixer.Info(name, "ALSA", "PCM", "1") {}
}
