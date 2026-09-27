package com.metrolist.desktop.storage

import kotlin.test.Test
import kotlin.test.assertEquals

class SongCacheEvictionTest {
    @Test
    fun reservesOnlyTheIncomingAudioSize() {
        val mib = 1024L * 1024
        val entries = List(4) { 50 * mib }

        assertEquals(0, cacheEvictionCount(entries, 200 * mib, 256 * mib, 5 * mib))
        assertEquals(1, cacheEvictionCount(entries, 200 * mib, 256 * mib, 60 * mib))
        assertEquals(3, cacheEvictionCount(entries, 200 * mib, 256 * mib, 200 * mib))
    }

    @Test
    fun evictsOneBatchUntilTheBudgetFitsIncludingEmptyEntries() {
        assertEquals(3, cacheEvictionCount(listOf(0, 30, 20, 50), 100, 60, 10))
        assertEquals(0, cacheEvictionCount(listOf(30, 70), 100, 100, 0))
        assertEquals(2, cacheEvictionCount(listOf(30, 70), 100, 0, 0))
        assertEquals(0, cacheEvictionCount(listOf(30, 70), 100, -1, 100))
        assertEquals(0, cacheEvictionCount(emptyList(), 0, 100, 50))
    }
}
