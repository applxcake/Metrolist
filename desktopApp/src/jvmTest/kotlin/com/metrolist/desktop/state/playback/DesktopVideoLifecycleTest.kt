package com.metrolist.desktop.state.playback

import com.metrolist.desktop.state.app.UiState
import com.metrolist.shared.model.MUSIC_VIDEO_TYPE_OMV
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.MusicQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopVideoLifecycleTest {
    @Test
    fun audioPlaybackDoesNotResolveVideoUntilAViewerIsRequested() =
        runBlocking {
            val previousViewer = UiState.showVideoViewer
            val previousFullscreen = UiState.showVideoFullscreen
            UiState.showVideoViewer = false
            UiState.showVideoFullscreen = false
            Dispatchers.setMain(Dispatchers.Unconfined)
            val job = SupervisorJob()
            val player = MusicPlayer()
            val song = SongItem("video", "Video", null, emptyList(), null, musicVideoType = MUSIC_VIDEO_TYPE_OMV)
            var requests = 0
            var unavailable = 0
            val video =
                DesktopVideoLifecycle(
                    scope = CoroutineScope(job + Dispatchers.Default),
                    player = player,
                    queue = MusicQueue(),
                    status = { DesktopVideoPlaybackStatus(song, 1L, { false }, false, 1f, false) },
                    onUnavailable = { unavailable++ },
                    fetchSource = { _, wantVideo ->
                        check(wantVideo)
                        requests++
                        null
                    },
                )
            try {
                withTimeout(5_000L) {
                    video.attachBackgroundResource(song, 1L)
                    job.children.toList().joinAll()
                    assertEquals(0, requests)
                    assertEquals(0, unavailable)

                    UiState.showVideoViewer = true
                    video.attachBackgroundResource(song, 1L)
                    job.children.toList().joinAll()
                    assertEquals(1, requests)
                    assertEquals(1, unavailable)

                    UiState.showVideoViewer = false
                    UiState.showVideoFullscreen = true
                    video.attachBackgroundResource(song, 1L)
                    job.children.toList().joinAll()
                    assertEquals(2, requests)
                }
            } finally {
                job.cancelAndJoin()
                video.close()
                player.release()
                UiState.showVideoViewer = previousViewer
                UiState.showVideoFullscreen = previousFullscreen
                Dispatchers.resetMain()
            }
        }
}
