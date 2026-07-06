package com.metrolist.shared.settings

import com.metrolist.shared.model.PlaylistItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object HiddenLibraryPlaylists {
    private val json = Json { ignoreUnknownKeys = true }

    fun all(): List<HiddenLibraryPlaylist> =
        try {
            json.decodeFromString<List<HiddenLibraryPlaylist>>(Settings.shared.hiddenLibraryPlaylistsJson)
        } catch (_: Exception) {
            emptyList()
        }

    fun ids(): Set<String> = all().mapTo(mutableSetOf()) { it.id }

    fun isHidden(playlistId: String): Boolean = playlistId in ids()

    fun hide(playlist: PlaylistItem) {
        val current = all().filterNot { it.id == playlist.id }
        Settings.shared.hiddenLibraryPlaylistsJson = json.encodeToString(
            current + HiddenLibraryPlaylist(
                id = playlist.id,
                title = playlist.title,
                thumbnail = playlist.thumbnail,
                author = playlist.author,
            ),
        )
    }

    fun restore(playlistId: String) {
        Settings.shared.hiddenLibraryPlaylistsJson = json.encodeToString(all().filterNot { it.id == playlistId })
    }
}

@Serializable
data class HiddenLibraryPlaylist(
    val id: String,
    val title: String,
    val thumbnail: String? = null,
    val author: String? = null,
)
