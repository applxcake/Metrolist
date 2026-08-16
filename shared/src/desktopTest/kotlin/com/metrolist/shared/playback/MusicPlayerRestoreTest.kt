package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class MusicPlayerRestoreTest {
    @Test
    fun failedPausedLoadRetainsCurrentSongForRetry() {
        val player = MusicPlayer()
        val song = SongItem("id", "Title", null, emptyList(), null)

        assertFalse(
            player.playPaused(
                song,
                PlaybackResource(
                    videoId = song.id,
                    url = "/path/that/does/not/exist.wav",
                    headers = emptyMap(),
                    loudnessDb = null,
                    expiresAt = null,
                ),
            ),
        )
        assertNotNull(player.currentSong.value)
        assertNull(player.loadFailure.value)

        player.release()
    }

    @Test
    fun failedRecoveryKeepsPreparedPlaybackResource() {
        val file = Files.createTempFile("metrolist-player-recovery", ".wav")
        val player = MusicPlayer()
        try {
            Files.write(file, silentWav())
            val song = SongItem("id", "Title", null, emptyList(), null)
            val original = resource(song.id, file.toString())

            assertTrue(
                player.playPaused(song, original),
                "playPaused false; loadFailure=${player.loadFailure.value}",
            )
            assertFalse(player.playRecovered(song, resource(song.id, "/missing/recovery.wav"), 500, false))

            assertSame(original, player.currentPlaybackResource.value)
            assertSame(song, player.currentSong.value)
        } finally {
            player.release()
            Files.deleteIfExists(file)
        }
    }

    private fun resource(
        videoId: String,
        url: String,
    ) = PlaybackResource(
        videoId = videoId,
        url = url,
        headers = emptyMap(),
        loudnessDb = null,
        expiresAt = null,
    )

    private fun silentWav(): ByteArray {
        val sampleRate = 8_000
        val samples = 8_000
        val dataSize = samples * 2
        val bytes = ByteArray(44 + dataSize)

        fun putAscii(
            offset: Int,
            value: String,
        ) = value.toByteArray(Charsets.US_ASCII).copyInto(bytes, offset)

        fun putInt(
            offset: Int,
            value: Int,
        ) = ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(value)

        fun putShort(
            offset: Int,
            value: Int,
        ) = ByteBuffer.wrap(bytes, offset, 2).order(ByteOrder.LITTLE_ENDIAN).putShort(value.toShort())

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
