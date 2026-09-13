package com.metrolist.desktop.state

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.viewmodels.HomeViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeStateFilterTest {
    @Test
    fun desktopKeepsDiscoveryAndRemovesPersonalFields() {
        val song = SongItem("song", "Song", null, emptyList(), null)
        val discovery = HomeSection("Discovery", listOf(song), browseId = "FEmusic_charts")
        val discoveryRelease = AlbumItem("discovery-release", "Discovery release", null, emptyList())
        val releaseSection = HomeSection("New releases", listOf(discoveryRelease), browseId = "FEmusic_new_releases")
        val personal = HomeSection("Localized personal title", listOf(song), isPersonal = true)
        val personalRelease = AlbumItem("personal-release", "Personal release", null, emptyList())
        val filtered =
            HomeViewModel
                .HomeUiState(
                    data = listOf(personal),
                    discoverySections = listOf(discovery, releaseSection),
                    quickPicks = listOf(song),
                    newReleases = listOf(personalRelease),
                    keepListening = listOf(song),
                    sections = listOf(personal),
                ).forDesktopDiscovery()

        assertEquals(listOf(discovery, releaseSection), filtered.data)
        assertTrue(filtered.sections.isEmpty())
        assertEquals(listOf(song), filtered.trending)
        assertEquals(listOf(discoveryRelease), filtered.newReleases)
        assertTrue(filtered.quickPicks.isEmpty())
        assertTrue(filtered.keepListening.isEmpty())
    }
}
