package com.metrolist.shared.playback.ffmpeg

import com.metrolist.shared.playback.assumeAudioOutputAvailable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AudioPlayerTest {
    @Test
    fun pausedPreparationInitializesMediaWithoutStartingWorkers() {
        val file = Files.createTempFile("metrolist-audio-player", ".wav")
        try {
            Files.write(file, silentWav(sampleRate = 8_000, samples = 8_000))
            assumeAudioOutputAvailable()
            val player = AudioPlayer()

            val prepared = player.prepareFile(file.toString(), startPaused = true)
            assertTrue(prepared, "prepareFile failed: ${player.prepareFailure?.javaClass?.simpleName}")
            assertTrue(player.isPrepared)
            assertFalse(player.workersActive)
            assertFalse(player.isPlaying())

            player.close()
            assertFalse(player.isPrepared)
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun failedPreparationLeavesNoPreparedPlayerOrWorkers() {
        val player = AudioPlayer()

        assertFalse(player.prepareFile("/path/that/does/not/exist.wav", startPaused = true))
        assertFalse(player.isPrepared)
        assertFalse(player.workersActive)
        assertNotNull(player.prepareFailure)
    }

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
