package com.metrolist.shared.ui.mobile

import com.metrolist.shared.model.PlaylistItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MobileRoutesTest {
    @Test
    fun searchLinkTrimsQueryAndKeepsTabSelection() {
        assertEquals(MobileDeepLink.Tab(MobileRoute.Search, "song"), resolveMobileDeepLink("metrolist://search?q=%20song%20"))
        assertEquals(MobileDeepLink.Tab(MobileRoute.Search), resolveMobileDeepLink("metrolist://search?q=%20%20"))
    }

    @Test
    fun destinationLinksKeepTheirRouteAndId() {
        assertEquals(
            MobileDeepLink.Destination(MobileRoute.Playlist("PL123", "")),
            resolveMobileDeepLink("metrolist://playlist/ignored?id=PL123"),
        )
        assertEquals(
            MobileDeepLink.Destination(MobileRoute.Browse(MobileBrowseDestination("FEtest", null, ""))),
            resolveMobileDeepLink("metrolist://browse/FEtest"),
        )
        assertEquals(
            MobileDeepLink.Destination(MobileRoute.Album("album", "")),
            resolveMobileDeepLink("metrolist://album/"),
        )
    }

    @Test
    fun playlistsKeepLocalLikedAndPodcastRoutes() {
        assertEquals(
            MobileRoute.SongCollection("local", "Mine", "LP123"),
            routeForMobileItem(PlaylistItem("LP123", "Mine", null, isLocal = true)),
        )
        assertEquals(
            MobileRoute.SongCollection("liked", "Liked"),
            routeForMobileItem(PlaylistItem("VLLM", "Liked", null)),
        )
        assertEquals(
            MobileRoute.Podcast("MPSP123", "Show"),
            routeForMobileItem(PlaylistItem("MPSP123", "Show", null)),
        )
    }

    @Test
    fun videoAndPlayerLinksStayDistinct() {
        assertEquals(MobileDeepLink.Video("123456789ab"), resolveMobileDeepLink("metrolist://123456789ab"))
        assertEquals(MobileDeepLink.Player, resolveMobileDeepLink("metrolist://player"))
        assertNull(resolveMobileDeepLink("metrolist://unknown"))
    }
}
