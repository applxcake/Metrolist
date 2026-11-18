/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.concurrent.thread

@Composable
internal actual fun rememberMetroHonk(): () -> Unit =
    remember {
        {
            thread(isDaemon = true, name = "MetroHonkAndroid") {
                runCatching {
                    val pcm = MetroSoundSynthesizer.pcmData
                    val track =
                        AudioTrack.Builder()
                            .setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                    .build(),
                            )
                            .setAudioFormat(
                                AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(MetroSoundSynthesizer.SAMPLE_RATE)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build(),
                            )
                            .setBufferSizeInBytes(pcm.size)
                            .setTransferMode(AudioTrack.MODE_STATIC)
                            .build()
                    track.write(pcm, 0, pcm.size)
                    track.play()
                }
            }
        }
    }
