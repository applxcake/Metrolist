package com.metrolist.android.playback

import android.app.Application
import androidx.media3.common.Player
import com.metrolist.shared.playback.PauseOnMuteController
import com.metrolist.shared.playback.SleepTimerController
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.benchmark.PlaybackBenchmarkRunner
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, application = Application::class, sdk = [33])
class MusicServicePlaybackTest {
    @Before
    fun isolateSettings() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @After
    fun restoreSettings() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun sleepTimerPauseCancelsMuteResumeThroughTheServiceCommandCallback() =
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            val service = Robolectric.buildService(MusicService::class.java).get()
            ReflectionHelpers.setField(service, "playbackBenchmark\$delegate", lazyOf(PlaybackBenchmarkRunner({ error("No benchmark") })))
            val player = ExoPlaybackPlayer(service, onPlaybackCommand = service::onPlaybackCommand)
            val session = MediaSessionPlayer(player, MutableStateFlow(Player.REPEAT_MODE_OFF), scope = backgroundScope)
            try {
                val mute = ReflectionHelpers.getField<PauseOnMuteController>(service, "pauseOnMute")
                var resumes = 0

                fun volume(
                    muted: Boolean,
                    playing: Boolean,
                ) = mute.onVolumeChanged(muted, true, playing, player::pause) { resumes++ }
                volume(false, true)
                volume(true, true)
                assertTrue(mute.isPausedByMute.value)
                volume(false, false)
                assertTrue(resumes == 1)
                volume(true, true)
                assertTrue(mute.isPausedByMute.value)
                val timer =
                    SleepTimerController(
                        backgroundScope,
                        MusicSleepTimerPlayer(player, session::pause) {},
                        elapsedRealtimeMs = { testScheduler.currentTime },
                    )
                timer.start(1_000L, false)
                runCurrent()
                advanceTimeBy(1_000L)
                runCurrent()
                assertFalse(timer.state.value.isActive)
                assertFalse(mute.isPausedByMute.value)
                volume(false, false)
                assertTrue(resumes == 1)
            } finally {
                session.release()
                player.release()
                Dispatchers.resetMain()
            }
        }
}
