package com.metrolist.shared.playback.ffmpeg

import com.metrolist.innertubex.sabr.SabrChunk
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import java.io.IOException
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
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
        var producerStarts = 0
        val input =
            SabrInputStream(
                mediaSize = 6L,
                streamFactory = { _, position ->
                    producerStarts++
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
            assertEquals(1, producerStarts)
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
    fun cachedRandomAccessRemainsReadableAfterProducerFailure() {
        val producerFailed = java.util.concurrent.CountDownLatch(1)
        val input =
            SabrInputStream(
                mediaSize = null,
                streamFactory = { _, _ ->
                    flow {
                        emit(chunk("abc", 0))
                        producerFailed.countDown()
                        throw IllegalStateException("transport failed")
                    }
                },
            )
        try {
            assertTrue(producerFailed.await(1, TimeUnit.SECONDS))
            val cached = ByteArray(3)
            assertEquals(3, input.readAtMediaPosition(0, cached, 0, cached.size))
            assertContentEquals("abc".encodeToByteArray(), cached)
            assertFailsWith<IOException> { input.readAtMediaPosition(3, ByteArray(1), 0, 1) }
            assertEquals(3, input.readAtMediaPosition(0, cached, 0, cached.size))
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
                seekPrerollMs = 3_000L,
                streamFactory = { initialPlayerTimeMs, _ ->
                    starts += initialPlayerTimeMs
                    flow {
                        when (initialPlayerTimeMs) {
                            0L -> {
                                emit(chunk("abc", 0))
                                firstProducer.countDown()
                            }

                            67_000L -> {
                                emit(chunk("XYZ", 6, startMs = 67_000L))
                            }

                            137_000L -> {
                                emit(chunk("123", 9, startMs = 137_000L))
                            }
                        }
                        awaitCancellation()
                    }
                },
            )
        try {
            assertTrue(firstProducer.await(1, TimeUnit.SECONDS))
            assertContentEquals("abc".encodeToByteArray(), input.readNBytes(3))
            input.updatePlaybackPosition(70_000L)
            assertEquals(6, input.seekToMediaPosition(6))
            assertContentEquals("XYZ".encodeToByteArray(), input.readNBytes(3))
            input.updatePlaybackPosition(140_000L)
            assertEquals(9, input.seekToMediaPosition(9))
            assertContentEquals("123".encodeToByteArray(), input.readNBytes(3))
            assertEquals(listOf(0L, 67_000L, 137_000L), starts)
        } finally {
            input.close()
        }
    }

    @Test
    fun equivalentUncachedSeeksReuseTheInFlightProducer() {
        val starts = CopyOnWriteArrayList<Long>()
        val initialProducer = java.util.concurrent.CountDownLatch(1)
        val seekProducer = java.util.concurrent.CountDownLatch(1)
        val input =
            SabrInputStream(
                mediaSize = 12,
                streamFactory = { initialPlayerTimeMs, _ ->
                    starts += initialPlayerTimeMs
                    flow {
                        if (initialPlayerTimeMs == 0L) initialProducer.countDown() else seekProducer.countDown()
                        awaitCancellation()
                    }
                },
            )
        try {
            assertTrue(initialProducer.await(1, TimeUnit.SECONDS))
            input.beginPlaybackSeek(70_000L)
            input.seekToMediaPosition(6)
            assertTrue(seekProducer.await(1, TimeUnit.SECONDS))

            input.endPlaybackSeek(71_000L)
            input.seekToMediaPosition(7)
            input.updatePlaybackPosition(72_000L)
            input.seekToMediaPosition(8)

            assertEquals(listOf(0L, 60_000L), starts)
        } finally {
            input.close()
        }
    }

    @Test
    fun continuousPlaybackDoesNotRestartActiveProducer() {
        val starts = CopyOnWriteArrayList<Long>()
        val input =
            SabrInputStream(
                mediaSize = 100,
                streamFactory = { initialPlayerTimeMs, _ ->
                    starts += initialPlayerTimeMs
                    flow {
                        emit(chunk("a".repeat(10), 0, startMs = 0L))
                        emit(chunk("b".repeat(10), 10, startMs = 10_000L))
                        emit(chunk("c".repeat(10), 20, startMs = 20_000L))
                        emit(chunk("d".repeat(10), 30, startMs = 30_000L))
                        awaitCancellation()
                    }
                },
            )
        try {
            assertContentEquals("a".repeat(10).encodeToByteArray(), input.readNBytes(10))
            input.updatePlaybackPosition(15_000L)
            assertContentEquals("b".repeat(10).encodeToByteArray(), input.readNBytes(10))
            input.updatePlaybackPosition(25_000L)
            assertContentEquals("c".repeat(10).encodeToByteArray(), input.readNBytes(10))
            input.updatePlaybackPosition(35_000L)
            assertContentEquals("d".repeat(10).encodeToByteArray(), input.readNBytes(10))

            assertEquals(listOf(0L), starts)
        } finally {
            input.close()
        }
    }

    @Test
    fun bufferedBytePositionTracksContiguousDownloadedChunks() {
        val input =
            SabrInputStream(
                mediaSize = 100L,
                streamFactory = { _, _ ->
                    flowOf(
                        chunk("a".repeat(10), 0),
                        chunk("b".repeat(20), 10),
                        chunk("c".repeat(20), 30),
                    )
                },
            )
        try {
            val buf = input.readNBytes(45)
            assertEquals(45, buf.size)
            assertEquals(45L, input.mediaPosition)
            assertEquals(50L, input.bufferedBytePosition)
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
