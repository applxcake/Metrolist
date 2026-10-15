package com.metrolist.android.playback

import android.content.pm.ProviderInfo
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.media3.common.Timeline
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueEntry
import com.metrolist.shared.settings.Settings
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
    fun cachedSizeVariantIsReadableThroughProviderAndSessionMetadata() {
        val context = RuntimeEnvironment.getApplication()
        val directory = Files.createTempDirectory("media-artwork").toFile()
        val cache =
            DiskCache
                .Builder()
                .directory(directory.toOkioPath())
                .maxSizeBytes(1024 * 1024)
                .build()
        val loader = ImageLoader.Builder(context).diskCache(cache).build()
        SingletonImageLoader.setUnsafe(loader)
        Settings.replaceSharedForTest(Settings(MapSettings()))
        try {
            val url = "https://lh3.googleusercontent.com/cover=s1200"
            val cachedUrl = bucketedArtworkUrl(url, 256)
            val song = SongItem(id = "song", title = "Song", artists = emptyList(), album = null, thumbnail = url)
            val resolver: (String?) -> Uri? = { mediaArtworkUri(context, it) }
            val itemCache = MediaSessionItemCache(resolver)
            assertEquals(
                "https",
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
            assertEquals("https", mediaArtworkUri(context, url)!!.scheme)
            assertThrows(FileNotFoundException::class.java) { provider.openFile(uri, "r") }
        } finally {
            Settings.replaceSharedForTest(null)
            SingletonImageLoader.reset()
            loader.shutdown()
            directory.deleteRecursively()
        }
    }
}
