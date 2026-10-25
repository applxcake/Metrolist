package com.metrolist.android.playback

import android.app.Application
import android.os.Bundle
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import com.metrolist.android.constants.MediaSessionConstants
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, application = Application::class, sdk = [33])
class MediaSessionConnectionTest {
    @Test
    fun legacyConnectionCompletesBeforeStartupAndQueueRestoration() {
        val service = Robolectric.buildService(MusicService::class.java).get()
        val callback =
            Class
                .forName("${MusicService::class.java.name}\$AutomotiveSessionCallback")
                .getDeclaredConstructor(MusicService::class.java)
                .apply { isAccessible = true }
                .newInstance(service) as MediaLibrarySession.Callback
        val player = ExoPlayer.Builder(service).build()
        val session = MediaLibrarySession.Builder(service, player, callback).build()
        try {
            for (trusted in listOf(true, false)) {
                val controller =
                    MediaSession.ControllerInfo.createTestOnlyControllerInfo(
                        service.packageName,
                        0,
                        service.applicationInfo.uid,
                        MediaSession.ControllerInfo.LEGACY_CONTROLLER_VERSION,
                        0,
                        trusted,
                        Bundle.EMPTY,
                        true,
                    )
                val connection = callback.onConnectAsync(session, controller)
                assertTrue("Legacy MediaBrowser blocks main while waiting for this future", connection.isDone)
                val result = connection.get()
                assertTrue(result.isAccepted)
                if (trusted) {
                    assertTrue(result.availableSessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_GET_LIBRARY_ROOT))
                    assertTrue(result.availableSessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_GET_CHILDREN))
                    assertTrue(result.availableSessionCommands.contains(MediaSessionConstants.CommandToggleLike))
                    assertTrue(result.availableSessionCommands.contains(MediaSessionConstants.CommandToggleShuffle))
                    assertTrue(result.availableSessionCommands.contains(MediaSessionConstants.CommandToggleRepeat))
                } else {
                    assertFalse(result.availableSessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_GET_LIBRARY_ROOT))
                    assertFalse(result.availableSessionCommands.contains(MediaSessionConstants.CommandToggleLike))
                }
            }
        } finally {
            session.release()
            player.release()
        }
    }
}
