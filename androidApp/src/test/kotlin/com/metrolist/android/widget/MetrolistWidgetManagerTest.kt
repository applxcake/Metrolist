package com.metrolist.android.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.room.Room
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.SuccessResult
import com.metrolist.shared.db.MusicDatabase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAppWidgetManager
import org.robolectric.util.ReflectionHelpers
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33], shadows = [RecordingAppWidgetManager::class])
class MetrolistWidgetManagerTest {
    @Test(timeout = 10_000)
    fun playlistRefreshCannotPublishAnOldSongAfterArtworkSuspends() =
        runBlocking {
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val publications = CopyOnWriteArrayList<String>()
            withManager(onRequest = { uri ->
                if (uri == "slow") {
                    started.complete(Unit)
                    release.await()
                }
            }) { context, _, playlist ->
                // Remember playback before installing a widget, then simulate a quick-pick refresh.
                playlist.updateWidgets("old", "artist", "slow", false, false)
                val widgets = shadowOf(AppWidgetManager.getInstance(context)) as RecordingAppWidgetManager
                widgets.bindAppWidgetId(1, ComponentName(context, PlaylistWidgetReceiver::class.java))
                widgets.onUpdate = { publications += ReflectionHelpers.getField<String>(playlist, "cachedArtworkUri") }
                val refresh = launch { playlist.refreshWidgetsFromLastState() }
                started.await()
                val playback =
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        playlist.updateWidgets("new", "artist", "fast", false, true)
                    }
                release.complete(Unit)
                refresh.join()
                playback.join()
                assertFalse(publications.contains("slow"))
                assertEquals("fast", publications.last())
                assertEquals("new", ReflectionHelpers.getField<WidgetState>(playlist, "lastWidgetState").title)
            }
        }

    @Test
    fun artworkRequiresAConsumerAndCircularArtworkIsAddedToAWarmCacheOnlyForTurntables() =
        runBlocking {
            val requests = mutableListOf<String>()
            withManager(onRequest = { requests += it }) { context, manager, playlistManager ->
                manager.update("cover")
                assertEquals(emptyList<String>(), requests)
                assertEquals("cover", ReflectionHelpers.getField<WidgetState>(playlistManager, "lastWidgetState").title)

                val widgets = shadowOf(AppWidgetManager.getInstance(context))
                widgets.bindAppWidgetId(1, ComponentName(context, MusicWidgetReceiver::class.java))
                manager.update("cover")
                assertEquals(listOf("cover"), requests)
                assertNull(circularArtwork(manager))

                widgets.bindAppWidgetId(2, ComponentName(context, TurntableWidgetReceiver::class.java))
                manager.update("cover")
                val circular = circularArtwork(manager)
                assertNotNull(circular)
                manager.update("cover")
                assertSame(circular, circularArtwork(manager))
                assertEquals(listOf("cover"), requests)

                manager.updateIdleMusicWidgets(intArrayOf())
                manager.updateIdleTurntableWidgets(intArrayOf())
                assertSame(circular, circularArtwork(manager))
            }
        }

    @Test(timeout = 10_000)
    fun slowArtworkCannotOvertakeANewerSnapshotOrReplaceItsCache() =
        runBlocking {
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val requests = CopyOnWriteArrayList<String>()
            val publications = CopyOnWriteArrayList<String>()
            val callerThread = Thread.currentThread()
            withManager(onRequest = { uri ->
                assertFalse(Thread.currentThread() === callerThread)
                requests += uri
                if (uri == "slow") {
                    started.complete(Unit)
                    release.await()
                }
            }) { context, manager, _ ->
                val widgets = shadowOf(AppWidgetManager.getInstance(context)) as RecordingAppWidgetManager
                widgets.bindAppWidgetId(1, ComponentName(context, MusicWidgetReceiver::class.java))
                widgets.onUpdate = {
                    assertFalse(Thread.currentThread() === callerThread)
                    publications += ReflectionHelpers.getField<String>(manager, "cachedArtworkUri")
                }
                val older = launch { manager.update("slow") }
                started.await()
                val newer = launch(start = CoroutineStart.UNDISPATCHED) { manager.update("fast") }
                try {
                    assertFalse(newer.isCompleted)
                    assertEquals(listOf("slow"), requests.toList())
                } finally {
                    release.complete(Unit)
                }
                older.join()
                newer.join()
                assertEquals(listOf("slow", "fast"), publications.toList())
                manager.update("fast")
                assertEquals(listOf("slow", "fast"), requests.toList())
            }
        }

    @Test(timeout = 10_000)
    fun cancellingArtworkLoadReleasesTheUpdateLockForARetry() =
        runBlocking {
            val started = CompletableDeferred<Unit>()
            var requests = 0
            withManager(onRequest = {
                requests++
                if (requests == 1) {
                    started.complete(Unit)
                    awaitCancellation()
                }
            }) { context, manager, _ ->
                shadowOf(AppWidgetManager.getInstance(context)).bindAppWidgetId(1, ComponentName(context, MusicWidgetReceiver::class.java))
                val cancelled = launch { manager.update("cover") }
                started.await()
                cancelled.cancelAndJoin()
                manager.update("cover")
                assertEquals(2, requests)
            }
        }

    private fun circularArtwork(manager: MetrolistWidgetManager): Bitmap? = ReflectionHelpers.getField(manager, "cachedCircularAlbumArt")

    private suspend fun MetrolistWidgetManager.update(artworkUri: String) = updateWidgets(artworkUri, "artist", artworkUri, false, false)

    private suspend fun withManager(
        onRequest: suspend (String) -> Unit,
        block: suspend (Context, MetrolistWidgetManager, PlaylistWidgetManager) -> Unit,
    ) {
        val context =
            object : ContextWrapper(RuntimeEnvironment.getApplication()) {
                @Suppress("DEPRECATION")
                private val labels =
                    object : Resources(baseContext.assets, baseContext.resources.displayMetrics, baseContext.resources.configuration) {
                        override fun getString(id: Int): String = id.toString()
                    }

                override fun getResources(): Resources = labels
            }
        val database = Room.inMemoryDatabaseBuilder(context, MusicDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val loader =
            ImageLoader
                .Builder(context)
                .components {
                    add(
                        Interceptor { chain ->
                            onRequest(chain.request.data as String)
                            SuccessResult(
                                image = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).asImage(),
                                request = chain.request,
                                dataSource = DataSource.NETWORK,
                            )
                        },
                    )
                }.build()
        try {
            val playlistManager = PlaylistWidgetManager(context, database, scope, loader)
            block(context, MetrolistWidgetManager(context, playlistManager, loader), playlistManager)
        } finally {
            scope.cancel()
            loader.shutdown()
            database.close()
        }
    }
}

@Implements(AppWidgetManager::class)
class RecordingAppWidgetManager : ShadowAppWidgetManager() {
    var onUpdate: () -> Unit = {}

    @Implementation
    public override fun updateAppWidget(
        appWidgetId: Int,
        views: RemoteViews,
    ) {
        onUpdate()
    }
}
