package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContentFiltersTest {
    private val cleanSong = SongItem("clean", "Clean", null, artists = emptyList(), album = null)
    private val explicitSong = SongItem("explicit", "Explicit", null, artists = emptyList(), album = null, isExplicit = true)
    private val artistVideo =
        SongItem("atv", "Artist video", null, artists = emptyList(), album = null, musicVideoType = "MUSIC_VIDEO_TYPE_ATV")
    private val musicVideo = SongItem("omv", "Video", null, artists = emptyList(), album = null, musicVideoType = "MUSIC_VIDEO_TYPE_OMV")
    private val podcastEpisode =
        SongItem("episode", "Episode", null, artists = emptyList(), album = null, musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE")
    private val podcastSong = SongItem("podcast-song", "Podcast", null, artists = emptyList(), album = null, podcastId = "podcast")
    private val podcast = PodcastItem("podcast", "Podcast", null)
    private val episode = EpisodeItem("episode-item", "Episode", null)
    private val explicitAlbum = AlbumItem("album", "Album", null, emptyList(), isExplicit = true)
    private val shortSong = SongItem("short", "Short", null, artists = emptyList(), album = null, duration = 29)
    private val thresholdSong = SongItem("threshold", "Threshold", null, artists = emptyList(), album = null, duration = 30)
    private val unknownDurationSong = SongItem("unknown", "Unknown", null, artists = emptyList(), album = null, duration = null)

    @Test
    fun explicitFilterOnlyRemovesSongs() {
        val items: List<YTItem> = listOf(cleanSong, explicitSong, explicitAlbum)

        assertEquals(listOf(cleanSong, explicitAlbum), items.filterExplicit(hideExplicit = true))
        assertEquals(items, items.filterExplicit(hideExplicit = false))
    }

    @Test
    fun explicitOnlyFilterKeepsExplicitSongsAndNonSongItems() {
        val items: List<YTItem> = listOf(cleanSong, explicitSong, explicitAlbum)

        assertEquals(listOf(explicitSong, explicitAlbum), items.filterExplicitOnly(explicitOnly = true))
        assertEquals(items, items.filterExplicitOnly(explicitOnly = false))
    }

    @Test
    fun shortSongFilterUsesExclusiveThresholdAndKeepsUnknownDurations() {
        val items: List<YTItem> = listOf(shortSong, thresholdSong, unknownDurationSong, explicitAlbum)

        assertEquals(
            listOf(thresholdSong, unknownDurationSong, explicitAlbum),
            items.filterShortSongs(hideShortSongs = true, minimumDurationSeconds = 30),
        )
        assertEquals(items, items.filterShortSongs(hideShortSongs = false, minimumDurationSeconds = 30))
    }

    @Test
    fun videoFilterRemovesMusicVideoTypesAndKeepsArtistVideos() {
        val items: List<YTItem> = listOf(cleanSong, artistVideo, podcastEpisode, musicVideo, explicitAlbum)

        assertEquals(listOf(cleanSong, artistVideo, podcastEpisode, explicitAlbum), items.filterVideoSongs(hideVideoSongs = true))
        assertEquals(items, items.filterVideoSongs(hideVideoSongs = false))
    }

    @Test
    fun isVideoSongRecognizesOfficialUgcAndPlainVideoTypes() {
        val ugcVideo = SongItem("ugc", "UGC", null, artists = emptyList(), album = null, musicVideoType = "MUSIC_VIDEO_TYPE_UGC")
        val plainVideo = SongItem("plain", "Plain", null, artists = emptyList(), album = null, musicVideoType = "MUSIC_VIDEO_TYPE_VIDEO")

        assertFalse(artistVideo.isVideoSong)
        assertTrue(musicVideo.isVideoSong)
        assertTrue(ugcVideo.isVideoSong)
        assertTrue(plainVideo.isVideoSong)
        assertFalse(cleanSong.isVideoSong)
        assertFalse(podcastEpisode.isVideoSong)
    }

    @Test
    fun isNonMusicalVideoExcludesOfficialMusicVideos() {
        val ugcVideo = SongItem("ugc", "UGC", null, artists = emptyList(), album = null, musicVideoType = "MUSIC_VIDEO_TYPE_UGC")
        val plainVideo = SongItem("plain", "Plain", null, artists = emptyList(), album = null, musicVideoType = "MUSIC_VIDEO_TYPE_VIDEO")

        assertTrue(ugcVideo.isNonMusicalVideo)
        assertTrue(plainVideo.isNonMusicalVideo)
        assertFalse(musicVideo.isNonMusicalVideo)
        assertFalse(cleanSong.isNonMusicalVideo)
        assertFalse(podcastEpisode.isNonMusicalVideo)
    }

    @Test
    fun musicVideoSwitchAllowsArtistTracksButNotOfficialVideos() {
        val lowerCaseArtistTrack =
            SongItem("lower-atv", "Lower ATV", null, artists = emptyList(), album = null, musicVideoType = "music_video_type_atv")

        assertTrue(artistVideo.canSwitchToMusicVideo)
        assertTrue(lowerCaseArtistTrack.canSwitchToMusicVideo)
        assertFalse(musicVideo.canSwitchToMusicVideo)
        assertFalse(cleanSong.canSwitchToMusicVideo)
        assertFalse(podcastEpisode.canSwitchToMusicVideo)
    }

    @Test
    fun podcastFilterOnlyRemovesPodcastItemsAndMarkedSongs() {
        val items: List<YTItem> = listOf(cleanSong, artistVideo, musicVideo, podcastSong, podcastEpisode, podcast, episode, explicitAlbum)

        assertEquals(listOf(cleanSong, artistVideo, musicVideo, explicitAlbum), items.filterPodcasts(hidePodcasts = true))
        assertEquals(items, items.filterPodcasts(hidePodcasts = false))
    }

    @Test
    fun localizedAudioReleasesKeepsAudioSongsAndAlbumsOnly() {
        val mix = PlaylistItem("mix", "New Release Mix", null)
        val browse = BrowseItem("MPED123", "MIX")
        val items: List<YTItem> = listOf(cleanSong, musicVideo, artistVideo, explicitAlbum, mix, browse, podcast, episode)

        assertEquals(listOf(cleanSong, artistVideo, explicitAlbum), items.filterLocalizedAudioReleases())
    }
}
