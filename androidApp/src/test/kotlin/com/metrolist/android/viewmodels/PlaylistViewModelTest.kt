package com.metrolist.android.viewmodels

import com.metrolist.shared.model.PlaylistItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistViewModelTest {
    @Test
    fun cancelledContinuationDoesNotCountAsCompleted() =
        runTest {
            assertFalse(Job().apply { cancel() }.joinSuccessfully())
            assertTrue(Job().apply { complete() }.joinSuccessfully())
        }

    @Test
    fun remoteAndCachedCopiesOfPlaylistAreDeduplicated() {
        val cached = PlaylistItem(id = "VLPL123", title = "Playlist", thumbnail = null)
        val remote = PlaylistItem(id = "PL123", title = "Playlist", thumbnail = null)

        assertEquals(listOf(cached), deduplicatePlaylists(listOf(cached, remote)))
    }
}
