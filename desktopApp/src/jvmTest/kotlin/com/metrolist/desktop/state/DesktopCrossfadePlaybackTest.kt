package com.metrolist.desktop.state

import com.metrolist.desktop.state.playback.DesktopQueueTransitions
import com.metrolist.desktop.state.playback.DesktopVideoLifecycle
import com.metrolist.desktop.state.playback.DesktopVideoPlaybackStatus
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.ffmpeg.AudioRenderer
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.russhwolf.settings.PropertiesSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayInputStream
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.util.Properties
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopCrossfadePlaybackTest {
    @Test
    fun pausedPreloadKeepsItsIntroAndPromotionFinishesTheFade() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(PropertiesSettings(Properties())).apply { crossfadeEnabled = true })
            val file = Files.createTempFile("crossfade", ".wav")
            val outputs = CopyOnWriteArrayList<CrossfadeOutput>()
            val player =
                MusicPlayer(rendererFactory = { rate, channels ->
                    val output = CrossfadeOutput()
                    outputs += output
                    // The shared backend's test constructor accepts an in-memory audio device.
                    AudioRenderer::class.java.declaredConstructors
                        .first { it.parameterTypes.size == 5 && it.parameterTypes[2] == SourceDataLine::class.java }
                        .newInstance(rate, channels, output.line, { false to false }, { null }) as AudioRenderer
                })
            val outgoing = SongItem("out", "Outgoing", null, emptyList(), null)
            val incoming = outgoing.copy(id = "in")
            val queue = MusicQueue().apply { setQueue(listOf(outgoing, incoming)) }
            val resource = PlaybackResource(outgoing.id, file.toString(), emptyMap(), null, null)
            val video =
                DesktopVideoLifecycle(
                    this,
                    player,
                    queue,
                    status = { DesktopVideoPlaybackStatus(outgoing, 0, { false }, false, 1f, true) },
                    onUnavailable = {},
                    fetchSource = { _, _ -> null },
                )
            val transitions =
                DesktopQueueTransitions(
                    this,
                    player,
                    queue,
                    video,
                    fetch = { resource.copy(videoId = it.id) },
                    onSongChanged = { _, _ -> },
                    onUnconsumedEof = {},
                )

            suspend fun await(condition: () -> Boolean) = withTimeout(10_000L) { while (!condition()) delay(10) }
            try {
                val format = AudioFormat(8_000f, 16, 1, true, false)
                AudioInputStream(ByteArrayInputStream(ByteArray(320_000)), format, 160_000L).use {
                    AudioSystem.write(it, AudioFileFormat.Type.WAVE, file.toFile())
                }
                assertTrue(player.playPaused(outgoing, resource))
                player.seekTo(15_000L)
                player.resume()
                transitions.nearEnd(incoming, gapless = false, fadeDurationMs = 5_000L)
                await { transitions.isCrossfading && outputs.size == 2 }
                val oldInstance = player.currentPlaybackInstanceId
                outputs[0].frames.set(16_000L)
                await { player.outputVolume < 0.3f }
                assertEquals(0L, player.nextPlayerPosition)
                player.pause()
                await { !player.isPlaying.value }
                player.resume()
                await { player.isPlaying.value }
                assertEquals(0L, outputs[1].written.get(), "Resume must leave the incoming decoder paused")
                outputs[0].frames.set(22_000L)
                await { queue.currentIndex.value == 1 }
                val promotionGain = player.outputVolume
                assertTrue(promotionGain > 0f && promotionGain < 0.2f)
                assertTrue(transitions.isCrossfading)
                assertEquals(0L, player.currentPosition.value)
                assertFalse(transitions.acceptsEof(oldInstance))
                outputs[1].frames.set(6_000L)
                await { player.outputVolume > 0.3f }
                assertTrue(player.outputVolume < 0.5f, "Promotion must not reset the gain to full volume")
                outputs[1].frames.set(18_000L)
                await { !transitions.isCrossfading }
                assertEquals(1f, player.outputVolume)
                assertEquals(incoming, player.currentSong.value)
            } finally {
                transitions.cancel()
                video.close()
                player.release()
                Files.deleteIfExists(file)
                Settings.replaceSharedForTest(null)
            }
        }
}

private class CrossfadeOutput {
    val frames = AtomicLong()
    val written = AtomicLong()
    private var open = false
    private var active = false
    private var frameSize = 2
    private val capacity = 160_000
    val line =
        Proxy.newProxyInstance(SourceDataLine::class.java.classLoader, arrayOf(SourceDataLine::class.java)) { _, method, args ->
            when (method.name) {
                "open" -> {
                    open = true
                    frameSize = (args!![0] as AudioFormat).frameSize
                    null
                }

                "close" -> {
                    open = false
                    null
                }

                "start" -> {
                    active = true
                    null
                }

                "stop" -> {
                    active = false
                    null
                }

                "isOpen" -> {
                    open
                }

                "isActive", "isRunning" -> {
                    active
                }

                "isControlSupported" -> {
                    false
                }

                "getBufferSize" -> {
                    capacity
                }

                "available" -> {
                    (capacity - (written.get() - frames.get()) * frameSize).toInt().coerceIn(0, capacity)
                }

                "getLongFramePosition" -> {
                    frames.get()
                }

                "write" -> {
                    (args!![2] as Int).also { written.addAndGet((it / frameSize).toLong()) }
                }

                "flush" -> {
                    written.set(frames.get())
                    null
                }

                "drain" -> {
                    null
                }

                else -> {
                    error("Unexpected audio output call: ${method.name}")
                }
            }
        } as SourceDataLine
}
