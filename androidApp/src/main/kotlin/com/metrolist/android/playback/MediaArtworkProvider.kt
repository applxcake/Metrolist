package com.metrolist.android.playback

import android.Manifest
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.net.toUri
import coil3.disk.DiskCache
import coil3.imageLoader
import com.metrolist.shared.utils.artworkCacheCandidates
import com.metrolist.shared.utils.canonicalArtworkUrl
import java.io.FileNotFoundException
import java.util.concurrent.ConcurrentHashMap

internal fun mediaArtworkUri(
    context: Context,
    url: String?,
): Uri? = mediaArtworkUri(context.packageName, context.imageLoader.diskCache, url)

internal fun mediaArtworkUri(
    packageName: String,
    cache: DiskCache?,
    url: String?,
): Uri? {
    if (url == null) return null
    for (key in (listOf(url) + artworkCacheCandidates(url, 1)).distinct()) {
        cache?.openSnapshot(key)?.use {
            if (it.data.toFile().length() > 0) {
                return Uri
                    .Builder()
                    .scheme("content")
                    .authority("$packageName.media-artwork")
                    .appendPath("artwork")
                    .appendQueryParameter("key", key)
                    .build()
            }
        }
    }
    return canonicalArtworkUrl(url).toUri()
}

/** Exposes only existing image-cache entries, never arbitrary app files or network requests. */
class MediaArtworkProvider : ContentProvider() {
    companion object {
        // Cached artwork reveals listening history, so only trusted connected media controllers may read it.
        internal val allowedPackages: MutableSet<String> = ConcurrentHashMap.newKeySet()
    }

    override fun onCreate(): Boolean = true

    override fun openFile(
        uri: Uri,
        mode: String,
    ): ParcelFileDescriptor {
        if (mode != "r" || uri.path != "/artwork") throw FileNotFoundException()
        val caller = callingPackage
        // A null caller is an in-process call, not a binder request from another app.
        if (caller != null && caller != context?.packageName && caller !in allowedPackages && !isSystemMediaUi()) {
            throw SecurityException()
        }
        val key = uri.getQueryParameter("key") ?: throw FileNotFoundException()
        val cache = context?.imageLoader?.diskCache ?: throw FileNotFoundException()
        return openMediaArtwork(cache, key)
    }

    // System UI reads session metadata artwork without connecting as a Media3 controller.
    private fun isSystemMediaUi(): Boolean =
        context?.checkCallingPermission(Manifest.permission.MEDIA_CONTENT_CONTROL) == PackageManager.PERMISSION_GRANTED

    override fun getType(uri: Uri): String = "image/*"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}

internal fun openMediaArtwork(
    cache: DiskCache,
    key: String,
): ParcelFileDescriptor =
    cache.openSnapshot(key)?.use {
        // Open the descriptor before releasing the snapshot so eviction cannot race the open.
        ParcelFileDescriptor.open(it.data.toFile(), ParcelFileDescriptor.MODE_READ_ONLY)
    } ?: throw FileNotFoundException()
