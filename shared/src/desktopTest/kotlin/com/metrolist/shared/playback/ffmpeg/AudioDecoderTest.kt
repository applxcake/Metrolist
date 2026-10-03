package com.metrolist.shared.playback.ffmpeg

import com.sun.net.httpserver.HttpServer
import org.bytedeco.ffmpeg.global.avcodec.avcodec_configuration
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AudioDecoderTest {
    @Test(timeout = 30_000)
    fun decodesAdditionalAudioFormats() {
        for (name in listOf("vorbis.ogg", "flac.flac", "mp3.mp3", "pcm.wav", "alac.m4a")) {
            javaClass.getResourceAsStream("/ffmpeg/$name")!!.use { input ->
                assertPcm(name, AudioDecoder(input, maximumSize = 0), 48_000)
            }
        }
    }

    @Test(timeout = 30_000)
    fun seeksWithinDecodedAudio() {
        for (name in listOf("opus-251.webm", "aac-140.m4a", "vorbis.ogg", "flac.flac", "mp3.mp3", "pcm.wav", "alac.m4a")) {
            javaClass.getResourceAsStream("/ffmpeg/$name")!!.use { input ->
                val decoder = AudioDecoder(input, maximumSize = 1024 * 1024)
                try {
                    assertTrue(decoder.readPCMFrame()!!.isNotEmpty())
                    decoder.seekTo(1_000)
                    assertTrue(decoder.readPCMFrame()!!.isNotEmpty())
                    assertTrue(abs(decoder.getCurrentPosition() - 1_000) < 100, "$name seek missed target")
                    decoder.seekTo(0)
                    assertTrue(decoder.readPCMFrame()!!.isNotEmpty())
                    assertTrue(decoder.getCurrentPosition() < 100, "$name rewind missed target")
                } finally {
                    decoder.close()
                }
            }
        }
    }

    @Test(timeout = 30_000)
    fun decodesVideoWithSoftwareCodecsAndConvertsPixels() {
        for (name in listOf("h264.mp4", "vp8.webm", "vp9.webm", "av1.mp4", "hevc.mp4")) {
            javaClass.getResourceAsStream("/ffmpeg/$name")!!.use { input ->
                val grabber = FFmpegFrameGrabber(input)
                try {
                    grabber.start()
                    var count = 0
                    while (true) {
                        val frame = grabber.grabFrame(false, true, true, false, false) ?: break
                        assertEquals(64, frame.imageWidth)
                        assertEquals(64, frame.imageHeight)
                        assertTrue(frame.image!!.isNotEmpty())
                        count++
                        assertTrue(count <= 5, "$name did not reach EOF")
                    }
                    assertEquals(5, count, "$name lost video frames")
                } finally {
                    grabber.release()
                }
            }
        }
    }

    @Test(timeout = 30_000)
    fun decodesYoutubeAudioContainersThroughStreamInput() {
        for ((name, sampleRate) in listOf("opus-251.webm" to 48_000, "aac-140.m4a" to 44_100)) {
            javaClass.getResourceAsStream("/ffmpeg/$name")!!.use { input ->
                assertPcm(name, AudioDecoder(input, maximumSize = 0), sampleRate)
            }
        }
    }

    @Test(timeout = 30_000)
    fun decodesHlsAacThroughHttpPlaylistAndSegments() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.use {
                val bytes = javaClass.getResourceAsStream("/ffmpeg${exchange.requestURI.path}")!!.use { it.readBytes() }
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.write(bytes)
            }
        }
        server.start()
        try {
            assertPcm("hls.m3u8", AudioDecoder("http://127.0.0.1:${server.address.port}/hls.m3u8"), 44_100)
        } finally {
            server.stop(0)
        }
    }

    private fun assertPcm(
        name: String,
        decoder: AudioDecoder,
        sampleRate: Int,
    ) {
        try {
            assertEquals(sampleRate, decoder.sampleRate)
            assertEquals(2, decoder.audioChannels)
            var count = 0L
            var energy = 0.0
            val digest = MessageDigest.getInstance("SHA-256")
            val output = ByteArrayOutputStream()
            while (true) {
                val pcm = decoder.readPCMFrame() ?: break
                assertEquals(0, pcm.size % (Short.SIZE_BYTES * decoder.audioChannels))
                digest.update(pcm)
                output.write(pcm)
                val samples = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                while (samples.hasRemaining()) {
                    val sample = samples.get().toDouble()
                    energy += sample * sample
                    count++
                }
                assertTrue(count < sampleRate * 3L * decoder.audioChannels, "$name did not reach EOF")
            }
            val seconds = count.toDouble() / (sampleRate * decoder.audioChannels)
            assertTrue(abs(seconds - 2.0) < 0.06, "$name decoded $seconds seconds instead of 2")
            val rms = sqrt(energy / count) / Short.MAX_VALUE
            assertTrue(rms in 0.04..0.09, "$name decoded silent or corrupt PCM: RMS=$rms")
            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            println("$name: samples=$count seconds=$seconds rms=$rms sha256=$sha256")
            System.getenv("METROLIST_FFMPEG_PCM_OUTPUT")?.let { directory ->
                File(directory).apply { mkdirs() }.resolve("$name.pcm").writeBytes(output.toByteArray())
            }
            System.getenv("METROLIST_FFMPEG_PCM_REFERENCE")?.let { directory ->
                assertTrue(avcodec_configuration().string.contains("--disable-everything"), "Expected the custom FFmpeg build")
                val reference = File(directory, "$name.pcm").readBytes()
                val actual = output.toByteArray()
                assertEquals(reference.size, actual.size, "$name PCM length differs from stock")
                val expectedSamples = ByteBuffer.wrap(reference).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                val actualSamples = ByteBuffer.wrap(actual).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                var error = 0L
                while (actualSamples.hasRemaining()) {
                    val difference = abs(actualSamples.get().toInt() - expectedSamples.get().toInt())
                    assertTrue(difference <= 1, "$name PCM differs from stock by more than one S16 unit")
                    error += difference
                }
                assertTrue(error.toDouble() / count < 0.1, "$name mean PCM error exceeds 0.1 S16 units")
            }
        } finally {
            decoder.close()
        }
    }
}
