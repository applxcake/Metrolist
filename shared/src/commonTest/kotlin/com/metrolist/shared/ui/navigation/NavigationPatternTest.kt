package com.metrolist.shared.ui.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavigationPatternTest {
    @Test
    fun topLevelSwitchTakesPriorityOverARestoredArtworkSource() {
        assertEquals(
            NavigationPattern.FadeThrough,
            navigationPattern(
                Screen.Home,
                Screen.Album("album", artworkSource = "card"),
                NavigationDirection.FORWARD,
                topLevelSwitch = true,
            ),
        )
    }

    @Test
    fun sourceBackedDestinationsTransformInBothDirections() {
        val destinations =
            listOf(
                Screen.Album("album", artworkSource = "card"),
                Screen.Album("album", containerSource = "card"),
                Screen.Playlist("playlist", containerSource = "row"),
                Screen.Artist("artist", containerSource = "card"),
                Screen.Podcast("podcast", containerSource = "card"),
            )
        destinations.forEach { destination ->
            assertEquals(NavigationPattern.ContainerTransform, navigationPattern(Screen.Home, destination, NavigationDirection.FORWARD))
            assertEquals(NavigationPattern.ContainerTransform, navigationPattern(destination, Screen.Home, NavigationDirection.BACK))
        }
        assertEquals(
            NavigationPattern.ContainerTransform,
            navigationPattern(Screen.Home, Screen.Search, NavigationDirection.FORWARD, hasContainer = true),
        )
    }

    @Test
    fun libraryArtistPopRetainsTheSelectedSource() {
        val stack = NavBackStack<NavKey>(Screen.Library)
        val state = NavigationState(Screen.Library, mutableStateOf(Screen.Library), mapOf(Screen.Library to stack))
        val navigator = Navigator(state)
        NavigationContainerSource(Screen.Artist("artist"), "library-row", state.containers).select {
            navigator.navigate(Screen.Artist("artist"))
        }
        val artist = state.currentRoute
        assertTrue(navigator.goBack())
        assertEquals(Screen.Library, state.currentRoute)
        assertEquals("library-row", state.containers.sourceFor(artist))
        assertEquals(NavigationDirection.BACK, state.containers.direction)
        assertFalse(state.containers.topLevelSwitch)
        assertEquals(
            NavigationPattern.ContainerTransform,
            navigationPattern(artist, state.currentRoute, state.containers.direction),
        )
    }

    @Test
    fun poppedArtistCannotOpenAnAlbumDuringItsReturnAnimation() {
        val stack = NavBackStack<NavKey>(Screen.Library)
        val state = NavigationState(Screen.Library, mutableStateOf(Screen.Library), mapOf(Screen.Library to stack))
        val navigator = Navigator(state)
        val artistCard = NavigationContainerSource(Screen.Artist("artist"), "artist-card", state.containers)
        artistCard.select { navigator.navigate(Screen.Artist("artist")) }
        val artist = state.currentRoute
        val albumTap = { navigator.navigateFrom(artist, Screen.Album("last-album")) }

        assertTrue(navigator.goBack())
        albumTap()
        assertEquals(Screen.Library, state.currentRoute)
        assertTrue(navigator.canGoForward)

        artistCard.select { navigator.navigate(Screen.Artist("artist")) }
        assertEquals(artist, state.currentRoute)
        albumTap()
        assertEquals(Screen.Album("last-album"), state.currentRoute)
    }

    @Test
    fun anotherLibraryTapImmediatelyReplacesAPoppedContainer() {
        val stack = NavBackStack<NavKey>(Screen.Library)
        val state = NavigationState(Screen.Library, mutableStateOf(Screen.Library), mapOf(Screen.Library to stack))
        val navigator = Navigator(state)
        val artist = Screen.Artist("artist")
        val album = Screen.Album("album")
        NavigationContainerSource(artist, "artist-card", state.containers).select { navigator.navigate(artist) }
        val popped = state.currentRoute
        assertTrue(navigator.goBack())

        NavigationContainerSource(album, "album-card", state.containers).select { navigator.navigate(album) }
        assertEquals(album.copy(containerSource = "album-card"), state.currentRoute)
        assertEquals("artist-card", state.containers.sourceFor(popped))
        assertEquals(NavigationDirection.FORWARD, state.containers.direction)
        assertFalse(navigator.canGoForward)
        assertNull(state.containers.pending)
        assertTrue(navigator.goBack())
        assertEquals(Screen.Library, state.currentRoute)
    }

    @Test
    fun everyLibraryAutoPlaylistRetainsItsContainerInBothDirections() {
        val stack = NavBackStack<NavKey>(Screen.Library)
        val state = NavigationState(Screen.Library, mutableStateOf(Screen.Library), mapOf(Screen.Library to stack))
        val navigator = Navigator(state)
        for (type in listOf("liked", "downloaded", "uploaded", "cached", "top100")) {
            val route = Screen.AutoPlaylist(type)
            NavigationContainerSource(route, "library:$type", state.containers).select { navigator.navigate(route) }
            val destination = state.currentRoute
            assertEquals("library:$type", state.containers.sourceFor(destination))
            assertFalse(state.containers.topLevelSwitch)
            assertEquals(NavigationPattern.ContainerTransform, navigationPattern(Screen.Library, destination, NavigationDirection.FORWARD))
            assertTrue(navigator.goBack())
            assertEquals(NavigationPattern.ContainerTransform, navigationPattern(destination, Screen.Library, NavigationDirection.BACK))
            assertTrue(navigator.goForward())
            assertEquals("library:$type", state.containers.sourceFor(state.currentRoute))
            navigator.goBack()
            navigator.navigate(route)
            assertNull(state.containers.sourceFor(state.currentRoute))
            assertEquals(NavigationPattern.SharedAxisX, navigationPattern(state.currentRoute, Screen.Library, NavigationDirection.BACK))
            navigator.goBack()
        }
    }

    @Test
    fun aboutArtistKeepsItsPhotoTransformOnlyForTheSameArtist() {
        val artist = Screen.Artist("artist")
        val about = Screen.AboutArtist("artist", "Artist")
        assertEquals(NavigationPattern.ContainerTransform, navigationPattern(artist, about, NavigationDirection.FORWARD))
        assertEquals(NavigationPattern.ContainerTransform, navigationPattern(about, artist, NavigationDirection.BACK))
        assertEquals(NavigationPattern.SharedAxisX, navigationPattern(artist, about.copy(id = "other"), NavigationDirection.FORWARD))
    }

    @Test
    fun hierarchyWithoutASourceUsesSharedAxis() {
        listOf(
            Screen.Settings to Screen.Storage,
            Screen.Library to Screen.AutoPlaylist("liked"),
            Screen.Library to Screen.Artist("deep-link"),
            Screen.Library to Screen.Album("deep-link"),
            Screen.Playlist("playlist") to Screen.Artist("metadata-link"),
        ).forEach { (parent, child) ->
            assertEquals(NavigationPattern.SharedAxisX, navigationPattern(parent, child, NavigationDirection.FORWARD))
            assertEquals(NavigationPattern.SharedAxisX, navigationPattern(child, parent, NavigationDirection.BACK))
        }
        assertEquals(NavigationPattern.SharedAxisZ, navigationPattern(Screen.Settings, Screen.Login, NavigationDirection.FORWARD))
        assertEquals(NavigationPattern.SharedAxisZ, navigationPattern(Screen.TokenLogin, Screen.Login, NavigationDirection.BACK))
    }

    @Test
    fun onlyNavigableMediaItemsOfferAContainer() {
        assertEquals(Screen.Album("album"), AlbumItem("album", "Album", null, emptyList()).containerDestination())
        assertEquals(Screen.Artist("artist"), ArtistItem("artist", "Artist", null).containerDestination())
        assertEquals(Screen.Playlist("playlist"), PlaylistItem("playlist", "Playlist", null).containerDestination())
        assertEquals(Screen.Podcast("podcast"), PodcastItem("podcast", "Podcast", null).containerDestination())
        assertEquals(Screen.Podcast("MPSPpodcast"), PlaylistItem("MPSPpodcast", "Podcast", null).containerDestination())
        assertNull(SongItem("song", "Song", null, emptyList(), null).containerDestination())
        assertNull(EpisodeItem("episode", "Episode", null).containerDestination())
    }

    @Test
    fun sourceBelongsToTheNavigationTriggeredByItsTap() {
        val state = NavigationContainerState()
        val card = NavigationContainerSource(Screen.Playlist("playlist"), "source", state)
        card.select {
            val destination = state.attachSource(Screen.Playlist("playlist", thumbnailHint = "cover")) as Screen.Playlist
            assertEquals("source", destination.containerSource)
            assertEquals("cover", destination.thumbnailHint)
        }
        assertNull(state.attachSource(Screen.Playlist("playlist")).containerSource)
        card.select { assertNull(state.attachSource(Screen.Artist("other")).containerSource) }
        assertFailsWith<IllegalStateException> { card.select { error("Navigation failed") } }
        assertNull(state.pending)
    }

    @Test
    fun sourceMetadataDoesNotChangeTheDestinationIdentity() {
        assertTrue(Screen.Artist("artist", containerSource = "card").hasSameDestination(Screen.Artist("artist")))
        assertTrue(Screen.Playlist("playlist", containerSource = "row").hasSameDestination(Screen.Playlist("playlist")))
        assertTrue(Screen.Album("album", containerSource = "first").hasSameDestination(Screen.Album("album", containerSource = "second")))
        assertFalse(Screen.Artist("artist").hasSameDestination(Screen.Artist("other")))
        assertFalse(Screen.Album("album").hasSameDestination(Screen.Playlist("album")))
        assertFalse(Screen.Playlist("playlist").hasSameDestination(Screen.Playlist("playlist", galleryEnabled = true)))
    }

    @Test
    fun repeatedVisitsRetainTheirOwnSource() {
        val state = NavigationContainerState()

        fun visit(source: String): Screen {
            var destination: Screen = Screen.Album("album")
            NavigationContainerSource(destination, source, state).select { destination = state.attachSource(destination) }
            return destination
        }
        val first = visit("first")
        val second = visit("second")
        assertEquals("first", state.sourceFor(first))
        assertEquals("second", state.sourceFor(second))
    }
}
