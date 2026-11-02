package com.metrolist.shared.viewmodels

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ArtistPhotoDownloadTest {
    @Test
    fun `base name replaces path separators and drops the url extension`() {
        assertEquals(
            "AC_DC abc123",
            artistPhotoBaseName("AC/DC", "https://lastfm.freetls.fastly.net/i/u/770x0/abc123.jpg"),
        )
    }

    @Test
    fun `file names exclude URL queries and sanitize both artist and image names`() {
        assertEquals("Artist photo", artistPhotoBaseName("Artist", "https://example.com/photo?size=large#preview"))
        assertEquals("AC_DC_ portrait_2", artistPhotoBaseName("AC/DC\n", "https://example.com/portrait:2.jpg"))
    }

    @Test
    fun `extensions cannot introduce a path into a photo file name`() {
        assertEquals("jpg", artistPhotoExtension("image/jpeg"))
        assertEquals("webp", artistPhotoExtension("image/webp"))
        assertEquals("svg", artistPhotoExtension("image/svg+xml"))
        for (mime in listOf("image/../../photo", "image/..\\photo", "image/", "image/png\n")) {
            assertFailsWith<IllegalArgumentException> { artistPhotoExtension(mime) }
        }
    }
}
