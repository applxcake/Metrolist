package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VideoFormatSelectorTest {

    @Test
    fun prefersHighestHeightWithinCap() {
        val formats =
            listOf(
                Format(itag = 136, mimeType = "video/mp4; codecs=\"avc1.4d401f\"", width = 1280, height = 720, bitrate = 1_000_000, url = "https://720p"),
                Format(itag = 247, mimeType = "video/webm; codecs=\"vp9\"", width = 1920, height = 1080, bitrate = 2_000_000, url = "https://1080p"),
                Format(itag = 137, mimeType = "video/mp4; codecs=\"avc1.640828\"", width = 2560, height = 1440, bitrate = 4_000_000, url = "https://1440p"),
            )
        val result = selectBestVideoFormat(formats)

        assertNotNull(result)
        assertEquals(247, result.itag)
    }

    @Test
    fun capsAtMaxHeightPrefers1080pOver2160p() {
        val formats =
            listOf(
                Format(itag = 313, mimeType = "video/webm; codecs=\"vp9\"", width = 3840, height = 2160, bitrate = 10_000_000, url = "https://2160p"),
                Format(itag = 248, mimeType = "video/webm; codecs=\"vp9\"", width = 1920, height = 1080, bitrate = 3_000_000, url = "https://1080p"),
            )
        val result = selectBestVideoFormat(formats)

        assertNotNull(result)
        assertEquals(248, result.itag)
    }

    @Test
    fun aboveCapOnlyDegradesToLowestResolution() {
        val formats =
            listOf(
                Format(itag = 313, mimeType = "video/webm; codecs=\"vp9\"", width = 3840, height = 2160, bitrate = 10_000_000, url = "https://2160p"),
                Format(itag = 308, mimeType = "video/webm; codecs=\"vp9\"", width = 7680, height = 4320, bitrate = 20_000_000, url = "https://4320p"),
            )
        val result = selectBestVideoFormat(formats, maxHeight = 1080)

        assertNotNull(result)
        assertEquals(313, result.itag)
    }

    @Test
    fun prefersWebmOverMp4AtSameHeight() {
        val formats =
            listOf(
                Format(itag = 136, mimeType = "video/mp4; codecs=\"avc1.4d401f\"", width = 1280, height = 720, bitrate = 2_000_000, url = "https://mp4"),
                Format(itag = 247, mimeType = "video/webm; codecs=\"vp9\"", width = 1280, height = 720, bitrate = 1_000_000, url = "https://webm"),
            )
        val result = selectBestVideoFormat(formats)

        assertNotNull(result)
        assertEquals(247, result.itag)
    }

    @Test
    fun prefersHigherBitrateAtSameHeightAndCodec() {
        val formats =
            listOf(
                Format(itag = 137, mimeType = "video/mp4; codecs=\"avc1.640828\"", width = 1920, height = 1080, bitrate = 3_000_000, url = "https://low"),
                Format(itag = 299, mimeType = "video/mp4; codecs=\"avc1.640828\"", width = 1920, height = 1080, bitrate = 5_000_000, url = "https://high"),
            )
        val result = selectBestVideoFormat(formats)

        assertNotNull(result)
        assertEquals(299, result.itag)
    }

    @Test
    fun requireUrlFiltersMissingUrls() {
        val formats =
            listOf(
                Format(itag = 247, mimeType = "video/webm; codecs=\"vp9\"", width = 1920, height = 1080, bitrate = 2_000_000),
                Format(itag = 136, mimeType = "video/mp4; codecs=\"avc1.4d401f\"", width = 1280, height = 720, bitrate = 1_000_000, url = "https://720p"),
            )
        val result = selectBestVideoFormat(formats)

        assertNotNull(result)
        assertEquals(136, result.itag)
    }

    @Test
    fun requireUrlFalseIncludesUrlLessFormats() {
        val formats =
            listOf(
                Format(itag = 248, mimeType = "video/webm; codecs=\"vp9\"", width = 1920, height = 1080, bitrate = 2_000_000),
                Format(itag = 136, mimeType = "video/mp4; codecs=\"avc1.4d401f\"", width = 1280, height = 720, bitrate = 1_000_000, url = "https://720p"),
            )
        val result = selectBestVideoFormat(formats, requireUrl = false)

        assertNotNull(result)
        assertEquals(248, result.itag)
    }

    @Test
    fun ignoresFormatsWithoutDimensions() {
        val formats =
            listOf(
                Format(itag = 247, mimeType = "video/webm; codecs=\"vp9\"", bitrate = 2_000_000, url = "https://nodim"),
                Format(itag = 136, mimeType = "video/mp4; codecs=\"avc1.4d401f\"", width = 1280, height = 720, bitrate = 1_000_000, url = "https://720p"),
            )
        val result = selectBestVideoFormat(formats)

        assertNotNull(result)
        assertEquals(136, result.itag)
    }

    @Test
    fun returnsNullForEmptyList() {
        val result = selectBestVideoFormat(emptyList())

        assertNull(result)
    }

    @Test
    fun returnsNullWhenRequireUrlAndAllMissingUrls() {
        val formats =
            listOf(
                Format(itag = 247, mimeType = "video/webm; codecs=\"vp9\"", width = 1920, height = 1080, bitrate = 2_000_000),
            )
        val result = selectBestVideoFormat(formats)

        assertNull(result)
    }

    @Test
    fun scoreDominatesHeightOverCodecAndBitrate() {
        val lowHeightWebm =
            Format(itag = 244, mimeType = "video/webm; codecs=\"vp9\"", width = 854, height = 480, bitrate = 3_000_000)
        val highHeightMp4 =
            Format(itag = 136, mimeType = "video/mp4; codecs=\"avc1.4d401f\"", width = 1280, height = 720, bitrate = 1_000_000)

        assertTrue(videoFormatScore(highHeightMp4) > videoFormatScore(lowHeightWebm))
    }

    @Test
    fun webmCodecRankDominatesBitrateAtSameHeight() {
        val webmLowBitrate =
            Format(itag = 247, mimeType = "video/webm; codecs=\"vp9\"", width = 1280, height = 720, bitrate = 1_000_000)
        val mp4HighBitrate =
            Format(itag = 136, mimeType = "video/mp4; codecs=\"avc1.4d401f\"", width = 1280, height = 720, bitrate = 2_000_000)

        assertTrue(videoFormatScore(webmLowBitrate) > videoFormatScore(mp4HighBitrate))
    }
}
