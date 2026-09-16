package com.metrolist.shared.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class ArtworkUrlTest {
    @Test
    fun rewritesGoogleArtworkSizeAndCapsLargeRequests() {
        assertEquals(
            "https://lh3.googleusercontent.com/image=s2400-l90-rj",
            sizedArtworkUrl("https://lh3.googleusercontent.com/image=w4096-h4096-l90-rj", 4000),
        )
    }

    @Test
    fun addsDefaultSizeWhenArtworkSizeIsAbsent() {
        assertEquals(
            "https://yt3.ggpht.com/image=s544?key=value",
            sizedArtworkUrl("https://yt3.ggpht.com/image?key=value", null),
        )
    }

    @Test
    fun replacesGoogleCropTransformInsteadOfAppendingAnotherSize() {
        assertEquals(
            "https://yt3.googleusercontent.com/ytc/channel=s144-k-c0x00ffffff-no-l90-rj",
            sizedArtworkUrl(
                "https://yt3.googleusercontent.com/ytc/channel=w544-c-h544-k-c0x00ffffff-no-l90-rj",
                144,
            ),
        )
    }

    @Test
    fun removesLowResolutionYouTubeVideoTransform() {
        val refreshed =
            "https://i.ytimg.com/vi/video-id/hq720.jpg?sqp=low-resolution&rs=transform"
                .withArtworkCacheRevision(2)
        assertEquals(
            "https://i.ytimg.com/vi/video-id/hq720.jpg#metrolist-refresh=2",
            refreshed?.let(::canonicalArtworkUrl),
        )
    }

    @Test
    fun leavesLocalAndUnrelatedRemoteArtworkUntouched() {
        assertEquals("file:///music/cover.jpg", sizedArtworkUrl("file:///music/cover.jpg", 4000))
        assertEquals("https://example.com/cover.jpg", sizedArtworkUrl("https://example.com/cover.jpg", null))
        assertEquals(
            "https://i.ytimg.com/pl_c/playlist-id/studio_square_thumbnail.jpg?sqp=required",
            canonicalArtworkUrl("https://i.ytimg.com/pl_c/playlist-id/studio_square_thumbnail.jpg?sqp=required"),
        )
    }

    @Test
    fun canonicalArtworkUsesAtLeastTheStandardResolution() {
        val expected = "https://yt3.googleusercontent.com/image=s1200-l90-rj"
        assertEquals(expected, canonicalArtworkUrl("https://yt3.googleusercontent.com/image=s0-l90-rj"))
        assertEquals(expected, canonicalArtworkUrl("https://yt3.googleusercontent.com/image=s100-l90-rj"))
        assertEquals(expected, canonicalArtworkUrl("https://yt3.googleusercontent.com/image=s544-l90-rj"))
        assertEquals(expected, canonicalArtworkUrl("https://yt3.googleusercontent.com/image=w1200-h1200-l90-rj"))
        assertEquals(
            "https://yt3.googleusercontent.com/image=s2400-l90-rj",
            canonicalArtworkUrl(highResolutionArtworkUrl("https://yt3.googleusercontent.com/image=s100-l90-rj")),
        )
    }
}
