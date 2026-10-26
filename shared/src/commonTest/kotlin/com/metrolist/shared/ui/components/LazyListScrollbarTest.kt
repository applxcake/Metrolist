package com.metrolist.shared.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class LazyListScrollbarTest {
    @Test
    fun largePlaylistDragTargetsItemsWithoutPixelScrollingThroughEveryRow() {
        var target = 0f
        repeat(10) {
            target = scrollbarDragTarget(target, 80f, 4690, 800f)
        }
        assertEquals(4690f, target, absoluteTolerance = 0.001f)
        assertEquals(0f, scrollbarDragTarget(target, -1600f, 4690, 800f))
        assertEquals(4690f, scrollbarDragTarget(target, 800f, 4690, 800f))
        assertEquals(5f, scrollbarDragTarget(0f, 400f, 10, 800f))
    }

    @Test
    fun dragWithNoScrollableItemsStaysAtStart() {
        assertEquals(0f, scrollbarDragTarget(0f, 10f, 0, 800f))
        assertEquals(0f, scrollbarDragTarget(0f, 10f, 4690, 0f))
    }
}
