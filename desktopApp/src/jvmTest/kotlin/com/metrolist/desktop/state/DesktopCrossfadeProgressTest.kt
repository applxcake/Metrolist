/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import com.metrolist.desktop.state.playback.DesktopQueueTransitions
import com.metrolist.desktop.state.playback.DesktopVideoLifecycle
import com.metrolist.desktop.state.playback.DesktopVideoPlaybackStatus
import com.metrolist.desktop.state.playback.nextDesktopCrossfadeProgress
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.PropertiesSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopCrossfadeProgressTest {
    @Test
    fun failedCrossfadeIsAttemptedOnceUntilTheTargetOccurrenceChanges() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(PropertiesSettings(Properties())).apply { crossfadeEnabled = true })
            val player = MusicPlayer()
            val outgoing = SongItem("out", "Outgoing", null, emptyList(), null)
            val incoming = SongItem("in", "Incoming", null, emptyList(), null)
            val queue = MusicQueue().apply { setQueue(listOf(outgoing, incoming), 0) }
            val video =
                DesktopVideoLifecycle(
                    this,
                    player,
                    queue,
                    status = { DesktopVideoPlaybackStatus(outgoing, 0, { true }, false, 1f, true) },
                    onUnavailable = {},
                    fetchSource = { _, _ -> null },
                )
            var fetches = 0
            val transitions =
                DesktopQueueTransitions(
                    this,
                    player,
                    queue,
                    video,
                    fetch = {
                        fetches++
                        null
                    },
                    onSongChanged = { _, _ -> },
                    onUnconsumedEof = {},
                )
            try {
                transitions.nearEnd(incoming, gapless = false)
                withTimeout(5_000) { while (transitions.isCrossfading) delay(1) }
                repeat(100) { transitions.nearEnd(incoming, gapless = false) }
                assertEquals(1, fetches)
                queue.setQueue(listOf(outgoing, incoming), 0)
                transitions.nearEnd(incoming, gapless = false)
                withTimeout(5_000) { while (transitions.isCrossfading) delay(1) }
                assertEquals(2, fetches)
            } finally {
                transitions.cancel()
                player.release()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun pausesProgressUntilPlaybackResumesOrEnds() {
        assertEquals(0.4f, nextDesktopCrossfadeProgress(0.4f, 0.6f, isPlaying = false, hasEnded = false))
        assertEquals(0.6f, nextDesktopCrossfadeProgress(0.4f, 0.6f, isPlaying = true, hasEnded = false))
        assertEquals(1f, nextDesktopCrossfadeProgress(0.4f, 0.6f, isPlaying = false, hasEnded = true))
        assertEquals(1f, nextDesktopCrossfadeProgress(0.99f, 0.99f, isPlaying = true, hasEnded = true))
    }
}
