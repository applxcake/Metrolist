package com.metrolist.android.listentogether

import com.metrolist.music.listentogether.proto.Listentogether
import com.metrolist.shared.listentogether.network.JoinApprovedPayload
import com.metrolist.shared.listentogether.network.MessageTypes
import com.metrolist.shared.listentogether.network.PingPayload
import com.metrolist.shared.listentogether.network.PlaybackActionPayload
import com.metrolist.shared.listentogether.network.SyncStatePayload
import com.metrolist.shared.listentogether.network.TrackInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AndroidListenTogetherCodecTest {
    private val codec = AndroidListenTogetherCodec()

    @Test
    fun playbackTimingFieldsRoundTrip() {
        val encoded =
            codec.encode(
                MessageTypes.SYNC_PLAYBACK,
                PlaybackActionPayload(
                    action = "play",
                    trackId = "track",
                    position = 0L,
                    revision = 42L,
                    capturedAtServerTime = 1_234L,
                ),
            )

        val (type, bytes) = codec.decode(encoded)
        val decoded = codec.decodePayload(type, bytes) as PlaybackActionPayload

        assertEquals(0L, decoded.position)
        assertEquals(42L, decoded.revision)
        assertEquals(1_234L, decoded.capturedAtServerTime)
    }

    @Test
    fun pingCarriesMonotonicTimestampAndSequence() {
        val encoded = codec.encode(MessageTypes.PING, PingPayload(321L, 7L))
        val (_, bytes) = codec.decode(encoded)
        val ping = Listentogether.PingPayload.parseFrom(bytes)

        assertEquals(321L, ping.clientTime)
        assertEquals(7L, ping.sequence)
    }

    @Test
    fun emptySyncStateHasNoCurrentTrackAndPreservesMute() {
        val bytes =
            Listentogether.SyncStatePayload
                .newBuilder()
                .setLastUpdate(1L)
                .setVolume(0f)
                .build()
                .toByteArray()
        val decoded = codec.decodePayload(MessageTypes.SYNC_STATE, bytes) as SyncStatePayload

        assertNull(decoded.currentTrack)
        assertEquals(0f, decoded.volume)
    }

    @Test
    fun emptyJoinedRoomHasNoCurrentTrack() {
        val bytes =
            Listentogether.JoinApprovedPayload
                .newBuilder()
                .setRoomCode("ROOM")
                .setUserId("guest")
                .setState(
                    Listentogether.RoomState
                        .newBuilder()
                        .setRoomCode("ROOM")
                        .build(),
                ).build()
                .toByteArray()

        val decoded = codec.decodePayload(MessageTypes.JOIN_APPROVED, bytes) as JoinApprovedPayload

        assertNull(decoded.state.currentTrack)
    }

    @Test
    fun compressedLargeQueueIsNotTruncated() {
        val compressedCodec = AndroidListenTogetherCodec(compressionEnabled = true)
        val queue = List(300) { index -> TrackInfo("track-$index", "Track $index", "Artist", null, 180_000L, null) }
        val encoded =
            compressedCodec.encode(
                MessageTypes.SYNC_PLAYBACK,
                PlaybackActionPayload(action = "sync_queue", queue = queue),
            )

        val (type, bytes) = compressedCodec.decode(encoded)
        val decoded = compressedCodec.decodePayload(type, bytes) as PlaybackActionPayload

        assertEquals(300, decoded.queue?.size)
    }
}
