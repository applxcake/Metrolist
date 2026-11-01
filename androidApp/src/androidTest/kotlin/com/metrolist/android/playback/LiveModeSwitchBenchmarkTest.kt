package com.metrolist.android.playback

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

class LiveModeSwitchBenchmarkTest {
    @Test
    fun measuresNativeModeSwitchesWithoutUi() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("runLiveModeSwitchBenchmark") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // Signed inputs stay in app-private cache, never in instrumentation arguments or test output.
        val input = context.cacheDir.resolve("playback-benchmark.json")
        require(input.length() in 1..65_536)
        val spec = JSONObject(input.readText())
        input.delete()
        val audio = resource(spec.getJSONObject("audio"))
        val video = resource(spec.getJSONObject("video"))
        val song = SongItem(id = audio.videoId, title = "", thumbnail = null, artists = emptyList(), album = null)
        runBlocking {
            val player = withContext(Dispatchers.Main) { ExoPlaybackPlayer(context) }
            try {
                val audioStart = SystemClock.elapsedRealtime()
                withContext(Dispatchers.Main) {
                    assertTrue(player.prepareAndPlay(song, audio, positionMs = spec.getLong("positionMs")))
                }
                withTimeout(20_000.milliseconds) { player.isPlaying.first { it } }
                val audioStartMs = SystemClock.elapsedRealtime() - audioStart
                delay(500.milliseconds)
                val audioClockAtSwitch = withContext(Dispatchers.Main) { player.getRealtimePositionMs() }
                val videoStart = SystemClock.elapsedRealtime()
                withContext(Dispatchers.Main) {
                    assertTrue(
                        player.prepareAndPlay(
                            song,
                            video,
                            positionMs = player.getRealtimePositionMs(),
                            positionMsProvider = player::getRealtimePositionMs,
                        ),
                    )
                }
                val videoSwitchMs = SystemClock.elapsedRealtime() - videoStart
                val videoAlignmentMs =
                    withContext(Dispatchers.Main) {
                        player.getRealtimePositionMs() - audioClockAtSwitch - videoSwitchMs
                    }
                delay(500.milliseconds)
                val seekStart = SystemClock.elapsedRealtime()
                withContext(Dispatchers.Main) { player.seekTo(spec.getLong("seekPositionMs")) }
                withTimeout(20_000.milliseconds) { player.isPlaying.first { it } }
                val seekMs = SystemClock.elapsedRealtime() - seekStart
                delay(500.milliseconds)
                val videoClockAtSwitch = withContext(Dispatchers.Main) { player.getRealtimePositionMs() }
                val audioSwitchStart = SystemClock.elapsedRealtime()
                withContext(Dispatchers.Main) {
                    assertTrue(
                        player.prepareAndPlay(
                            song,
                            audio,
                            positionMs = player.getRealtimePositionMs(),
                            positionMsProvider = player::getRealtimePositionMs,
                        ),
                    )
                }
                val audioSwitchMs = SystemClock.elapsedRealtime() - audioSwitchStart
                val audioAlignmentMs =
                    withContext(Dispatchers.Main) {
                        player.getRealtimePositionMs() - videoClockAtSwitch - audioSwitchMs
                    }
                println(
                    "LIVE_MODE_SWITCH audioStartMs=$audioStartMs videoSwitchMs=$videoSwitchMs seekMs=$seekMs " +
                        "audioSwitchMs=$audioSwitchMs videoAlignmentMs=$videoAlignmentMs audioAlignmentMs=$audioAlignmentMs",
                )
            } finally {
                withContext(Dispatchers.Main) { player.release() }
            }
        }
    }

    private fun resource(json: JSONObject) =
        PlaybackResource(
            videoId = json.getString("videoId"),
            url = json.getString("url"),
            headers = emptyMap(),
            loudnessDb = null,
            expiresAt = null,
            mimeType = json.getString("mimeType"),
            contentLengthBytes = json.getLong("contentLengthBytes"),
            requireBoundedRange = false,
            videoUrl = json.optString("videoUrl").takeIf { it.isNotEmpty() },
            videoMimeType = json.optString("videoMimeType").takeIf { it.isNotEmpty() },
            videoContentLengthBytes = json.optLong("videoContentLengthBytes").takeIf { it > 0 },
        )
}
