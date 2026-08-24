package com.metrolist.shared.ui.utils

import kotlin.test.Test
import kotlin.test.assertTrue

class ShapeUtilsTest {
    @Test
    fun rotatedExpressiveBoundsFitInsideThumbnail() {
        val rotatedCookieWidth = 1.4142135f
        val thumbnailSize = 140f
        val scale = scalePathToFit(rotatedCookieWidth, rotatedCookieWidth, thumbnailSize, thumbnailSize)
        val fittedWidth = rotatedCookieWidth * scale
        assertTrue(fittedWidth <= thumbnailSize + 0.001f)
        assertTrue(fittedWidth >= thumbnailSize - 0.001f)
    }
}
