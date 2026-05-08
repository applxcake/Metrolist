/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import kotlin.time.Clock

@Entity(tableName = "speed_dial")
data class SpeedDialItem(
    @PrimaryKey val id: String,
    val secondaryId: String? = null,
    val title: String,
    val subtitle: String? = null,
    val thumbnailUrl: String? = null,
    val type: String, // "SONG", "ALBUM", "ARTIST", "PLAYLIST", "LOCAL_PLAYLIST"
    val explicit: Boolean = false,
    val index: Int = 0,
    val createDate: Long = Clock.System.now().toEpochMilliseconds(),
) {
    fun toYTItem(): YTItem =
        when (type) {
            "SONG" -> {
                SongItem(
                    id = id,
                    title = title,
                    thumbnail = thumbnailUrl,
                    artists = subtitle?.split(", ")?.map { ArtistTiny(id = null, name = it) } ?: emptyList(),
                    album = null,
                    isExplicit = explicit,
                )
            }

            "ALBUM" -> {
                AlbumItem(
                    id = id,
                    title = title,
                    thumbnail = thumbnailUrl,
                    artists = subtitle?.split(", ")?.map { ArtistTiny(id = null, name = it) } ?: emptyList(),
                    playlistId = secondaryId,
                    isExplicit = explicit,
                )
            }

            "ARTIST" -> {
                ArtistItem(
                    id = id,
                    title = title,
                    thumbnail = thumbnailUrl,
                )
            }

            "PLAYLIST", "LOCAL_PLAYLIST" -> {
                PlaylistItem(
                    id = id,
                    title = title,
                    thumbnail = thumbnailUrl,
                    author = subtitle,
                )
            }

            else -> {
                throw IllegalArgumentException("Unknown type: $type")
            }
        }

    companion object {
        fun fromYTItem(item: YTItem): SpeedDialItem =
            when (item) {
                is SongItem -> {
                    SpeedDialItem(
                        id = item.id,
                        title = item.title,
                        subtitle = item.artists.joinToString(", ") { it.name },
                        thumbnailUrl = item.thumbnail,
                        type = "SONG",
                        explicit = item.isExplicit,
                    )
                }

                is AlbumItem -> {
                    SpeedDialItem(
                        id = item.id,
                        secondaryId = item.playlistId,
                        title = item.title,
                        subtitle = item.artists.joinToString(", ") { it.name },
                        thumbnailUrl = item.thumbnail,
                        type = "ALBUM",
                        explicit = item.isExplicit,
                    )
                }

                is ArtistItem -> {
                    SpeedDialItem(
                        id = item.id,
                        title = item.title,
                        thumbnailUrl = item.thumbnail,
                        type = "ARTIST",
                    )
                }

                is PlaylistItem -> {
                    SpeedDialItem(
                        id = item.id,
                        title = item.title,
                        subtitle = item.author,
                        thumbnailUrl = item.thumbnail,
                        type = "PLAYLIST",
                    )
                }

                is PodcastItem -> {
                    SpeedDialItem(
                        id = item.id,
                        title = item.title,
                        subtitle = item.author,
                        thumbnailUrl = item.thumbnail,
                        type = "PLAYLIST",
                    )
                }

                else -> {
                    throw IllegalArgumentException("Unsupported YTItem type: ${item::class.simpleName}")
                }
            }
    }
}
