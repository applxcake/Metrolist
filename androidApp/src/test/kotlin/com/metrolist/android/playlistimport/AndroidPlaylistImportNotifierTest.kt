package com.metrolist.android.playlistimport

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContextWrapper
import android.content.res.Resources
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class AndroidPlaylistImportNotifierTest {
    @Test
    fun existingResultChannelDoesNotMakeProgressAlert() {
        val context =
            object : ContextWrapper(RuntimeEnvironment.getApplication()) {
                @Suppress("DEPRECATION")
                private val labels =
                    object : Resources(baseContext.assets, baseContext.resources.displayMetrics, baseContext.resources.configuration) {
                        override fun getString(id: Int): String = id.toString()
                    }

                override fun getResources(): Resources = labels
            }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("playlist_import", "Imports", NotificationManager.IMPORTANCE_DEFAULT))
        repeat(2) { AndroidPlaylistImportNotifier.ensureChannel(context) }
        assertEquals(
            NotificationManager.IMPORTANCE_LOW,
            manager.getNotificationChannel(AndroidPlaylistImportNotifier.CHANNEL_ID).importance,
        )
        assertEquals(
            NotificationManager.IMPORTANCE_DEFAULT,
            manager.getNotificationChannel(AndroidPlaylistImportNotifier.RESULT_CHANNEL_ID).importance,
        )
    }
}
