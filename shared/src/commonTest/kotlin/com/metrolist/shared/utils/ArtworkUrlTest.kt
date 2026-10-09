package com.metrolist.shared.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class ArtworkUrlTest {
    @Test
    fun cacheKeepsSizeAndRevisionIndependentAndEvictsLeastRecentlyUsed() {
        val cache = ArtworkUrlCache(capacity = 2)
        var calls = 0

        fun lookup(
            url: String,
            size: Int,
        ) = cache.get(url, size) {
            calls++
            "$url=$size"
        }
        assertEquals("art=256", lookup("art", 256))
        assertEquals("art=1200", lookup("art", 1200))
        assertEquals("art=256", lookup("art", 256))
        assertEquals(2, calls)
        assertEquals("art#revision=2=256", lookup("art#revision=2", 256))
        lookup("art", 256)
        assertEquals(3, calls)
        lookup("art", 1200)
        assertEquals(4, calls)
    }

    @Test
    fun cacheCandidatesIncludeLargerLegacyArtworkWithoutCrossingRevisionOrSizeBoundaries() {
        val url = "https://yt3.googleusercontent.com/image=s1200-l90-rj?key=value#metrolist-refresh=4"
        assertEquals(
            listOf(256, 544, 1200, 2400).map { sizedArtworkUrl(url, it) },
            artworkCacheCandidates(url, 128),
        )
        assertEquals(listOf(1200, 2400).map { sizedArtworkUrl(url, it) }, artworkCacheCandidates(url, 600))
        assertEquals(listOf(sizedArtworkUrl(url, 2400)), artworkCacheCandidates(url, 4096))
        assertEquals(listOf("file:///cover.jpg"), artworkCacheCandidates("file:///cover.jpg", 128))
    }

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
    fun resolvedSizeSelectsTheSourceBucketInsteadOfTheOriginalUrlSize() {
        val large = "https://yt3.googleusercontent.com/image=s2400-l90-rj#metrolist-refresh=3"
        listOf(1 to 256, 226 to 256, 256 to 256, 257 to 544, 544 to 544, 545 to 1200, 1200 to 1200, 1201 to 2400, 4096 to 2400)
            .forEach { (resolved, bucket) ->
                assertEquals(
                    "https://yt3.googleusercontent.com/image=s$bucket-l90-rj#metrolist-refresh=3",
                    bucketedArtworkUrl(large, resolved),
                )
            }
    }

    @Test
    fun equivalentSourceTransformsShareABucketAndKeepRevisionAndQuery() {
        val expected = "https://yt3.googleusercontent.com/image=s256-l90-rj?key=value#metrolist-refresh=4"
        listOf("s1200", "w544-c-h544").forEach { transform ->
            val url = "https://yt3.googleusercontent.com/image=$transform-l90-rj?key=value#metrolist-refresh=4"
            assertEquals(expected, bucketedArtworkUrl(url, 200))
        }
        assertEquals("file:///cover.jpg", bucketedArtworkUrl("file:///cover.jpg", 200))
        assertEquals("https://example.com/cover.jpg", bucketedArtworkUrl("https://example.com/cover.jpg", 200))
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
