package com.metrolist.android.playback

import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.test.platform.app.InstrumentationRegistry
import com.metrolist.shared.youtube.playback.PlaybackResource
import io.ktor.client.HttpClient
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoMediaSourceTest {
    @Test
    fun combinedVideoIsPlayableAloneButNotMergedWithItself() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            HttpClient().use { client ->
                val resource =
                    PlaybackResource(
                        videoId = "combined",
                        url = "https://media.example/manifest",
                        headers = emptyMap(),
                        loudnessDb = null,
                        expiresAt = null,
                        mimeType = "application/x-mpegURL",
                        videoUrl = "https://media.example/manifest",
                    )
                val context = instrumentation.targetContext

                assertTrue(buildVideoMediaSource(context, resource, client) is HlsMediaSource)
                assertTrue(buildMediaSource(context, resource, client) is HlsMediaSource)

                val progressive = resource.copy(mimeType = "video/mp4")
                assertTrue(buildVideoMediaSource(context, progressive, client) is ProgressiveMediaSource)
                assertTrue(buildMediaSource(context, progressive, client) is ProgressiveMediaSource)
            }
        }
    }

    @Test
    fun separateVideoRemainsMergedAndAudioOnlyHasNoVideoSource() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            HttpClient().use { client ->
                val resource =
                    PlaybackResource(
                        videoId = "separate",
                        url = "https://media.example/audio",
                        headers = emptyMap(),
                        loudnessDb = null,
                        expiresAt = null,
                        mimeType = "audio/mp4",
                        videoUrl = "https://media.example/video",
                        videoMimeType = "video/mp4",
                    )
                val context = instrumentation.targetContext

                assertTrue(buildVideoMediaSource(context, resource, client) is ProgressiveMediaSource)
                assertTrue(buildMediaSource(context, resource, client) is MergingMediaSource)
                assertNull(buildVideoMediaSource(context, resource.copy(videoUrl = null), client))
                assertTrue(buildMediaSource(context, resource.copy(videoUrl = null), client) is ProgressiveMediaSource)
            }
        }
    }
}
