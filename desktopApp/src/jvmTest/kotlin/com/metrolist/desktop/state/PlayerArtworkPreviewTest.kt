package com.metrolist.desktop.state

import coil3.Canvas
import coil3.Image
import com.metrolist.desktop.state.playback.PlayerArtworkPreview
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

class PlayerArtworkPreviewTest {
    @Test
    fun retainsTheDisplayedThumbnailUntilLargerArtworkArrives() {
        val preview = PlayerArtworkPreview("song", "cover")
        val thumbnail = TestImage(48, 48)
        val fullscreen = TestImage(1200, 1200)

        assertNull(preview.image)
        preview.retain(thumbnail)
        assertSame(thumbnail, preview.image)
        assertSame(preview, preview.forTrack("song", "cover"))
        preview.retain(fullscreen)
        assertSame(fullscreen, preview.image)
        preview.retain(thumbnail)
        assertSame(fullscreen, preview.image)
    }

    @Test
    fun changingSongsDiscardsThePreviewEvenWhenTheyShareArtwork() {
        val previous = PlayerArtworkPreview("song", "cover")
        previous.retain(TestImage(48, 48))
        val current = previous.forTrack("next", "cover")

        assertNotSame(previous, current)
        assertNull(current.image)
        // A late completion belongs to the old instance, never the new track.
        previous.retain(TestImage(1200, 1200))
        assertNull(current.image)
        assertNull(current.forTrack("song", "cover").image)
    }

    @Test
    fun changingOrRemovingArtworkAndStoppingPlaybackDiscardThePreview() {
        val preview = PlayerArtworkPreview("song", "cover")
        preview.retain(TestImage(48, 48))

        assertNull(preview.forTrack("song", "replacement").image)
        assertNull(preview.forTrack("song", null).image)
        assertNull(preview.forTrack(null, null).image)
    }

    private class TestImage(
        override val width: Int,
        override val height: Int,
    ) : Image {
        override val size = width.toLong() * height * 4
        override val shareable = true

        override fun draw(canvas: Canvas) = error("Preview retention must not draw images")
    }
}
