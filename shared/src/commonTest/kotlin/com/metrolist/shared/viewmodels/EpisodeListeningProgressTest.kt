package com.metrolist.shared.viewmodels

import com.metrolist.shared.db.entities.EpisodeListeningProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EpisodeListeningProgressTest {
    @Test
    fun historyDoesNotInventACompletedPosition() {
        val played = EpisodeListeningProgress("episode", 100, null, true)
        assertTrue(played.hasStarted)
        assertNull(played.fraction())
        assertFalse(played.copy(played = false).hasStarted)
    }

    @Test
    fun checkpointUsesSecondsForDurationAndMillisecondsForPosition() {
        val partial = EpisodeListeningProgress("episode", 100, 25_000, false)
        assertTrue(partial.hasStarted)
        assertEquals(0.25f, partial.fraction())
        assertEquals(0.5f, partial.fraction(50))
        assertEquals(1f, partial.copy(playbackPosition = 150_000).fraction())
        assertNull(partial.copy(duration = -1).fraction())
        assertNull(partial.copy(playbackPosition = -1).fraction())
    }
}
