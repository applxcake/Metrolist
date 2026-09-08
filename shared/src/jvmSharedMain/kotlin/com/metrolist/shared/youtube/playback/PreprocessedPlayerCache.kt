package com.metrolist.shared.youtube.playback

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

class PreprocessedPlayerCache(
    private val directory: File,
) {
    suspend fun read(key: String): String? =
        withContext(Dispatchers.IO) {
            val file = file(key)
            if (!file.isFile) return@withContext null
            val value =
                RandomAccessFile(file, "r").use { input ->
                    val size = input.length()
                    if (size !in 1..MAX_BYTES) return@use null
                    val bytes = ByteArray(size.toInt())
                    input.readFully(bytes)
                    if (input.read() != -1) return@use null
                    bytes.decodeToString(throwOnInvalidSequence = true)
                }
            if (value == null) file.delete() else file.setLastModified(System.currentTimeMillis())
            value
        }

    suspend fun write(
        key: String,
        value: String?,
    ): Unit =
        withContext(Dispatchers.IO) {
            val destination = file(key)
            if (value == null) {
                if (destination.exists() && !destination.delete()) throw IOException("Could not remove cached player")
                return@withContext
            }
            require(value.length <= MAX_BYTES) { "Preprocessed player exceeds the cache limit" }
            val bytes = value.encodeToByteArray()
            require(bytes.size <= MAX_BYTES) { "Preprocessed player exceeds the cache limit" }
            if (!directory.mkdirs() && !directory.isDirectory) throw IOException("Could not create the player cache")
            val temporary = File.createTempFile("player-", ".tmp", directory)
            try {
                temporary.writeBytes(bytes)
                FileSystem.SYSTEM.atomicMove(temporary.toOkioPath(), destination.toOkioPath())
            } finally {
                temporary.delete()
            }
            directory
                .listFiles { file -> file.isFile && file.extension == "ejs" }
                ?.sortedBy(File::lastModified)
                ?.dropLast(MAX_PLAYERS)
                ?.forEach(File::delete)
        }

    private fun file(key: String): File {
        require(KEY.matches(key)) { "Invalid preprocessed player cache key" }
        return directory.resolve("$key.ejs")
    }

    private companion object {
        const val MAX_BYTES = 8 * 1024 * 1024
        const val MAX_PLAYERS = 4
        val KEY = Regex("[a-f0-9]{40}")
    }
}
