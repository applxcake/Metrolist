package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals

class ContentFiltersTest {
    private val cleanSong = SongItem("clean", "Clean", null, artists = emptyList(), album = null)
    private val explicitSong = SongItem("explicit", "Explicit", null, artists = emptyList(), album = null, isExplicit = true)
    private val audioTrack = SongItem("atv", "Audio", null, artists = emptyList(), album = null, musicVideoType = "MUSIC_VIDEO_TYPE_ATV")
    private val musicVideo = SongItem("omv", "Video", null, artists = emptyList(), album = null, musicVideoType = "MUSIC_VIDEO_TYPE_OMV")
    private val podcastEpisode =
        SongItem("episode", "Episode", null, artists = emptyList(), album = null, musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE")
    private val podcastSong = SongItem("podcast-song", "Podcast", null, artists = emptyList(), album = null, podcastId = "podcast")
    private val podcast = PodcastItem("podcast", "Podcast", null)
    private val episode = EpisodeItem("episode-item", "Episode", null)
    private val explicitAlbum = AlbumItem("album", "Album", null, emptyList(), isExplicit = true)

    @Test
    fun explicitFilterOnlyRemovesSongs() {
        val items: List<YTItem> = listOf(cleanSong, explicitSong, explicitAlbum)

        assertEquals(listOf(cleanSong, explicitAlbum), items.filterExplicit(hideExplicit = true))
        assertEquals(items, items.filterExplicit(hideExplicit = false))
    }

    @Test
    fun videoFilterKeepsAudioTrackVideoType() {
        val items: List<YTItem> = listOf(cleanSong, audioTrack, podcastEpisode, musicVideo, explicitAlbum)

        assertEquals(listOf(cleanSong, audioTrack, podcastEpisode, explicitAlbum), items.filterVideoSongs(hideVideoSongs = true))
        assertEquals(items, items.filterVideoSongs(hideVideoSongs = false))
    }

    @Test
    fun podcastFilterOnlyRemovesPodcastItemsAndMarkedSongs() {
        val items: List<YTItem> = listOf(cleanSong, audioTrack, musicVideo, podcastSong, podcastEpisode, podcast, episode, explicitAlbum)

        assertEquals(listOf(cleanSong, audioTrack, musicVideo, explicitAlbum), items.filterPodcasts(hidePodcasts = true))
        assertEquals(items, items.filterPodcasts(hidePodcasts = false))
    }
}
