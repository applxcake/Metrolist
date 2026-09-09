package com.metrolist.desktop.state

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeviceConnectPlaybackPolicyTest {
    private val song = SongItem(id = "track", title = "Track", thumbnail = null, artists = emptyList(), album = null)
    private val queue =
        MusicQueueSnapshot(
            displayedItems = listOf(song, song.copy()),
            originalItems = listOf(song, song.copy()),
            currentIndex = 1,
        )

    @Test
    fun synchronizedLocalEntriesCannotResolveTargetFilesystemPaths() {
        assertTrue(canResolveDeviceConnectTrack(song))
        assertFalse(canResolveDeviceConnectTrack(song.copy(isLocal = true, endpointParams = "/private/audio.wav")))
        assertFalse(canResolveDeviceConnectTrack(song.copy(id = "local_audio", endpointParams = "file:///private/audio.wav")))
    }

    @Test
    fun coordinatorRetainsPreparedCurrentOccurrenceWhenStartingSync() {
        assertTrue(deviceConnectCanReusePlayback(queue, queue.copy(), song.id, ready = true))
        assertFalse(deviceConnectCanReusePlayback(queue, queue.copy(currentIndex = 0), song.id, ready = true))
    }

    @Test
    fun strippingAccountTokensDoesNotReloadThePreparedLibraryOccurrence() {
        val librarySong = song.copy(libraryAddToken = "add-token", libraryRemoveToken = "remove-token")
        val local =
            queue.copy(
                displayedItems = listOf(librarySong, librarySong.copy()),
                originalItems = listOf(librarySong, librarySong.copy()),
            )
        assertTrue(deviceConnectCanReusePlayback(local, queue, song.id, ready = true))
        assertFalse(deviceConnectCanReusePlayback(local, queue.copy(currentIndex = 0), song.id, ready = true))
        val changed = queue.copy(displayedItems = queue.displayedItems.map { it.copy(endpointParams = "different") })
        assertFalse(deviceConnectCanReusePlayback(local, changed, song.id, ready = true))
    }

    @Test
    fun unavailableOrDifferentPlaybackCannotBeReused() {
        assertFalse(deviceConnectCanReusePlayback(queue, queue, song.id, ready = false))
        assertFalse(deviceConnectCanReusePlayback(queue, queue, "other", ready = true))
        assertFalse(deviceConnectCanReusePlayback(queue, MusicQueueSnapshot(), null, ready = true))
    }

    @Test
    fun preparedCounterpartMustReloadTheCanonicalSongEvenWhenPlayerMetadataMatches() {
        assertFalse(deviceConnectCanReusePlayback(queue, queue, song.id, ready = true, currentResourceId = "counterpart-video"))
        assertTrue(deviceConnectCanReusePlayback(queue, queue, song.id, ready = true, currentResourceId = song.id))
    }

    @Test
    fun restoringDifferentOriginalOrderMustPreserveIncomingQueue() {
        val other = song.copy(id = "other")
        val shuffled = queue.copy(displayedItems = listOf(song, other), originalItems = listOf(other, song), isShuffled = true)
        assertTrue(deviceConnectCanReusePlayback(shuffled, shuffled.copy(), other.id, ready = true))
        assertFalse(deviceConnectCanReusePlayback(shuffled, shuffled.copy(originalItems = listOf(song, other)), other.id, ready = true))
    }
}
