package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetSongStateTest {
    @Test
    fun likesRefreshPausedSongAndIgnoreChangesToOtherSongs() =
        runTest {
            val song = SongItem("current", "Current", null, emptyList(), null)
            val other = song.copy(id = "other")
            val current = MutableStateFlow<SongItem?>(song)
            val likes = MutableStateFlow(emptyList<SongItem>())
            val states = mutableListOf<Pair<SongItem?, Boolean>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                widgetSongState(current, likes).collect { states += it }
            }
            runCurrent()
            likes.value = listOf(other)
            runCurrent()
            likes.value = listOf(song, other)
            runCurrent()
            likes.value = listOf(other)
            runCurrent()
            current.value = other
            runCurrent()
            assertEquals(listOf(song to false, song to true, song to false, other to true), states)
        }
}
