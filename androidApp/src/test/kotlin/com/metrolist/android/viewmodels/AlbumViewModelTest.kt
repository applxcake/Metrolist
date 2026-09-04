package com.metrolist.android.viewmodels

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumViewModelTest {
    @Test
    fun autoDownloadRunsOnlyForANewlyLikedPopulatedAlbum() {
        assertTrue(shouldAutoDownloadLikedAlbum(isLiked = true, autoDownloadOnLike = true, songCount = 10))
        assertFalse(shouldAutoDownloadLikedAlbum(isLiked = false, autoDownloadOnLike = true, songCount = 10))
        assertFalse(shouldAutoDownloadLikedAlbum(isLiked = true, autoDownloadOnLike = false, songCount = 10))
        assertFalse(shouldAutoDownloadLikedAlbum(isLiked = true, autoDownloadOnLike = true, songCount = 0))
    }
}
