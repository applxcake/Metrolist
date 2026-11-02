package com.metrolist.shared.ui.screens

import com.metrolist.shared.viewmodels.ArtistPhoto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ArtistPhotoSelectionTest {
    @Test
    fun shrinkingAndReorderingKeepsTheSelectedPhotoOrTheNearestRemainingPage() {
        val original = List(20) { ArtistPhoto("photo-$it") }
        val selected = original[15].url
        val replacement = listOf(original[19], original[15], original[3], original[2], original[1])

        assertEquals(1, artistPhotoIndex(replacement, selected, 15))
        assertEquals(selected, replacement[artistPhotoIndex(replacement, selected, 15)!!].url)
        assertEquals(4, artistPhotoIndex(original.take(5), selected, 15))
        assertEquals(0, artistPhotoIndex(original.take(1), selected, 4))
        assertNull(artistPhotoIndex(emptyList(), selected, 15))
        assertEquals(0, artistPhotoIndex(original, null, -1))
    }
}
