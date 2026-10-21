package com.metrolist.shared.ui.player

import com.metrolist.shared.api.artwork.CanvasContentSource
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CanvasLayersTest {
    @Test
    fun presentedCanvasStaysMountedDuringSheetMotionButNewCanvasWaitsForSettling() {
        val layers = CanvasLayers()
        val layer = canvas()
        val moving = contentState(visible = true, settled = false)
        val expanded = contentState(visible = true, settled = true)

        assertFalse(layers.shouldRender(layer, moving))
        assertTrue(layers.shouldRender(layer, expanded))
        layers.ready = setOf(layer.key)
        layers.updateCurrent(layer)

        assertTrue(layers.shouldRender(layer, moving))
        assertFalse(moving.isActive)
        assertFalse(layers.shouldRender(layer, contentState(visible = false, settled = false)))
        assertFalse(layers.shouldRender(layer, contentState(visible = true, settled = true, pip = true)))
        assertFalse(layers.shouldRender(canvas(url = "next-video"), moving))
    }

    @Test
    fun lyricsDecoderTeardownKeepsPresentedLayoutWithoutClaimingAFrameIsReady() {
        val layers = CanvasLayers()
        val layer = canvas()
        layers.ready = setOf(layer.key)
        layers.updateCurrent(layer)

        layers.ready = emptySet()
        layers.updateCurrent(layer)
        assertTrue(layers.hasPresented(layer))
        assertFalse(layers.isVisible)

        layers.ready = setOf(layer.key)
        layers.updateCurrent(layer)
        assertTrue(layers.hasPresented(layer))
        assertTrue(layers.isVisible)
    }

    @Test
    fun failedAndDeselectedCanvasesDoNotKeepTheCompactLayout() {
        val layers = CanvasLayers()
        val layer = canvas()
        layers.ready = setOf(layer.key)
        layers.updateCurrent(layer)

        layers.failed = setOf(layer.key)
        layers.ready = emptySet()
        assertFalse(layers.hasPresented(layer))
        assertFalse(layers.shouldRender(layer, contentState(visible = true, settled = false)))

        layers.failed = emptySet()
        layers.updateCurrent(null)
        assertFalse(layers.hasPresented(layer))
        assertFalse(layers.hasPresented(null))
    }

    @Test
    fun presentationDoesNotLeakToAnotherSongOrCanvasSource() {
        val layers = CanvasLayers()
        val layer = canvas()
        layers.ready = setOf(layer.key)
        layers.updateCurrent(layer)
        layers.ready = emptySet()

        val nextSong = canvas(songId = "next-song")
        val nextSource = canvas(url = "next-video")
        layers.updateCurrent(nextSource)
        assertFalse(layers.hasPresented(nextSong))
        assertFalse(layers.hasPresented(nextSource))
        assertTrue(layers.hasPresented(layer))

        layers.ready = setOf(nextSource.key)
        layers.updateCurrent(nextSource)
        assertTrue(layers.hasPresented(nextSource))
        assertFalse(layers.hasPresented(layer))
    }

    private fun canvas(
        songId: String = "song",
        url: String = "video",
    ) = CanvasLayer(songId, url, cacheKey = null, video = null, source = CanvasContentSource.SPOTIFY_CANVAS)

    private fun contentState(
        visible: Boolean,
        settled: Boolean,
        pip: Boolean = false,
    ) = resolvePlayerContentState(visible, settled, isScreenVisible = true, isInPipMode = pip)
}
