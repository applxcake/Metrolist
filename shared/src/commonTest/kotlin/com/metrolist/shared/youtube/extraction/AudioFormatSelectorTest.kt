package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format
import com.metrolist.shared.youtube.playback.AudioQuality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AudioFormatSelectorTest {
    @Test
    fun prefersStereoOverMono() {
        val formats =
            listOf(
                Format(
                    itag = 251,
                    mimeType = "audio/webm; codecs=\"opus\"",
                    bitrate = 128_000,
                    audioChannels = 1,
                    url = "https://mono",
                ),
                Format(
                    itag = 250,
                    mimeType = "audio/webm; codecs=\"opus\"",
                    bitrate = 96_000,
                    audioChannels = 2,
                    url = "https://stereo",
                ),
            )
        val result = selectBestAudioFormat(formats, AudioQuality.HIGH)

        assertNotNull(result)
        assertEquals(250, result.itag)
        assertEquals(2, result.audioChannels)
    }

    @Test
    fun prefersHigherSampleRateWithinSameCodec() {
        val formats =
            listOf(
                Format(
                    itag = 251,
                    mimeType = "audio/webm; codecs=\"opus\"",
                    bitrate = 128_000,
                    audioSampleRate = 44_100,
                    url = "https://44k",
                ),
                Format(
                    itag = 250,
                    mimeType = "audio/webm; codecs=\"opus\"",
                    bitrate = 128_000,
                    audioSampleRate = 48_000,
                    url = "https://48k",
                ),
            )
        val result = selectBestAudioFormat(formats, AudioQuality.HIGH)

        assertNotNull(result)
        assertEquals(250, result.itag)
        assertEquals(48_000, result.audioSampleRate)
    }

    @Test
    fun lowQualityPrefersLowestBitrateMp4() {
        val formats =
            listOf(
                Format(itag = 251, mimeType = "audio/webm; codecs=\"opus\"", bitrate = 160_000, url = "https://opus"),
                Format(itag = 140, mimeType = "audio/mp4; codecs=\"mp4a.40.2\"", bitrate = 128_000, url = "https://aac"),
                Format(itag = 250, mimeType = "audio/webm; codecs=\"opus\"", bitrate = 70_000, url = "https://opus-low"),
            )
        val result = selectBestAudioFormat(formats, AudioQuality.LOW)

        assertNotNull(result)
        assertEquals(140, result.itag)
        assertEquals(128_000, result.bitrate)
    }

    @Test
    fun lowQualityFallsBackToLowestBitrateWhenNoMp4() {
        val formats =
            listOf(
                Format(itag = 251, mimeType = "audio/webm; codecs=\"opus\"", bitrate = 160_000, url = "https://opus"),
                Format(itag = 250, mimeType = "audio/webm; codecs=\"opus\"", bitrate = 70_000, url = "https://opus-low"),
            )
        val result = selectBestAudioFormat(formats, AudioQuality.LOW)

        assertNotNull(result)
        assertEquals(250, result.itag)
    }

    @Test
    fun requireUrlFiltersMissingUrls() {
        val formats =
            listOf(
                Format(itag = 251, mimeType = "audio/webm; codecs=\"opus\"", bitrate = 160_000),
                Format(itag = 140, mimeType = "audio/mp4; codecs=\"mp4a.40.2\"", bitrate = 128_000, url = "https://aac"),
            )
        val result = selectBestAudioFormat(formats, AudioQuality.HIGH)

        assertNotNull(result)
        assertEquals(140, result.itag)
    }

    @Test
    fun requireUrlFalseIncludesUrlLessFormats() {
        val formats =
            listOf(
                Format(itag = 251, mimeType = "audio/webm; codecs=\"opus\"", bitrate = 160_000),
                Format(itag = 140, mimeType = "audio/mp4; codecs=\"mp4a.40.2\"", bitrate = 128_000, url = "https://aac"),
            )
        val result = selectBestAudioFormat(formats, AudioQuality.HIGH, requireUrl = false)

        assertNotNull(result)
        assertEquals(251, result.itag)
    }

    @Test
    fun returnsNullForEmptyList() {
        val result = selectBestAudioFormat(emptyList<Format>(), AudioQuality.AUTO)

        assertNull(result)
    }

    @Test
    fun autoQualityMatchesHighPrefersOpus() {
        val formats =
            listOf(
                Format(itag = 140, mimeType = "audio/mp4; codecs=\"mp4a.40.2\"", bitrate = 256_000, url = "https://aac"),
                Format(itag = 251, mimeType = "audio/webm; codecs=\"opus\"", bitrate = 160_000, url = "https://opus"),
            )
        val autoResult = selectBestAudioFormat(formats, AudioQuality.AUTO)
        val highResult = selectBestAudioFormat(formats, AudioQuality.HIGH)

        assertNotNull(autoResult)
        assertNotNull(highResult)
        assertEquals(251, autoResult.itag)
        assertEquals(autoResult.itag, highResult.itag)
    }
}
