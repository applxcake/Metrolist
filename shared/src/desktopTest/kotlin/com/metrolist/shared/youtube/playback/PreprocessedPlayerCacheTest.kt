package com.metrolist.shared.youtube.playback

import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PreprocessedPlayerCacheTest {
    @Test
    fun restoresReplacesAndEvictsBoundedPlayerSnapshots() =
        runBlocking {
            val directory = createTempDirectory("player-cache-test").toFile()
            try {
                val cache = PreprocessedPlayerCache(directory)
                val keys = (0..5).map { it.toString().padStart(40, '0') }
                keys.take(4).forEachIndexed { index, key ->
                    cache.write(key, "player-$index")
                    assertTrue(directory.resolve("$key.ejs").setLastModified(index + 1L))
                }
                assertEquals("player-0", PreprocessedPlayerCache(directory).read(keys[0]))
                cache.write(keys[4], "player-4")
                assertNull(cache.read(keys[1]))
                assertEquals("player-0", cache.read(keys[0]))
                assertEquals(4, directory.listFiles()!!.size)

                cache.write(keys[4], "replacement")
                assertEquals("replacement", cache.read(keys[4]))
                assertFailsWith<IllegalArgumentException> {
                    cache.write(keys[4], "x".repeat(8 * 1024 * 1024 + 1))
                }
                assertEquals("replacement", cache.read(keys[4]))
                cache.write(keys[4], null)
                assertNull(cache.read(keys[4]))

                val oversized = directory.resolve("${keys[5]}.ejs")
                RandomAccessFile(oversized, "rw").use { it.setLength(8 * 1024 * 1024 + 1L) }
                assertNull(cache.read(keys[5]))
                assertFalse(oversized.exists())
                assertFailsWith<IllegalArgumentException> { cache.read("../outside") }

                val occupied = directory.resolve("occupied").apply { writeText("keep") }
                assertFailsWith<IOException> { PreprocessedPlayerCache(occupied).write(keys[0], "player") }
                assertEquals("keep", occupied.readText())
            } finally {
                directory.deleteRecursively()
            }
        }
}
