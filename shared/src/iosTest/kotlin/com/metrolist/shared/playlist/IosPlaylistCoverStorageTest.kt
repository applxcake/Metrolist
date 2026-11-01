package com.metrolist.shared.playlist

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalForeignApi::class)
class IosPlaylistCoverStorageTest {
    @Test
    fun replacementAndRemovalOnlyDeletePreviouslyCommittedCover() =
        runTest {
            val directory = NSTemporaryDirectory() + NSUUID().UUIDString
            val files = NSFileManager.defaultManager
            var saved: String? = null
            try {
                storeIosPlaylistCover(byteArrayOf(1), null, directory) { saved = it }
                val first = assertNotNull(saved)
                assertTrue(files.fileExistsAtPath(first))
                storeIosPlaylistCover(byteArrayOf(2), first, directory) { next ->
                    assertTrue(files.fileExistsAtPath(first))
                    assertTrue(files.fileExistsAtPath(assertNotNull(next)))
                    saved = next
                }
                val second = assertNotNull(saved)
                assertNotEquals(first, second)
                assertFalse(files.fileExistsAtPath(first))
                assertTrue(files.fileExistsAtPath(second))
                storeIosPlaylistCover(null, second, directory) {
                    assertEquals(null, it)
                    assertTrue(files.fileExistsAtPath(second))
                    saved = it
                }
                assertEquals(null, saved)
                assertFalse(files.fileExistsAtPath(second))
            } finally {
                files.removeItemAtPath(directory, error = null)
            }
        }

    @Test
    fun failedDatabaseCommitRollsBackNewFileAndKeepsOldCover() =
        runTest {
            val directory = NSTemporaryDirectory() + NSUUID().UUIDString
            val files = NSFileManager.defaultManager
            var saved: String? = null
            try {
                storeIosPlaylistCover(byteArrayOf(1), null, directory) { saved = it }
                val first = assertNotNull(saved)
                var staged: String? = null
                val replacement =
                    runCatching {
                        storeIosPlaylistCover(byteArrayOf(2), first, directory) {
                            staged = it
                            error("Database unavailable")
                        }
                    }
                assertTrue(replacement.isFailure)
                assertTrue(files.fileExistsAtPath(first))
                assertFalse(files.fileExistsAtPath(assertNotNull(staged)))
                assertEquals(first, saved)
                val removal =
                    runCatching {
                        storeIosPlaylistCover(null, first, directory) { error("Database unavailable") }
                    }
                assertTrue(removal.isFailure)
                assertTrue(files.fileExistsAtPath(first))
            } finally {
                files.removeItemAtPath(directory, error = null)
            }
        }

    @Test
    fun cleanupDoesNotDeleteFilesOutsideCoverDirectory() =
        runTest {
            val root = NSTemporaryDirectory() + NSUUID().UUIDString
            val files = NSFileManager.defaultManager
            var foreign: String? = null
            try {
                storeIosPlaylistCover(byteArrayOf(1), null, "$root/other") { foreign = it }
                storeIosPlaylistCover(byteArrayOf(2), foreign, "$root/covers") { }
                assertTrue(files.fileExistsAtPath(assertNotNull(foreign)))
                val empty =
                    runCatching {
                        storeIosPlaylistCover(byteArrayOf(), foreign, "$root/covers") { error("Must not save empty images") }
                    }
                assertTrue(empty.isFailure)
                assertTrue(files.fileExistsAtPath(assertNotNull(foreign)))
            } finally {
                files.removeItemAtPath(root, error = null)
            }
        }
}
