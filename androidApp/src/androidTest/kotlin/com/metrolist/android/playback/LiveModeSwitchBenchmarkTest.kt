package com.metrolist.android.playback

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.selectBestAudioFormat
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.PlayerResponse
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.PreprocessedPlayerCache
import io.ktor.client.call.body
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

    @Test
    fun measuresColdAndRestoredCipher() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("runLiveCipherBenchmark") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val videoId = requireNotNull(InstrumentationRegistry.getArguments().getString("liveCipherVideoId"))
        val directory = context.cacheDir.resolve("ejs-benchmark")
        assertTrue(!directory.exists() || directory.deleteRecursively())
        val cache = PreprocessedPlayerCache(directory)
        runBlocking {
            val client = createHttpClient()
            try {
                val config =
                    YtConfigParserImpl(client, GlobalInnerTube.instance)
                        .fetchConfig(videoId, useLoginCookies = true)
                val response =
                    GlobalInnerTube.instance
                        .player(
                            YouTubeClient.WEB_REMIX,
                            videoId,
                            signatureTimestamp = config.signatureTimestamp,
                        ).body<PlayerResponse>()
                val format =
                    requireNotNull(
                        selectBestAudioFormat(
                            response.streamingData
                                ?.adaptiveFormats
                                .orEmpty()
                                .filter { it.isAudio },
                            requireUrl = false,
                        ),
                    )
                require(format.signatureCipher != null || format.cipher != null)
                val durations = mutableListOf<Long>()
                var solvedUrl: String? = null
                repeat(2) { iteration ->
                    val cipher = YouTubeCipherService(client)
                    try {
                        cipher.setPreprocessedPlayerCache(cache::read, cache::write)
                        val start = SystemClock.elapsedRealtime()
                        val resolved =
                            withTimeout(30_000.milliseconds) {
                                cipher.processFormats(config.playerUrl, listOf(format)).single()
                            }
                        durations += SystemClock.elapsedRealtime() - start
                        assertTrue(!resolved.url.isNullOrBlank())
                        if (iteration > 0) assertTrue(resolved.url == solvedUrl)
                        solvedUrl = resolved.url
                        assertTrue(directory.listFiles().orEmpty().any { it.extension == "ejs" })
                    } finally {
                        cipher.dispose()
                    }
                }
                val bytes = directory.listFiles().orEmpty().sumOf { it.length() }
                println("LIVE_CIPHER coldMs=${durations[0]} restoredMs=${durations[1]} cacheBytes=$bytes")
            } finally {
                client.close()
                directory.deleteRecursively()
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
