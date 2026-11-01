package com.metrolist.android.playback

import com.metrolist.innertubex.extraction.selectBestAudioFormat
import com.metrolist.innertubex.models.response.PlayerResponse.StreamingData.Format
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class PlaybackAudioQualityTest {
    private val opus = Format(itag = 251, mimeType = "audio/webm", bitrate = 150_000, url = "https://example.test/251")
    private val highAac = Format(itag = 141, mimeType = "audio/mp4", bitrate = 256_000, url = "https://example.test/141")
    private val lowAac = Format(itag = 139, mimeType = "audio/mp4", bitrate = 48_000, url = "https://example.test/139")

    @Before
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @After
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun selectedQualityControlsFormatRanking() {
        val formats = listOf(opus, highAac, lowAac)
        for ((setting, itag) in listOf("AUTO" to 251, "HIGH" to 141, "LOW" to 139, "MP4" to 141, "invalid" to 251)) {
            Settings.shared.audioQuality = setting
            assertEquals(itag, selectBestAudioFormat(formats, playbackAudioQuality())?.itag)
        }
    }

    @Test
    fun highSelects774WhenReturnedAndUsesAvailableAudioOtherwise() {
        Settings.shared.audioQuality = "HIGH"
        val highOpus = opus.copy(itag = 774, bitrate = 274_243, url = "https://example.test/774")
        assertEquals(774, selectBestAudioFormat(listOf(opus, highAac, highOpus), playbackAudioQuality())?.itag)
        assertEquals(251, selectBestAudioFormat(listOf(opus, lowAac), playbackAudioQuality())?.itag)
    }
}
