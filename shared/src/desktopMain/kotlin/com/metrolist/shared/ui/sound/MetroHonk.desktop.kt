/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.sound

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.io.ByteArrayInputStream
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.concurrent.thread

@Composable
internal actual fun rememberMetroHonk(): () -> Unit =
    remember {
        {
            thread(isDaemon = true, name = "MetroHonkDesktop") {
                runCatching {
                    val pcm = MetroSoundSynthesizer.pcmData
                    val format = AudioFormat(MetroSoundSynthesizer.SAMPLE_RATE.toFloat(), 16, 1, true, false)
                    val audioStream = AudioInputStream(ByteArrayInputStream(pcm), format, (pcm.size / 2).toLong())
                    val clip = AudioSystem.getClip()
                    clip.open(audioStream)
                    clip.start()
                }
            }
        }
    }
