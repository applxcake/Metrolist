package com.metrolist.shared.playback.ffmpeg

import com.metrolist.shared.api.innertube.sabr.SabrChunk
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import java.io.IOException
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SabrInputStreamTest {
    @Test
    fun stalledInitialProducerTimesOut() {
        val input =
            SabrInputStream(
                mediaSize = null,
                streamFactory = { _, _ -> flow { awaitCancellation() } },
                startupTimeoutMs = 50L,
            )
        try {
            val error = assertFailsWith<IOException> { input.read() }
            assertTrue(error.cause is SocketTimeoutException)
        } finally {
            input.close()
        }
    }

    @Test
    fun producerStallAfterInitialMediaTimesOut() {
        val input =
            SabrInputStream(
                mediaSize = null,
                streamFactory = { _, _ ->
                    flow {
                        emit(chunk("abc", 0))
                        awaitCancellation()
                    }
                },
                readTimeoutMs = 50L,
            )
        try {
            assertContentEquals("abc".encodeToByteArray(), input.readNBytes(3))
            val error = assertFailsWith<IOException> { input.read() }
            assertTrue(error.cause is SocketTimeoutException)
        } finally {
            input.close()
        }
    }

    @Test
    fun readsAndSeeksThroughGrowingCache() {
        val directory = Files.createTempDirectory("metrolist-sabr-input-test")
        lateinit var playbackPositionMs: () -> Long
        val input =
            SabrInputStream(
                mediaSize = 6L,
                streamFactory = { _, position ->
                    playbackPositionMs = position
                    flowOf(chunk("abc", 0), chunk("def", 3))
                },
                tempDirectory = directory.toFile(),
            )
        val cacheFile = input.cacheFileForTest()

        try {
            assertContentEquals("abcdef".encodeToByteArray(), input.readNBytes(6))
            assertEquals(1L, input.seekToMediaPosition(1L))
            assertContentEquals("bc".encodeToByteArray(), input.readNBytes(2))
            assertEquals(5L, input.seekToMediaPosition(5L))
            input.updatePlaybackPosition(5_000L)
            assertEquals(5_000L, playbackPositionMs())
            input.beginPlaybackSeek(5_500L)
            input.updatePlaybackPosition(100L)
            assertEquals(5_500L, playbackPositionMs())
            input.endPlaybackSeek(5_400L)
            assertEquals(5_400L, playbackPositionMs())
            assertEquals('f'.code, input.read())
            assertEquals(-1, input.read())
        } finally {
            input.close()
            assertFalse(cacheFile.exists())
            Files.deleteIfExists(directory)
        }
    }

    @Test
    fun closeUnblocksPendingReadAndDeletesCache() {
        val directory = Files.createTempDirectory("metrolist-sabr-input-close-test")
        val input =
            SabrInputStream(
                mediaSize = null,
                streamFactory = { _, _ -> flow { awaitCancellation() } },
                tempDirectory = directory.toFile(),
            )
        val cacheFile = input.cacheFileForTest()
        val executor = Executors.newSingleThreadExecutor()
        try {
            val pendingRead = executor.submit<Int> { input.read() }
            Thread.sleep(50L)
            input.close()

            assertEquals(-1, pendingRead.get(2, TimeUnit.SECONDS))
            assertFalse(cacheFile.exists())
        } finally {
            input.close()
            executor.shutdownNow()
            Files.deleteIfExists(directory)
        }
    }

    @Test
    fun streamFailureIsNotReportedAsEndOfFile() {
        val input =
            SabrInputStream(
                mediaSize = null,
                streamFactory = { _, _ ->
                    flow {
                        throw IllegalStateException("transport failed")
                    }
                },
            )
        try {
            val error = assertFailsWith<IOException> { input.read() }
            assertEquals("transport failed", error.cause?.message)
            assertNotNull(input.streamFailure)
            assertEquals(-1, input.read())
        } finally {
            input.close()
        }
    }

    @Test
    fun ffmpegDecodesSeekableSabrInput() {
        val wav = silentWav(sampleRate = 8_000, samples = 8_000)
        val input =
            SabrInputStream(
                mediaSize = wav.size.toLong(),
                streamFactory = { _, _ ->
                    flowOf(
                        chunk(wav.copyOfRange(0, 256), 0),
                        chunk(wav.copyOfRange(256, wav.size), 256),
                    )
                },
            )
        val cacheFile = input.cacheFileForTest()
        val decoder = AudioDecoder(input, wav.size)
        try {
            assertEquals(8_000, decoder.sampleRate)
            assertNotNull(decoder.readPCMFrame())
            decoder.seekTo(500L)
            assertNotNull(decoder.readPCMFrame())
        } finally {
            decoder.close()
            assertFalse(cacheFile.exists())
        }
    }

    @Test
    fun uncachedSeekRestartsProducerAtPlaybackTargetAndWritesAbsoluteRange() {
        val starts = mutableListOf<Long>()
        val firstProducer = java.util.concurrent.CountDownLatch(1)
        val input =
            SabrInputStream(
                mediaSize = 12,
                streamFactory = { initialPlayerTimeMs, _ ->
                    starts += initialPlayerTimeMs
                    if (initialPlayerTimeMs == 0L) {
                        flow {
                            emit(chunk("abc", 0))
                            firstProducer.countDown()
                            awaitCancellation()
                        }
                    } else {
                        flowOf(chunk("XYZ", 6, startMs = 60_000L))
                    }
                },
            )
        try {
            assertTrue(firstProducer.await(1, TimeUnit.SECONDS))
            assertContentEquals("abc".encodeToByteArray(), input.readNBytes(3))
            input.beginPlaybackSeek(70_000L)
            assertEquals(6, input.seekToMediaPosition(6))
            assertContentEquals("XYZ".encodeToByteArray(), input.readNBytes(3))
            assertEquals(listOf(0L, 60_000L), starts)
        } finally {
            input.close()
        }
    }

    private fun chunk(
        value: String,
        startRange: Long,
        startMs: Long = 0L,
    ) = chunk(value.encodeToByteArray(), startRange, startMs)

    private fun chunk(
        value: ByteArray,
        startRange: Long,
        startMs: Long = 0L,
    ) = SabrChunk(
        data = value,
        startRange = startRange,
        isInitialization = startRange == 0L,
        sequenceNumber = if (startRange == 0L) null else 1,
        startMs = if (startRange == 0L) null else startMs,
        durationMs = if (startRange == 0L) null else 1_000,
    )

    private fun silentWav(
        sampleRate: Int,
        samples: Int,
    ): ByteArray {
        val dataSize = samples * 2
        val bytes = ByteArray(44 + dataSize)

        fun putAscii(
            offset: Int,
            value: String,
        ) {
            value.toByteArray(Charsets.US_ASCII).copyInto(bytes, offset)
        }

        fun putInt(
            offset: Int,
            value: Int,
        ) {
            ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(value)
        }

        fun putShort(
            offset: Int,
            value: Int,
        ) {
            ByteBuffer.wrap(bytes, offset, 2).order(ByteOrder.LITTLE_ENDIAN).putShort(value.toShort())
        }

        putAscii(0, "RIFF")
        putInt(4, bytes.size - 8)
        putAscii(8, "WAVEfmt ")
        putInt(16, 16)
        putShort(20, 1)
        putShort(22, 1)
        putInt(24, sampleRate)
        putInt(28, sampleRate * 2)
        putShort(32, 2)
        putShort(34, 16)
        putAscii(36, "data")
        putInt(40, dataSize)
        return bytes
    }
}
