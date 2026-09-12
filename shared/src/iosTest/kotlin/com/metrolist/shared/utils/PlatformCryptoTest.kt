package com.metrolist.shared.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class PlatformCryptoTest {
    @Test
    fun md5MatchesKnownVectors() {
        assertEquals("d41d8cd98f00b204e9800998ecf8427e", md5Hex(""))
        assertEquals("900150983cd24fb0d6963f7d28e17f72", md5Hex("abc"))
        assertEquals(
            "9e107d9d372bb6826bd81d3542a419d6",
            md5Hex("The quick brown fox jumps over the lazy dog"),
        )
        assertEquals(
            "e4d909c290d0fb1ca068ffaddf22cbd0",
            md5Hex("The quick brown fox jumps over the lazy dog."),
        )
        assertEquals("b15af9cdabbaea0516866a33d8fd0f98", md5Hex("a".repeat(80)))
    }
}
