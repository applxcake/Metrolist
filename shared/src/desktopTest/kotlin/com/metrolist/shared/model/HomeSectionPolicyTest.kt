package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeSectionPolicyTest {
    @Test
    fun excludesLibraryAndPersonalSectionsWithoutUsingTitles() {
        assertFalse(HomeSection("Bibliotheque", listOf(song()), browseId = "FEmusic_library_landing").isDesktopHomeDiscoverySection())
        assertFalse(HomeSection("", listOf(song()), hasTitle = false).isDesktopHomeDiscoverySection())
        assertFalse(HomeSection("", listOf(PlaylistItem("VLPL_local", "", null))).isDesktopHomeDiscoverySection())
        assertFalse(HomeSection("Tracks", listOf(song()), isPersonal = true).isDesktopHomeDiscoverySection())
        assertFalse(HomeSection("Titres", listOf(song()), isPersonal = true).isDesktopHomeDiscoverySection())
    }

    @Test
    fun keepsApiDiscoverySections() {
        assertTrue(HomeSection("Artiste", listOf(song()), browseId = "FEmusic_artist_channel").isDesktopHomeDiscoverySection())
        assertTrue(HomeSection("Decouvertes", listOf(song()), browseId = "FEmusic_home").isDesktopHomeDiscoverySection())
        assertTrue(
            HomeSection(
                "Selection editoriale",
                listOf(PlaylistItem("PL_editorial", "Selection", null)),
                browseId = "FEmusic_community",
            ).isDesktopHomeDiscoverySection(),
        )
    }

    private fun song() = SongItem("song", "Song", null, emptyList(), null)
}
