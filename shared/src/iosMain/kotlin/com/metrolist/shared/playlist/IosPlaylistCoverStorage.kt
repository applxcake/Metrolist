package com.metrolist.shared.playlist

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUUID
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToFile

@OptIn(ExperimentalForeignApi::class)
internal fun iosPlaylistCoverDirectory(): String =
    (NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String) + "/playlist_covers"

@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
internal suspend fun storeIosPlaylistCover(
    bytes: ByteArray?,
    previousPath: String?,
    directory: String = iosPlaylistCoverDirectory(),
    save: suspend (String?) -> Unit,
) {
    // Keep file cleanup and the database commit together if the editor leaves composition.
    withContext(NonCancellable + Dispatchers.IO) {
        val files = NSFileManager.defaultManager
        var created: String? = null
        try {
            if (bytes != null) {
                require(bytes.isNotEmpty())
                check(files.createDirectoryAtPath(directory, withIntermediateDirectories = true, attributes = null, error = null))
                val path = "$directory/${NSUUID().UUIDString}.jpg"
                created = path
                check(bytes.usePinned { NSData.create(it.addressOf(0), bytes.size.toULong()).writeToFile(path, atomically = true) })
            }
            save(created)
            created = null
            previousPath?.takeIf { it.substringBeforeLast('/') == directory }?.let {
                files.removeItemAtPath(it, error = null)
            }
        } finally {
            created?.let { files.removeItemAtPath(it, error = null) }
        }
    }
}
