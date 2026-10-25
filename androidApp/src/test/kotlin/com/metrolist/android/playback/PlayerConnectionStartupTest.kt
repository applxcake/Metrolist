package com.metrolist.android.playback

import android.app.Application
import android.content.ContextWrapper
import android.content.Intent
import android.content.ServiceConnection
import androidx.media3.common.Player
import com.metrolist.android.models.PersistPlayerState
import com.metrolist.android.models.playbackPersistenceJson
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, application = Application::class, sdk = [33])
class PlayerConnectionStartupTest {
    @Test
    fun browsingRestoresPausedMetadataWithoutBindingAndFirstCommandsBindOnlyOnce() =
        runBlocking {
            val settings = Settings(MapSettings())
            Settings.replaceSharedForTest(settings)
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val song = SongItem("saved", "Saved", null, emptyList(), null, duration = 120)
                settings.persistentQueue = true
                settings.rememberShuffleAndRepeat = true
                settings.persistentPlaybackState =
                    playbackPersistenceJson.encodeToString(
                        PersistPlayerState.serializer(),
                        PersistPlayerState(
                            true,
                            Player.REPEAT_MODE_ALL,
                            false,
                            0.75f,
                            17_000,
                            0,
                            Player.STATE_READY,
                            queueTitle = "Saved queue",
                            queueSongs = listOf(song),
                        ),
                    )
                val context = BindingContext()
                val connection = PlayerConnection(context, scope)
                withTimeout(5_000) { connection.currentSong.first { it != null } }
                assertEquals(0, context.binds)
                assertFalse(connection.isConnected.value)
                assertFalse(connection.isPlaying.value)
                assertNull(connection.videoPlayer)
                assertEquals(listOf(song), connection.queueSongs.value)
                assertEquals(17_000L, connection.currentPosition.value)
                assertEquals(Player.REPEAT_MODE_ALL, connection.repeatMode.value)
                connection.togglePlayPause()
                connection.seekTo(30_000)
                connection.skipToNext()
                assertEquals(1, context.binds)
                assertFalse(connection.isConnected.value)
            } finally {
                scope.cancel()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun dismissingThePreviewClearsPersistenceWithoutStartingPlayback() =
        runBlocking {
            val settings = Settings(MapSettings())
            Settings.replaceSharedForTest(settings)
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val song = SongItem("saved", "Saved", null, emptyList(), null)
                settings.persistentQueue = true
                settings.persistentPlaybackState =
                    playbackPersistenceJson.encodeToString(
                        PersistPlayerState.serializer(),
                        PersistPlayerState(false, 0, false, 1f, 0, 0, Player.STATE_IDLE, queueSongs = listOf(song)),
                    )
                val context = BindingContext()
                val connection = PlayerConnection(context, scope)
                withTimeout(5_000) { connection.currentSong.first { it != null } }
                connection.prepareDismissal().invoke()
                assertEquals(0, context.binds)
                assertNull(connection.currentSong.value)
                assertEquals("", settings.persistentPlaybackState)
                assertEquals(emptyList<SongItem>(), connection.queueSongs.value)
            } finally {
                scope.cancel()
                Settings.replaceSharedForTest(null)
            }
        }

    private class BindingContext : ContextWrapper(RuntimeEnvironment.getApplication()) {
        var binds = 0

        override fun bindService(
            service: Intent,
            conn: ServiceConnection,
            flags: Int,
        ): Boolean {
            binds++
            return true
        }
    }
}
