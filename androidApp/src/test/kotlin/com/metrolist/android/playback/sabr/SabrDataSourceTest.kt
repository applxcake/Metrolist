package com.metrolist.android.playback.sabr

import android.net.TestUri
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import com.metrolist.shared.api.innertube.sabr.ExperimentalSabrApi
import com.metrolist.shared.api.innertube.sabr.SabrBootstrap
import com.metrolist.shared.api.innertube.sabr.SabrChunk
import com.metrolist.shared.api.innertube.sabr.SabrFormatId
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@OptIn(ExperimentalSabrApi::class)
class SabrDataSourceTest {
    @Test
    fun finiteOpenSkipsPositionAndStopsAtRequestedLength() {
        val dataSource =
            SabrDataSource(
                resourceProvider = { resource() },
                streamProvider = { _, _ -> flowOf(chunk(byteArrayOf(0, 1, 2, 3, 4), 0), chunk(byteArrayOf(5, 6, 7, 8, 9), 5)) },
            )
        val dataSpec =
            DataSpec
                .Builder()
                .setUri(TestUri.create())
                .setPosition(3)
                .setLength(4)
                .build()

        assertEquals(4, dataSource.open(dataSpec))
        val output = ByteArray(4)
        var outputOffset = 0
        while (outputOffset < output.size) {
            outputOffset += dataSource.read(output, outputOffset, output.size - outputOffset)
        }
        assertEquals(4, outputOffset)
        assertArrayEquals(byteArrayOf(3, 4, 5, 6), output)
        assertEquals(C.RESULT_END_OF_INPUT, dataSource.read(ByteArray(1), 0, 1))
        dataSource.close()
    }

    @Test
    fun rejectsPositionBeyondKnownContentLength() {
        val dataSource =
            SabrDataSource(
                resourceProvider = { resource() },
                streamProvider = { _, _ -> flowOf() },
            )
        val dataSpec =
            DataSpec
                .Builder()
                .setUri(TestUri.create())
                .setPosition(11)
                .build()

        try {
            dataSource.open(dataSpec)
            fail("Expected an IOException")
        } catch (_: IOException) {
        }
    }

    @Test
    fun interruptedReadIsReportedAsDataSourceCancellation() {
        val streamStarted = CountDownLatch(1)
        val dataSource =
            SabrDataSource(
                resourceProvider = { resource() },
                streamProvider = { _, _ ->
                    flow {
                        streamStarted.countDown()
                        awaitCancellation()
                    }
                },
            )
        dataSource.open(DataSpec.Builder().setUri(TestUri.create()).build())
        assertTrue(streamStarted.await(1, TimeUnit.SECONDS))

        val failure = AtomicReference<Throwable>()
        val readStarted = CountDownLatch(1)
        val reader =
            Thread {
                try {
                    readStarted.countDown()
                    dataSource.read(ByteArray(1), 0, 1)
                } catch (error: Throwable) {
                    failure.set(error)
                }
            }
        reader.start()
        assertTrue(readStarted.await(1, TimeUnit.SECONDS))
        reader.interrupt()
        reader.join(1_000)

        assertTrue(failure.get() is InterruptedIOException)
        dataSource.close()
    }

    @Test
    fun protocolSeekUsesAbsoluteChunkRangesInsteadOfDiscardingFromZero() {
        var initialPlayerTimeMs = -1L
        val dataSource =
            SabrDataSource(
                resourceProvider = { resource() },
                initialPlayerTimeMs = { _, _ -> 60_000L },
                streamProvider = { _, startMs ->
                    initialPlayerTimeMs = startMs
                    flowOf(chunk(byteArrayOf(7, 8, 9), startRange = 5L, startMs = 60_000L))
                },
            )

        dataSource.open(
            DataSpec
                .Builder()
                .setUri(TestUri.create())
                .setPosition(6)
                .build(),
        )
        val output = ByteArray(2)
        assertEquals(2, dataSource.read(output, 0, output.size))
        assertEquals(60_000L, initialPlayerTimeMs)
        assertArrayEquals(byteArrayOf(8, 9), output)
        dataSource.close()
    }

    @Test
    fun rejectsGapAfterFirstChunk() {
        val dataSource =
            SabrDataSource(
                resourceProvider = { resource() },
                streamProvider = { _, _ ->
                    flowOf(
                        chunk(byteArrayOf(1, 2), startRange = 0L),
                        chunk(byteArrayOf(4), startRange = 3L),
                    )
                },
            )

        dataSource.open(DataSpec.Builder().setUri(TestUri.create()).build())
        assertEquals(2, dataSource.read(ByteArray(2), 0, 2))
        assertReadFailsWithNonContiguousRange(dataSource)
        dataSource.close()
    }

    @Test
    fun rejectsOverlapAfterFirstChunk() {
        val dataSource =
            SabrDataSource(
                resourceProvider = { resource() },
                streamProvider = { _, _ ->
                    flowOf(
                        chunk(byteArrayOf(1, 2), startRange = 0L),
                        chunk(byteArrayOf(2, 3), startRange = 1L),
                    )
                },
            )

        dataSource.open(DataSpec.Builder().setUri(TestUri.create()).build())
        assertEquals(2, dataSource.read(ByteArray(2), 0, 2))
        assertReadFailsWithNonContiguousRange(dataSource)
        dataSource.close()
    }

    private fun assertReadFailsWithNonContiguousRange(dataSource: SabrDataSource) {
        try {
            dataSource.read(ByteArray(1), 0, 1)
            fail("Expected a non-contiguous range failure")
        } catch (error: IOException) {
            assertTrue(error.message.orEmpty().contains("not contiguous"))
        }
    }

    private fun resource(): PlaybackResource =
        PlaybackResource(
            videoId = "video",
            url = "sabr://video",
            headers = emptyMap(),
            loudnessDb = null,
            expiresAt = null,
            sabrBootstrap =
                SabrBootstrap(
                    videoId = "video",
                    serverAbrStreamingUrl = "https://example.googlevideo.com/videoplayback?sabr=1",
                    videoPlaybackUstreamerConfig = byteArrayOf(1),
                    clientName = 3,
                    clientVersion = "1",
                    audioFormat = SabrFormatId(140),
                    discardVideoFormat = SabrFormatId(160),
                    discardVideoHeight = 144,
                    durationMs = 1_000,
                    contentLengthBytes = 10,
                    mimeType = "audio/mp4",
                ),
        )

    private fun chunk(
        data: ByteArray,
        startRange: Long,
        startMs: Long = 0L,
    ) = SabrChunk(
        data = data,
        startRange = startRange,
        isInitialization = false,
        sequenceNumber = 0,
        startMs = startMs,
        durationMs = 1_000,
    )
}
