package com.metrolist.shared.ui.mobile

import com.metrolist.shared.model.PlaylistItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MobilePlaylistEditorTest {
    private val playlist = PlaylistItem(id = "LPtest", title = "Local", author = null, songCount = null, thumbnail = null, isLocal = true)

    @Test
    fun renameTrimsNameAndCannotBeDismissedOrSubmittedTwiceWhileSaving() =
        runTest {
            val pending = CompletableDeferred<Result<Unit>>()
            val calls = mutableListOf<Pair<String, String>>()
            val editor =
                MobilePlaylistEditor(backgroundScope, { id, name ->
                    calls += id to name
                    pending.await()
                }, { error("Unexpected delete") })
            editor.show(playlist, deleting = false)
            editor.name = "  "
            editor.confirm()
            assertFalse(editor.busy)
            editor.name = " Updated "
            editor.confirm()
            editor.confirm()
            editor.dismiss()
            editor.show(playlist.copy(id = "LPother"), deleting = true)
            runCurrent()
            assertEquals(listOf("LPtest" to "Updated"), calls)
            assertEquals(playlist, editor.playlist)
            pending.complete(Result.success(Unit))
            runCurrent()
            assertNull(editor.playlist)
            assertFalse(editor.busy)
        }

    @Test
    fun failedDeleteRetainsPlaylistAndCanBeRetried() =
        runTest {
            var attempts = 0
            val editor =
                MobilePlaylistEditor(backgroundScope, { _, _ -> error("Unexpected rename") }, { id ->
                    assertEquals(playlist.id, id)
                    attempts++
                    if (attempts == 1) Result.failure(IllegalStateException()) else Result.success(Unit)
                })
            editor.show(playlist, deleting = true)
            editor.confirm()
            runCurrent()
            assertTrue(editor.failed)
            assertEquals(playlist, editor.playlist)
            assertFalse(editor.busy)
            editor.confirm()
            runCurrent()
            assertNull(editor.playlist)
            assertFalse(editor.failed)
        }

    @Test
    fun ownedRemotePlaylistCanBeRenamedAndDeletedWhileAuthenticated() =
        runTest {
            var authenticated = true
            val renamed = mutableListOf<Pair<String, String>>()
            val deleted = mutableListOf<String>()
            val remote = playlist.copy(id = "PLremote", isLocal = false, isEditable = true)
            val editor =
                MobilePlaylistEditor(
                    backgroundScope,
                    { id, name ->
                        renamed += id to name
                        Result.success(Unit)
                    },
                    { id ->
                        deleted += id
                        Result.success(Unit)
                    },
                    canEditRemote = { authenticated },
                )
            editor.show(remote.copy(isEditable = false), deleting = true)
            assertNull(editor.playlist)
            editor.show(remote, deleting = false)
            editor.name = " Updated "
            editor.confirm()
            runCurrent()
            assertEquals(listOf("PLremote" to "Updated"), renamed)
            editor.show(remote, deleting = true)
            authenticated = false
            editor.confirm()
            runCurrent()
            assertTrue(editor.failed)
            assertTrue(deleted.isEmpty())
            authenticated = true
            editor.confirm()
            runCurrent()
            assertEquals(listOf("PLremote"), deleted)
            assertNull(editor.playlist)
        }

    @Test
    fun remotePlaylistsAreNotTreatedAsLocalEdits() =
        runTest {
            val editor = MobilePlaylistEditor(backgroundScope, { _, _ -> error("Unexpected rename") }, { error("Unexpected delete") })
            editor.show(playlist.copy(isLocal = false), deleting = true)
            editor.confirm()
            assertNull(editor.playlist)
            assertFalse(editor.busy)
        }
}
