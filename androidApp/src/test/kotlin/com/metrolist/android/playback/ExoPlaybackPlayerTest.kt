package com.metrolist.android.playback

import android.app.Application
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.metrolist.shared.deviceconnect.DcLocalPlaybackState
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, application = Application::class, sdk = [33])
class ExoPlaybackPlayerTest {
    private lateinit var player: ExoPlaybackPlayer

    @Before
    fun createPlayer() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        Dispatchers.setMain(UnconfinedTestDispatcher())
        player = ExoPlaybackPlayer(RuntimeEnvironment.getApplication())
    }

    @After
    fun releasePlayer() {
        if (::player.isInitialized) player.release()
        Dispatchers.resetMain()
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun resumingAnUnpreparedQueueKeepsItsSelectedPosition() {
        player.setQueue(listOf(song()), startPositionMs = 48_000L)
        assertEquals(48_000L, player.getRealtimePositionMs())

        player.resume()

        assertEquals(
            48_000L,
            player.queuePlaybackRequests.replayCache
                .single()
                .positionMs,
        )
    }

    @Test
    fun pendingSelectionIgnoresEventsFromTheRetiredPlayersClock() {
        val exo = underlyingPlayer()
        exo.setMediaItem(MediaItem.fromUri("file:///previous-song"))
        exo.seekTo(90_000L)
        player.setQueue(listOf(song()), startPlaying = true)

        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(90_000L, exo.currentPosition)
        assertEquals(0L, player.getRealtimePositionMs())
        assertEquals(0L, player.currentPosition.value)
    }

    @Test
    fun seekingDuringQueueResolutionReplacesTheStaleRequestAndKeepsPauseIntent() {
        player.setQueue(listOf(song()), startPlaying = true)
        val original = player.queuePlaybackRequests.replayCache.single()
        player.pause()

        player.seekTo(35_000L)

        val replacement = player.queuePlaybackRequests.replayCache.single()
        assertTrue(replacement.requestId > original.requestId)
        assertEquals(original.song, replacement.song)
        assertEquals(35_000L, replacement.positionMs)
        assertFalse(replacement.resumePlayback)
        assertEquals(35_000L, player.currentPosition.value)
        assertEquals(35_000L, player.getRealtimePositionMs())
    }

    @Test
    fun leavingControllerModeAppliesThePublishedTempoToLocalPlayback() {
        player.setPlaybackPitch(1.25f)
        player.setControllerPlayback(DcLocalPlaybackState(speed = 1.75f, positionMs = 24_000L, ready = true))

        player.setControllerPlayback(null)
        player.setTempoPitch(1.75f, 1.25f)

        val exo = underlyingPlayer()
        assertEquals(1.75f, exo.playbackParameters.speed, 0f)
        assertEquals(1.25f, exo.playbackParameters.pitch, 0f)
        assertEquals(24_000L, player.getRealtimePositionMs())
        assertFalse(player.isPlaying.value)
    }

    private fun underlyingPlayer(): ExoPlayer =
        ExoPlaybackPlayer::class.java.getDeclaredField("exo").let {
            it.isAccessible = true
            it.get(player) as ExoPlayer
        }

    private fun song() = SongItem("song", "Song", null, emptyList(), null, duration = 120L)
}
