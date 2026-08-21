package com.metrolist.shared.playback

import org.junit.Assume.assumeTrue
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine

internal fun assumeAudioOutputAvailable() {
    val format = AudioFormat(8_000f, 16, 1, true, false)
    assumeTrue(
        "Audio output is unavailable in this environment",
        AudioSystem.isLineSupported(DataLine.Info(SourceDataLine::class.java, format)),
    )
}
