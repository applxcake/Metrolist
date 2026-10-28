package com.metrolist.android.playback

import android.content.pm.ProviderInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.media3.common.Timeline
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageResult
import coil3.request.SuccessResult
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueEntry
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.storage.ResizableImageDiskCache
import com.metrolist.shared.utils.bucketedArtworkUrl
import com.russhwolf.settings.MapSettings
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.FileNotFoundException
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class MediaArtworkProviderTest {
    @Test
    @OptIn(DelicateCoilApi::class)
    fun fetchedArtworkRemainsReadableWhenDiskCachingIsDisabledOrAbsent() {
        val context = RuntimeEnvironment.getApplication()
        val directory = Files.createTempDirectory("media-artwork-disabled").toFile()
        val disabledCache = ResizableImageDiskCache(directory.toOkioPath(), 0)
        try {
            for (cache in listOf(disabledCache, null)) {
                val loader =
                    ImageLoader
                        .Builder(context)
                        .diskCache(cache)
                        .components {
                            add(
                                object : Interceptor {
                                    override suspend fun intercept(chain: Interceptor.Chain): ImageResult =
                                        SuccessResult(
                                            image = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).asImage(),
                                            request = chain.request,
                                            dataSource = DataSource.NETWORK,
                                        )
                                },
                            )
                        }.build()
                SingletonImageLoader.setUnsafe(loader)
                try {
                    val uri = mediaArtworkUri(context, "https://lh3.googleusercontent.com/uncached=s512")!!
                    val provider = MediaArtworkProvider()
                    provider.attachInfo(context, ProviderInfo().apply { authority = "${context.packageName}.media-artwork" })
                    val bytes = ParcelFileDescriptor.AutoCloseInputStream(provider.openFile(uri, "r")).use { it.readBytes() }
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    assertEquals(8, bitmap.width)
                    assertEquals(8, bitmap.height)
                    assertEquals(null, cache?.openSnapshot(uri.getQueryParameter("key")!!))
                    assertEquals(0, context.cacheDir.listFiles()!!.count { it.name.startsWith("media-artwork-") })
                } finally {
                    SingletonImageLoader.reset()
                    loader.shutdown()
                }
            }
        } finally {
            disabledCache.shutdown()
            directory.deleteRecursively()
        }
    }

    @Test
    @OptIn(DelicateCoilApi::class)
    fun cachedSizeVariantIsReadableThroughProviderAndSessionMetadata() {
        val context = RuntimeEnvironment.getApplication()
        val directory = Files.createTempDirectory("media-artwork").toFile()
        val cache =
            DiskCache
                .Builder()
                .directory(directory.toOkioPath())
                .maxSizeBytes(1024 * 1024)
                .build()
        var fetches = 0
        val loader =
            ImageLoader
                .Builder(context)
                .diskCache(cache)
                .components {
                    add(
                        object : Interceptor {
                            override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
                                fetches++
                                cache.openEditor(chain.request.diskCacheKey!!)!!.apply {
                                    data.toFile().writeBytes(byteArrayOf(4, 5, 6))
                                    commit()
                                }
                                return ErrorResult(null, chain.request, FileNotFoundException())
                            }
                        },
                    )
                }.build()
        SingletonImageLoader.setUnsafe(loader)
        Settings.replaceSharedForTest(Settings(MapSettings()))
        try {
            val url = "https://lh3.googleusercontent.com/cover=s1200"
            val cachedUrl = bucketedArtworkUrl(url, 256)
            val song = SongItem(id = "song", title = "Song", artists = emptyList(), album = null, thumbnail = url)
            val resolver: (String?) -> Uri? = { mediaArtworkUri(context, it) }
            val itemCache = MediaSessionItemCache(resolver)
            assertEquals(
                "content",
                itemCache
                    .get(song)!!
                    .mediaMetadata.artworkUri!!
                    .scheme,
            )
            cache.openEditor(cachedUrl)!!.apply {
                data.toFile().writeBytes(byteArrayOf(1, 2, 3))
                commit()
            }
            val uri = mediaArtworkUri(context, url)!!
            assertEquals("content", uri.scheme)
            val provider = MediaArtworkProvider()
            provider.attachInfo(context, ProviderInfo().apply { authority = "${context.packageName}.media-artwork" })
            val bytes = ParcelFileDescriptor.AutoCloseInputStream(provider.openFile(uri, "r")).use { it.readBytes() }
            assertEquals(listOf<Byte>(1, 2, 3), bytes.toList())
            assertThrows(FileNotFoundException::class.java) { provider.openFile(uri, "w") }
            assertThrows(FileNotFoundException::class.java) { provider.openFile(Uri.parse("content://artwork/private/file"), "r") }
            assertThrows(FileNotFoundException::class.java) { openMediaArtwork(cache, "/etc/passwd") }
            assertEquals(uri, itemCache.get(song)!!.mediaMetadata.artworkUri)
            val timeline = mediaSessionTimeline(listOf(MusicQueueEntry(1, song)), 0, 1000, artworkUri = resolver)
            assertEquals(
                uri,
                timeline
                    .getWindow(0, Timeline.Window())
                    .mediaItem.mediaMetadata.artworkUri,
            )
            cache.remove(cachedUrl)
            assertEquals("content", mediaArtworkUri(context, url)!!.scheme)
            val fetched = ParcelFileDescriptor.AutoCloseInputStream(provider.openFile(uri, "r")).use { it.readBytes() }
            assertEquals(listOf<Byte>(4, 5, 6), fetched.toList())
            assertEquals(1, fetches)
            provider.openFile(uri, "r").close()
            assertEquals(1, fetches)
            val unapproved =
                Uri
                    .Builder()
                    .scheme("content")
                    .authority("${context.packageName}.media-artwork")
                    .appendPath("artwork")
                    .appendQueryParameter("key", "https://unapproved.example/image")
                    .build()
            cache.openEditor(unapproved.getQueryParameter("key")!!)!!.apply {
                data.toFile().writeBytes(byteArrayOf(7, 8, 9))
                commit()
            }
            assertThrows(FileNotFoundException::class.java) { provider.openFile(unapproved, "r") }
            assertEquals(1, fetches)
        } finally {
            Settings.replaceSharedForTest(null)
            SingletonImageLoader.reset()
            loader.shutdown()
            directory.deleteRecursively()
        }
    }
}
