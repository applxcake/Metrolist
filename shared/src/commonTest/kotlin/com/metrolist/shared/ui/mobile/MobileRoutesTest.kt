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
            MobileDeepLink.Destination(MobileRoute.Album("MPRE123", "")),
            resolveMobileDeepLink("metrolist://album?id=MPRE123"),
        )
    }

    @Test
    fun destinationLinksRequireAnIdentifier() {
        listOf("playlist", "album", "artist", "podcast", "browse", "auto-playlist").forEach { destination ->
            listOf("", "/", "?id=", "/?id=%20%20", "?type=%20").forEach { suffix ->
                assertNull(resolveMobileDeepLink("metrolist://$destination$suffix"))
            }
        }
        assertEquals(
            MobileDeepLink.Destination(MobileRoute.Artist("UC123", "")),
            resolveMobileDeepLink("metrolist://artist/UC123?id=%20"),
        )
        assertEquals(
            MobileDeepLink.Destination(MobileRoute.SongCollection("liked", "")),
            resolveMobileDeepLink("metrolist://auto-playlist?type=liked"),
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
    fun listenTogetherInvitationsKeepTheirRoomCode() {
        val expected = MobileDeepLink.Destination(MobileRoute.ListenTogether("ROOM1234"))
        assertEquals(expected, resolveMobileDeepLink("metrolist://listen-together/room1234"))
        assertEquals(expected, resolveMobileDeepLink("https://metrolist.cc/listen?code=room1234"))
        assertEquals(expected, resolveMobileDeepLink("https://METROLIST.CC/listen?code=%72oom1234"))
    }

    @Test
    fun partyLinksKeepTheirRoomCode() {
        val partyExpected = MobileDeepLink.Destination(MobileRoute.ListenTogether("LISTENTOGETHERID"))
        assertEquals(partyExpected, resolveMobileDeepLink("metrolist://party?r=listentogetherid"))
        assertEquals(partyExpected, resolveMobileDeepLink("https://metrolist.cc/party?r=listentogetherid"))
        assertEquals(
            partyExpected,
            resolveMobileDeepLink("https://feat-redesign2-metrosite.metrolist.workers.dev/party?r=listentogetherid"),
        )
        assertEquals(partyExpected, resolveMobileDeepLink("http://localhost:8080/party?r=listentogetherid"))

        val watchExpected = MobileDeepLink.Video("123456789")
        assertEquals(watchExpected, resolveMobileDeepLink("metrolist://watch?v=123456789"))
        assertEquals(watchExpected, resolveMobileDeepLink("https://metrolist.cc/watch?v=123456789"))
        assertEquals(watchExpected, resolveMobileDeepLink("https://feat-redesign2-metrosite.metrolist.workers.dev/watch?v=123456789"))
        assertEquals(watchExpected, resolveMobileDeepLink("http://localhost:8080/watch?v=123456789"))
    }

    @Test
    fun malformedOrUntrustedInvitationsAreIgnored() {
        listOf(
            "metrolist://listen-together/SHORT",
            "metrolist://listen-together/ROOM12345",
            "metrolist://listen-together/ROOM1234/extra",
            "metrolist://listen-together/ROOM123!",
            "https://metrolist.cc/listen",
            "https://metrolist.cc/listen?code=SHORT",
            "http://metrolist.cc/listen?code=ROOM1234",
            "https://example.com/listen?code=ROOM1234",
            "https://metrolist.cc.example.com/listen?code=ROOM1234",
            "https://metrolist.cc/other?code=ROOM1234",
            "https://www.youtube.com/watch?v=123456789ab",
        ).forEach { assertNull(resolveMobileDeepLink(it), it) }
    }

    @Test
    fun videoAndPlayerLinksStayDistinct() {
        assertEquals(MobileDeepLink.Video("123456789ab"), resolveMobileDeepLink("metrolist://123456789ab"))
        assertEquals(MobileDeepLink.Player, resolveMobileDeepLink("metrolist://player"))
        assertEquals(MobileDeepLink.Destination(MobileRoute.ListenTogether()), resolveMobileDeepLink("metrolist://listen-together"))
        assertNull(resolveMobileDeepLink("metrolist://unknown"))
    }
}
