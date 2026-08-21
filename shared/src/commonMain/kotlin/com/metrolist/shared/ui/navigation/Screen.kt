package com.metrolist.shared.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class AlbumSeed(
    val id: String,
    val title: String,
    val thumbnail: String? = null,
)

@Serializable
sealed class Screen : NavKey {
    // Navigation bar items
    @Serializable
    data object Home : Screen()

    @Serializable
    data object Library : Screen()

    @Serializable
    data object Search : Screen()

    @Serializable
    data object EasterEgg : Screen()

    @Serializable
    data object Settings : Screen()

    @Serializable
    data object Account : Screen()

    @Serializable
    data object Statistics : Screen()

    @Serializable
    data class StatisticsDetail(
        val detail: String,
        val period: String,
    ) : Screen()

    @Serializable
    data object Recognition : Screen()

    @Serializable
    data object RecognitionHistory : Screen()

    @Serializable
    data object Login : Screen()

    @Serializable
    data object TokenLogin : Screen()

    @Serializable
    data object SwitchChannel : Screen()

    // Album, artist and the playlist screen
    @Serializable
    data class Album(
        val id: String,
        val gallery: List<AlbumSeed> = emptyList(),
    ) : Screen()

    @Serializable
    data class Artist(
        val id: String,
    ) : Screen()

    @Serializable
    data class AboutArtist(
        val id: String,
        val name: String,
    ) : Screen()

    @Serializable
    data class Playlist(
        val id: String,
        val galleryEnabled: Boolean = false,
    ) : Screen()

    @Serializable
    data class Podcast(
        val id: String,
    ) : Screen()

    @Serializable
    data class HomeSection(
        val key: String,
        val title: String,
    ) : Screen()

    @Serializable
    data class Browse(
        val browseId: String,
        val params: String? = null,
        val title: String? = null,
    ) : Screen()

    // Settings sub-screens
    @Serializable
    data object Appearance : Screen()

    @Serializable
    data object PlayerAudio : Screen()

    @Serializable
    data object Integrations : Screen()

    @Serializable
    data object Discord : Screen()

    @Serializable
    data object LastFm : Screen()

    @Serializable
    data object ListenBrainz : Screen()

    @Serializable
    data object ListenTogether : Screen()

    @Serializable
    data object ListenTogetherSettings : Screen()

    @Serializable
    data object ListenTogetherServer : Screen()

    @Serializable
    data object ListenTogetherBlockedUsers : Screen()

    @Serializable
    data object ListenTogetherLogs : Screen()

    @Serializable
    data object History : Screen()

    @Serializable
    data object AndroidAuto : Screen()

    @Serializable
    data object ContentFilters : Screen()

    @Serializable
    data object Lyrics : Screen()

    @Serializable
    data object LyricsSource : Screen()

    @Serializable
    data object LyricsAiTranslation : Screen()

    @Serializable
    data object LyricsRomanization : Screen()

    @Serializable
    data object Privacy : Screen()

    @Serializable
    data object HiddenPlaylists : Screen()

    @Serializable
    data object BlockedSongs : Screen()

    @Serializable
    data object BlockedArtists : Screen()

    @Serializable
    data object Storage : Screen()

    @Serializable
    data object BackupRestore : Screen()

    @Serializable
    data object Updates : Screen()

    @Serializable
    data object About : Screen()

    @Serializable
    data object Devtools : Screen()

    @Serializable
    data object PlaybackBenchmark : Screen()

    @Serializable
    data object Fonts : Screen()

    @Serializable
    data object PlayerStyle : Screen()

    @Serializable
    data object PlayerArtwork : Screen()

    @Serializable
    data object MiniPlayerStyle : Screen()

    @Serializable
    data class AutoPlaylist(
        val type: String,
    ) : Screen()
}
