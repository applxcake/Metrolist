package com.metrolist.android.playback

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.StreamResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.context.GlobalContext
import java.util.concurrent.CopyOnWriteArrayList

/** Opt-in native playback check. No activities, UI automation, or credentials are used. */
class LiveLoggedOutPlaybackTest {
    @Test
    fun sustainedAudioSeeksAndPausedPreload() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("runLiveLoggedOutPlayback") == "true")
        val ids = requireNotNull(args.getString("playbackVideoIds")).split(',')
        require(ids.size == 2 && ids.all { it.matches(Regex("[A-Za-z0-9_-]{11}")) })
        val profiles = args.getString("playbackProfiles", "AUTO,VISIONOS_SABR").split(',')
        require(profiles.all { it in setOf("AUTO", "VISIONOS_SABR", "VISIONOS_0_1") })
        val koin = GlobalContext.get()
        val innerTube = koin.get<InnerTube>()
        check(innerTube.cookie.isNullOrBlank()) { "This check requires a logged-out app session" }
        val resolver = koin.get<StreamResolver>()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        runBlocking {
            for (profile in profiles) {
                for ((index, id) in ids.withIndex()) {
                    val hints = ContentHints(playbackClientOverrideId = profile.takeUnless { it == "AUTO" })
                    val started = SystemClock.elapsedRealtime()
                    val resource = withTimeout(60_000L) { resolver.refresh(id, hints) }
                    assertEquals(false, resource.streamDiagnostics?.usedAuthenticatedWatchPage ?: false)
                    val player = withContext(Dispatchers.Main) { ExoPlaybackPlayer(context) }
                    val preloadFailures = CopyOnWriteArrayList<Throwable>()
                    try {
                        withContext(Dispatchers.Main) {
                            assertTrue(player.prepareAndPlay(song(id), resource))
                        }
                        withTimeout(20_000L) { player.isPlaying.first { it } }
                        val startupMs = SystemClock.elapsedRealtime() - started
                        assertAdvance(player, 5_000L)
                        val next = withTimeout(60_000L) { resolver.refresh(ids[1 - index], hints) }
                        val token =
                            withContext(Dispatchers.Main) {
                                player.prepareNextTrack(next, startPaused = true, onFailure = { preloadFailures += it })
                            }
                        assertNotNull("Paused preload must prepare", token)
                        assertAdvance(player, 65_000L)
                        seekAndAdvance(player, 20_000L)
                        seekAndAdvance(player, 90_000L)
                        assertTrue("Paused preload failed", preloadFailures.isEmpty())
                        withContext(Dispatchers.Main) {
                            assertTrue(player.isPreloadedPlaybackActive(requireNotNull(token)))
                        }
                        println(
                            "LIVE_LOGGED_OUT sample=${index + 1} requested=$profile selected=${resource.profileId} " +
                                "startupMs=$startupMs advancedMs=90000 seeks=2 pausedPreload=healthy",
                        )
                    } finally {
                        withContext(Dispatchers.Main) { player.release() }
                    }
                }
            }
        }
    }

    private suspend fun assertAdvance(
        player: ExoPlaybackPlayer,
        durationMs: Long,
    ) {
        val start = withContext(Dispatchers.Main) { player.getRealtimePositionMs() }
        withTimeout(durationMs + 15_000L) {
            while (withContext(Dispatchers.Main) { player.getRealtimePositionMs() } - start < durationMs) {
                assertTrue("Native player failed", player.loadError.value == null)
                delay(100L)
            }
        }
    }

    private suspend fun seekAndAdvance(
        player: ExoPlaybackPlayer,
        targetMs: Long,
    ) {
        withContext(Dispatchers.Main) { player.seekTo(targetMs) }
        withTimeout(15_000L) {
            while (
                !player.isPlaying.value ||
                withContext(Dispatchers.Main) { player.getRealtimePositionMs() } !in targetMs..(targetMs + 5_000L)
            ) {
                delay(100L)
            }
        }
        assertAdvance(player, 10_000L)
    }

    private fun song(id: String) = SongItem(id = id, title = "", thumbnail = null, artists = emptyList(), album = null)
}
