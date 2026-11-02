package com.metrolist.shared.viewmodels

import kotlin.test.Test
import kotlin.test.assertEquals

class ArtistPhotoDownloadTest {
    @Test
    fun `base name replaces path separators and drops the url extension`() {
        assertEquals(
            "AC_DC abc123",
            artistPhotoBaseName("AC/DC", "https://lastfm.freetls.fastly.net/i/u/770x0/abc123.jpg"),
        )
    }

    @Test
    fun `extension follows the response type`() {
        assertEquals("jpg", artistPhotoExtension("image/jpeg"))
        assertEquals("webp", artistPhotoExtension("image/webp"))
        assertEquals("svg", artistPhotoExtension("image/svg+xml"))
    }
}
