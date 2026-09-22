package com.metrolist.shared.state

import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.PodcastEntity
import com.metrolist.shared.db.entities.SetVideoIdEntity
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

object PodcastLibrary {
    private val _libraryChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val libraryChanges: SharedFlow<Unit> = _libraryChanges.asSharedFlow()

    suspend fun episodePosition(
        database: MusicDatabase,
        episodeId: String,
    ): Long? =
        database
            .dao()
            .getSongById(episodeId)
            ?.song
            ?.playbackPosition

    suspend fun synchronize(
        database: MusicDatabase,
        podcasts: List<PodcastItem>,
        episodes: List<EpisodeItem>,
    ) {
        val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        podcasts.forEach { podcast ->
            val existing = database.dao().podcast(podcast.id).first()
            database.dao().upsert(
                existing?.copy(
                    title = podcast.title,
                    author = podcast.author,
                    thumbnailUrl = podcast.thumbnail ?: existing.thumbnailUrl,
                    channelId = podcast.channelId ?: existing.channelId,
                    bookmarkedAt = existing.bookmarkedAt ?: now,
                ) ?: PodcastEntity(
                    id = podcast.id,
                    title = podcast.title,
                    author = podcast.author,
                    thumbnailUrl = podcast.thumbnail,
                    channelId = podcast.channelId,
                    bookmarkedAt = now,
                ),
            )
        }
        episodes.forEach { upsertEpisode(database, it.copy(saved = true), now) }
    }

    suspend fun setEpisodeSaved(
        database: MusicDatabase,
        episode: EpisodeItem,
        saved: Boolean,
    ): Result<EpisodeItem> {
        val result =
            GlobalYouTubeRepository.instance.setEpisodeSaved(
                episodeId = episode.id,
                saved = saved,
                playlistSetVideoId = episode.playlistSetVideoId,
            )
        if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)

        val updated =
            if (saved) {
                GlobalYouTubeRepository.instance
                    .getSavedEpisodes(limit = null)
                    .firstOrNull { it.id == episode.id }
                    ?.let { savedEpisode -> savedEpisode.copy(podcastId = episode.podcastId ?: savedEpisode.podcastId) }
                    ?: episode.copy(saved = true)
            } else {
                episode.copy(saved = false, playlistSetVideoId = null)
            }
        val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        upsertEpisode(database, updated, if (saved) now else null)
        _libraryChanges.tryEmit(Unit)
        return Result.success(updated)
    }

    suspend fun setPodcastSaved(
        database: MusicDatabase,
        podcast: PodcastItem,
        saved: Boolean,
    ): Result<PodcastItem> {
        if (!GlobalYouTubeRepository.instance.setPodcastSaved(podcast.id, saved)) {
            return Result.failure(IllegalStateException("Unable to update saved podcast"))
        }

        val existing = database.dao().podcast(podcast.id).first()
        val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        if (existing != null) {
            database.dao().upsert(
                existing.copy(
                    title = podcast.title,
                    author = podcast.author,
                    thumbnailUrl = podcast.thumbnail ?: existing.thumbnailUrl,
                    channelId = podcast.channelId ?: existing.channelId,
                    bookmarkedAt = if (saved) existing.bookmarkedAt ?: now else null,
                    lastUpdateTime = now,
                ),
            )
        } else if (saved) {
            database.dao().upsert(
                PodcastEntity(
                    id = podcast.id,
                    title = podcast.title,
                    author = podcast.author,
                    thumbnailUrl = podcast.thumbnail,
                    channelId = podcast.channelId,
                    bookmarkedAt = now,
                ),
            )
        }
        _libraryChanges.tryEmit(Unit)
        return Result.success(podcast)
    }

    suspend fun updatePlaybackPosition(
        database: MusicDatabase,
        song: SongItem,
        positionMs: Long?,
    ) {
        val existing = database.dao().getSongById(song.id)?.song
        database.dao().upsert(
            existing?.copy(
                title = song.title,
                duration = song.duration?.toInt() ?: existing.duration,
                thumbnailUrl = song.thumbnail ?: existing.thumbnailUrl,
                albumId = song.podcastId ?: song.album?.id ?: existing.albumId,
                albumName = song.album?.name ?: existing.albumName,
                isEpisode = true,
                playbackPosition = positionMs,
            ) ?: SongEntity(
                id = song.id,
                title = song.title,
                duration = song.duration?.toInt() ?: -1,
                thumbnailUrl = song.thumbnail,
                albumId = song.podcastId ?: song.album?.id,
                albumName = song.album?.name,
                isEpisode = true,
                playbackPosition = positionMs,
            ),
        )
    }

    private suspend fun upsertEpisode(
        database: MusicDatabase,
        episode: EpisodeItem,
        inLibrary: kotlinx.datetime.LocalDateTime?,
    ) {
        val existing = database.dao().getSongById(episode.id)?.song
        val song =
            existing?.copy(
                title = episode.title,
                duration = episode.duration?.toInt() ?: existing.duration,
                thumbnailUrl = episode.thumbnail ?: existing.thumbnailUrl,
                albumId = episode.podcastId ?: existing.albumId,
                albumName = episode.author?.name ?: existing.albumName,
                inLibrary = inLibrary?.let { existing.inLibrary ?: it },
                isEpisode = true,
            ) ?: SongEntity(
                id = episode.id,
                title = episode.title,
                duration = episode.duration?.toInt() ?: -1,
                thumbnailUrl = episode.thumbnail,
                albumId = episode.podcastId,
                albumName = episode.author?.name,
                inLibrary = inLibrary,
                isEpisode = true,
            )
        database.dao().upsert(song)

        episode.author?.let { author ->
            val artistId = author.id ?: return@let
            val oldArtist = database.dao().getArtistById(artistId)
            database.dao().upsert(
                oldArtist?.copy(
                    name = author.name,
                    thumbnailUrl = author.thumbnail ?: oldArtist.thumbnailUrl,
                    isPodcastChannel = true,
                ) ?: ArtistEntity(
                    id = artistId,
                    name = author.name,
                    thumbnailUrl = author.thumbnail,
                    channelId = artistId,
                    isPodcastChannel = true,
                ),
            )
            database.dao().upsert(SongArtistMap(episode.id, artistId, 0))
        }
        episode.playlistSetVideoId?.let { database.dao().insert(SetVideoIdEntity(episode.id, it)) }
    }
}
