package com.metrolist.shared.listentogether.network

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PortableMessageCodecTest {
    private val codec = PortableMessageCodec()

    @Test
    fun readsKnownWireAndIgnoresFutureFields() {
        val ping = "0a0470696e671204087b1007".hexToByteArray()
        assertContentEquals(ping, codec.encode(MessageTypes.PING, PingPayload(123, 7)))
        val (type, payload) = codec.decode(ping + "980601".hexToByteArray())
        assertEquals(PingPayload(123, 7), codec.decodePayload(type, payload + "a1060100000000000000".hexToByteArray()))
    }

    @Test
    fun preservesProto3DefaultsAndSignedInt64() {
        val play = codec.decodePayload(MessageTypes.PLAYBACK_ACTION, "0a04706c6179".hexToByteArray()) as PlaybackActionPayload
        assertNull(play.trackInfo)
        assertEquals(0L, play.position)
        assertEquals(0f, play.volume)
        assertEquals(emptyList(), play.queue)
        assertNull(play.insertNext)
        val (type, bytes) = codec.decode(codec.encode(MessageTypes.PING, PingPayload(Long.MIN_VALUE, -1)))
        assertEquals(PingPayload(Long.MIN_VALUE, -1), codec.decodePayload(type, bytes))
    }

    @Test
    fun compressedQueueRoundTripsWithSizeLimits() {
        val compressed = PortableMessageCodec(compressionEnabled = true)
        val track = TrackInfo("song", "Song", "Artist", duration = 180_000)
        val state = SyncStatePayload(track, true, 100, 200, List(300) { track }, 0f, 5)
        val (type, bytes) = codec.decode(compressed.encode(MessageTypes.SYNC_STATE, state))
        assertEquals(state, codec.decodePayload(type, bytes))
        assertFailsWith<IllegalArgumentException> { codec.decode(ByteArray(256 * 1024 + 1)) }
        assertFailsWith<IllegalArgumentException> { codec.decodePayload(type, ByteArray(2 * 1024 * 1024 + 1)) }
        val bomb = compressListenTogetherPayload(ByteArray(2 * 1024 * 1024 + 1))
        assertFailsWith<IllegalArgumentException> { decompressListenTogetherPayload(bomb, 2 * 1024 * 1024) }
        assertFailsWith<IllegalArgumentException> { decompressListenTogetherPayload(bomb.copyOf(bomb.size - 4), 3 * 1024 * 1024) }
    }

    @Test
    fun rejectsMalformedFieldsAndWrongPayloads() {
        listOf("00", "0a80", "0880808080808080808002", "0affffffffffffffffff01", "0d01", "0b").forEach { hex ->
            assertFailsWith<IllegalArgumentException>(hex) { codec.decodePayload(MessageTypes.PING, hex.hexToByteArray()) }
        }
        assertFailsWith<IllegalArgumentException> { codec.encode(MessageTypes.CREATE_ROOM, PingPayload(1, 2)) }
        assertFailsWith<IllegalArgumentException> { codec.decode("0a07666f726569676e".hexToByteArray()) }
        assertFailsWith<IllegalArgumentException> { codec.decodePayload(MessageTypes.SYNC_STATE, byteArrayOf()) }
    }
}
