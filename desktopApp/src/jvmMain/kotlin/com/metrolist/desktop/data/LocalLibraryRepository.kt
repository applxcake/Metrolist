/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.data

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

class LocalLibraryRepository {
    
    suspend fun getLocalSongs(): List<SongItem> = withContext(Dispatchers.IO) {
        val foldersJson = Settings.shared.localMusicFoldersJson
        val folders = try {
            Json.parseToJsonElement(foldersJson).jsonArray.map { it.jsonPrimitive.content }
        } catch (_: Exception) {
            emptyList<String>()
        }
        
        val songs = mutableListOf<SongItem>()
        folders.forEach { folderPath ->
            val folder = File(folderPath)
            if (folder.exists() && folder.isDirectory) {
                folder.walkTopDown()
                    .filter { it.isFile && isAudioFile(it) }
                    .forEach { file ->
                        songs.add(file.toSongItem())
                    }
            }
        }
        songs
    }
    
    private fun isAudioFile(file: File): Boolean {
        val extensions = listOf("mp3", "m4a", "flac", "ogg", "wav", "webm")
        return extensions.any { file.extension.lowercase() == it }
    }
    
    private fun File.toSongItem(): SongItem {
        // In a real app, we'd use a library like Jaudiotagger to extract metadata.
        // For now, we use the filename.
        val nameWithoutExtension = nameWithoutExtension
        return SongItem(
            id = "local_${absolutePath.hashCode()}",
            title = nameWithoutExtension,
            artists = listOf(ArtistTiny(null, "Local Artist")),
            album = null,
            duration = null,
            thumbnail = null,
            isLocal = true,
            endpointParams = toURI().toString()
        )
    }
}
