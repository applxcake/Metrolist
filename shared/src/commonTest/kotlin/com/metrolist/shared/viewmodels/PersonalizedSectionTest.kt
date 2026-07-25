package com.metrolist.shared.viewmodels

import kotlin.test.Test
import kotlin.test.assertEquals

class PersonalizedSectionTest {
    @Test
    fun filteredHomeDoesNotLeakLocalMusicFallbacks() {
        assertEquals(emptyList(), personalizedSection(emptyList(), listOf("local-song"), isFiltered = true))
        assertEquals(listOf("podcast"), personalizedSection(listOf("podcast"), listOf("local-song"), isFiltered = true))
    }

    @Test
    fun unfilteredHomeStillUsesLocalFallback() {
        assertEquals(listOf("local-song"), personalizedSection(emptyList(), listOf("local-song"), isFiltered = false))
    }
}
