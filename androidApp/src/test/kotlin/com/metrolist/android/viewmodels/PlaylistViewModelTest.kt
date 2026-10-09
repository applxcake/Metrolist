package com.metrolist.android.viewmodels

import com.metrolist.shared.model.PlaylistPresentationOptions
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistViewModelTest {
    @Test
    fun loadedPlaylistPreparesRowsAndSourceIndicesTogether() =
        runTest {
            val first = SongItem(id = "duplicate", title = "First", artists = emptyList(), thumbnail = null, album = null)
            val second = first.copy(title = "Second")
            val songs = listOf(first, second)
            val loaded = prepareLoadedPlaylist(songs, listOf(first), PlaylistPresentationOptions(query = "Second"))
            assertSame(songs, loaded.songs)
            assertEquals(listOf(second), loaded.presentation.songs)
            assertEquals(0, loaded.sourceIndices[first])
            assertEquals(1, loaded.sourceIndices[second])
            assertEquals(listOf(first), loaded.suggestions)
            assertEquals(0, loaded.presentation.indexByKey[loaded.presentation.keys.single()])
        }

    @Test
    fun cancelledContinuationDoesNotCountAsCompleted() =
        runTest {
            assertFalse(Job().apply { cancel() }.joinSuccessfully())
            assertTrue(Job().apply { complete() }.joinSuccessfully())
        }
}
