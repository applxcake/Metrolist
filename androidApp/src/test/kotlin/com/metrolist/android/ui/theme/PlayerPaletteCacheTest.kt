package com.metrolist.android.ui.theme

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.SuccessResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class PlayerPaletteCacheTest {
    private val context get() = RuntimeEnvironment.getApplication()

    private fun loader(onRequest: suspend () -> Unit): ImageLoader =
        ImageLoader
            .Builder(context)
            .components {
                add(
                    Interceptor { chain ->
                        onRequest()
                        SuccessResult(
                            image = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).asImage(),
                            request = chain.request,
                            dataSource = DataSource.NETWORK,
                        )
                    },
                )
            }.build()

    @Test
    fun concurrentSizeVariantsShareExtractionButKeepCallerFallbacks() =
        runBlocking {
            val requests = AtomicInteger()
            val loader = loader { requests.incrementAndGet() }
            try {
                val results =
                    listOf(Color.Red, Color.Blue)
                        .mapIndexed { index, fallback ->
                            async {
                                PlayerColorExtractor
                                    .extractColors(
                                        context,
                                        loader,
                                        "https://lh3.googleusercontent.com/palette-concurrent=s${100 + index * 100}",
                                        fallback,
                                    )!!
                                    .dominant
                            }
                        }.awaitAll()
                assertEquals(listOf(Color.Red, Color.Blue), results)
                assertEquals(1, requests.get())
            } finally {
                loader.shutdown()
            }
        }

    @Test
    fun paletteCacheEvictsOldEntries() =
        runBlocking {
            val requests = AtomicInteger()
            val loader = loader { requests.incrementAndGet() }
            try {
                repeat(34) { index ->
                    PlayerColorExtractor.extractColors(context, loader, "https://palette.invalid/eviction-$index", Color.Black)
                }
                PlayerColorExtractor.extractColors(context, loader, "https://palette.invalid/eviction-0", Color.Black)
                assertEquals(35, requests.get())
            } finally {
                loader.shutdown()
            }
        }

    @Test
    fun cancelledExtractionReleasesCacheLockAndCanRetry() =
        runBlocking {
            val requests = AtomicInteger()
            val started = CompletableDeferred<Unit>()
            val loader =
                loader {
                    if (requests.incrementAndGet() == 1) {
                        started.complete(Unit)
                        awaitCancellation()
                    }
                }
            try {
                val first =
                    launch {
                        PlayerColorExtractor.extractColors(context, loader, "https://palette.invalid/cancel", Color.Red)
                    }
                started.await()
                first.cancelAndJoin()
                val retried = PlayerColorExtractor.extractColors(context, loader, "https://palette.invalid/cancel", Color.Blue)
                assertEquals(Color.Blue, retried!!.dominant)
                assertEquals(2, requests.get())
            } finally {
                loader.shutdown()
            }
        }
}
