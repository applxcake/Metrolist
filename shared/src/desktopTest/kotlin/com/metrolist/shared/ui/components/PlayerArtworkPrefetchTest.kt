package com.metrolist.shared.ui.components

import androidx.compose.ui.unit.IntSize
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.Uri
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Dimension
import coil3.size.Scale
import com.metrolist.shared.utils.ArtworkSizingInterceptor
import com.metrolist.shared.utils.bucketedArtworkUrl
import com.metrolist.shared.viewmodels.PlayerViewModel.PlayerUiState
import com.metrolist.shared.viewmodels.PlayerViewModel.QueueItemUiModel
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PlayerArtworkPrefetchTest {
    @Test
    fun adjacentCoversFollowQueueOrderAndRepeatBoundaries() {
        val state = PlayerUiState(queueItems = listOf(item("a"), item("b"), item("c")), currentQueueIndex = 1)
        assertEquals(listOf("c", "a"), state.adjacentArtworkUrls())
        assertEquals(listOf("b"), state.copy(currentQueueIndex = 0).adjacentArtworkUrls())
        assertEquals(listOf("b"), state.copy(currentQueueIndex = 2).adjacentArtworkUrls())
        assertEquals(listOf("b", "c"), state.copy(currentQueueIndex = 0, repeatMode = 2).adjacentArtworkUrls())
        assertEquals(listOf("a", "b"), state.copy(currentQueueIndex = 2, repeatMode = 2).adjacentArtworkUrls())
        assertEquals(listOf("b"), state.copy(currentQueueIndex = 2, repeatMode = 1).adjacentArtworkUrls())
        assertEquals(listOf("a", "c"), state.copy(queueItems = state.queueItems.reversed()).adjacentArtworkUrls())
    }

    @Test
    fun invalidIndicesMissingCoversAndDuplicateUrlsDoNotPrefetchExtraImages() {
        assertTrue(PlayerUiState().adjacentArtworkUrls().isEmpty())
        val state = PlayerUiState(queueItems = listOf(item("a")), currentQueueIndex = 0, repeatMode = 2)
        assertTrue(state.adjacentArtworkUrls().isEmpty())
        assertTrue(state.copy(currentQueueIndex = -1).adjacentArtworkUrls().isEmpty())
        assertTrue(state.copy(currentQueueIndex = 1).adjacentArtworkUrls().isEmpty())
        assertEquals(
            listOf("a"),
            state.copy(queueItems = listOf(item("a"), item("b"), item("a")), currentQueueIndex = 1).adjacentArtworkUrls(),
        )
        assertTrue(state.copy(queueItems = listOf(item(null), item("b"), item(" ")), currentQueueIndex = 1).adjacentArtworkUrls().isEmpty())
        val revised = "https://lh3.googleusercontent.com/cover=s544#metrolist-refresh=2"
        assertEquals(listOf(revised), state.copy(queueItems = listOf(item("a"), item(revised))).adjacentArtworkUrls())
    }

    @Test
    fun prefetchedPlayerRequestHitsMemoryForTheSameSizedUrlVariant() =
        runBlocking {
            val fetched = mutableListOf<String>()
            lateinit var loader: ImageLoader
            loader =
                ImageLoader
                    .Builder(PlatformContext.INSTANCE)
                    .memoryCache { MemoryCache.Builder().maxSizeBytes(32L * 1024 * 1024).build() }
                    .diskCache(null)
                    .components {
                        add(ArtworkSizingInterceptor(isNetworkConnected = { true }) { loader })
                        add(
                            Fetcher.Factory<Uri> { data, options, _ ->
                                Fetcher {
                                    fetched += data.toString()
                                    val bitmap =
                                        Bitmap().apply {
                                            allocN32Pixels(
                                                (options.size.width as Dimension.Pixels).px,
                                                (options.size.height as Dimension.Pixels).px,
                                            )
                                        }
                                    ImageFetchResult(bitmap.asImage(), isSampled = true, dataSource = DataSource.NETWORK)
                                }
                            },
                        )
                    }.build()
            try {
                for ((url, size) in listOf(
                    "https://lh3.googleusercontent.com/cover=s544#metrolist-refresh=2" to IntSize(900, 900),
                    "https://lh3.googleusercontent.com/fullscreen=s544" to IntSize(1300, 1800),
                    "https://i.ytimg.com/vi/video/hqdefault.jpg?sqp=small&rs=signature" to IntSize(1000, 700),
                )) {
                    val template =
                        ImageRequest
                            .Builder(
                                PlatformContext.INSTANCE,
                            ).data("current")
                            .size(size.width, size.height)
                            .scale(Scale.FILL)
                            .build()
                    val prefetch = artworkPrefetchRequests(template, size, listOf("current", url, url, " ")).single()
                    assertEquals(template.scale, prefetch.scale)
                    assertEquals(template.sizeResolver.size(), prefetch.sizeResolver.size())
                    val prefetched = assertIs<SuccessResult>(loader.execute(prefetch))
                    val displayed = assertIs<SuccessResult>(loader.execute(template.newBuilder().data(url).build()))
                    assertEquals(DataSource.MEMORY_CACHE, displayed.dataSource)
                    assertEquals(prefetched.memoryCacheKey, displayed.memoryCacheKey)
                    assertEquals(bucketedArtworkUrl(url, maxOf(size.width, size.height)), fetched.last())
                }
                assertEquals(3, fetched.size)
                val request = ImageRequest.Builder(PlatformContext.INSTANCE).data("current").build()
                assertTrue(artworkPrefetchRequests(request, IntSize.Zero, listOf("next")).isEmpty())
            } finally {
                loader.shutdown()
            }
        }

    private fun item(url: String?) = QueueItemUiModel(id = "song", title = "Song", artists = "", thumbnail = url, duration = null)
}
