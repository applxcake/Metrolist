package com.metrolist.android.playback

import android.app.Application
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.player.shouldShowMusicVideoSurface
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, application = Application::class, sdk = [33])
class AndroidVideoModeSelectionTest {
    @Test
    fun explicitVideoSelectionEnablesTheViewerBeforePlaybackWithoutSwappingThePreviousSong() =
        runTest {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            try {
                val player =
                    Proxy.newProxyInstance(
                        AndroidPlaybackPlayer::class.java.classLoader,
                        arrayOf(AndroidPlaybackPlayer::class.java),
                    ) { _, method, _ ->
                        when (method.name) {
                            "getCurrentPlaybackResource" -> MutableStateFlow<PlaybackResource?>(null)
                            "getWantsPlaybackState" -> MutableStateFlow(false)
                            else -> error("Unexpected player call: ${method.name}")
                        }
                    } as AndroidPlaybackPlayer
                val controller =
                    AndroidVideoModeController(
                        RuntimeEnvironment.getApplication(),
                        player,
                        backgroundScope,
                        MusicVideoResolver(settings = Settings.shared),
                        withPlaybackLoading = { error("Selecting the next queue must not resolve the previous song") },
                        fetchPlaybackResource = { _, _ -> error("Selecting the next queue must not fetch the previous song") },
                        onError = { error(it) },
                    )
                val video = SongItem("4CmYE-fbVWc", "Nothing on Me", null, emptyList(), null, musicVideoType = "MUSIC_VIDEO_TYPE_OMV")
                val track = video.copy(id = "obGydj8nf7o", musicVideoType = "MUSIC_VIDEO_TYPE_ATV")

                controller.selectVideoForQueue(track)
                assertFalse(controller.isVideoViewerVisible.value)
                controller.selectVideoForQueue(video)
                assertTrue(Settings.shared.videoViewerVisible)
                assertTrue(controller.isVideoViewerVisible.value)
                assertFalse(controller.isVideoModeActive.value)

                controller.onQueuePlaybackStarted(video, hasVideo = true)
                assertTrue(
                    shouldShowMusicVideoSurface(controller.isVideoModeActive.value, controller.isVideoViewerVisible.value, hasVideo = true),
                )

                controller.clearVideoMode(resetViewerPreference = true)
                controller.onQueuePlaybackStarted(track, hasVideo = false)
                assertFalse(controller.isVideoModeActive.value)
                assertFalse(controller.isVideoViewerVisible.value)
                assertFalse(Settings.shared.videoViewerVisible)
            } finally {
                Settings.replaceSharedForTest(null)
            }
        }
}
