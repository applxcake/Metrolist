package com.metrolist.shared.cast

import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FcastSessionTest {
    @Test
    fun handoffSendsRequestedVolumeBeforePlaying() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
                val received =
                    async(Dispatchers.IO) {
                        server.accept().use { socket ->
                            socket.soTimeout = 5_000
                            val input = socket.getInputStream()
                            val output = socket.getOutputStream()
                            val frames = mutableListOf<Pair<Int, String>>()
                            while (true) {
                                val length = ByteBuffer.wrap(input.readUpTo(4)).order(ByteOrder.LITTLE_ENDIAN).int
                                val opcode = input.read()
                                frames += opcode to input.readUpTo(length - 1).toString(Charsets.UTF_8)
                                if (opcode == 11) {
                                    val version = """{"version":3}""".toByteArray()
                                    output.write(
                                        ByteBuffer
                                            .allocate(4)
                                            .order(ByteOrder.LITTLE_ENDIAN)
                                            .putInt(version.size + 1)
                                            .array(),
                                    )
                                    output.write(11)
                                    output.write(version)
                                    output.flush()
                                }
                                if (opcode == 1) break
                            }
                            frames
                        }
                    }
                val session = FcastSession(scope, InetAddress.getLoopbackAddress(), server.localPort, "test")
                try {
                    val media =
                        CastMedia(
                            "Song",
                            null,
                            PlaybackResource(
                                "song",
                                "https://r1.googlevideo.com/videoplayback",
                                emptyMap(),
                                null,
                                null,
                                contentLengthBytes = 1024L,
                                mimeType = "audio/mp4",
                            ),
                            180_000L,
                        )
                    session.load("http://127.0.0.1/audio", media, 0L, true, 0.5f, 1L)
                    val frames = withTimeout(5_000L) { received.await() }
                    assertEquals("""{"volume":0.5}""", frames.single { it.first == 8 }.second)
                    assertTrue(frames.indexOfFirst { it.first == 8 } < frames.indexOfFirst { it.first == 1 })
                } finally {
                    session.close()
                    scope.cancel()
                }
            }
        }
}
