package com.metrolist.shared.playback.ffmpeg

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.Mixer
import javax.sound.sampled.SourceDataLine

internal fun openAudioLine(
    format: AudioFormat,
    bufferSize: Int,
): SourceDataLine {
    val lineInfo = DataLine.Info(SourceDataLine::class.java, format)
    val mixer =
        systemDefaultAudioMixer(
            System.getProperty("os.name"),
            System.getProperty(SourceDataLine::class.java.name),
            AudioSystem.getMixerInfo().toList(),
        ) { AudioSystem.getMixer(it).isLineSupported(lineInfo) }
    val line =
        if (mixer != null) {
            AudioSystem.getMixer(mixer).getLine(lineInfo) as SourceDataLine
        } else {
            AudioSystem.getLine(lineInfo) as SourceDataLine
        }
    return line.apply { open(format, bufferSize) }
}

internal fun systemDefaultAudioMixer(
    osName: String,
    configuredLine: String?,
    mixers: List<Mixer.Info>,
    supportsPlayback: (Mixer.Info) -> Boolean,
): Mixer.Info? {
    if (!osName.equals("Linux", ignoreCase = true) || !configuredLine.isNullOrBlank()) return null
    // Unrestricted Java Sound fallback can select a loopback or null sink on Linux.
    return mixers.firstOrNull { it.name.endsWith(" [default]") && supportsPlayback(it) }
        ?: throw LineUnavailableException()
}
