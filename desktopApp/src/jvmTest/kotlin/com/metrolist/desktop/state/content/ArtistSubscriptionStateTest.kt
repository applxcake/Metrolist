package com.metrolist.desktop.state.content

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ArtistSubscriptionStateTest {
    @Test
    fun overlappingBrowseCannotReplaceSuccessfulToggleInEitherResponseOrder() {
        for (initiallySubscribed in listOf(false, true)) {
            for (browseStartsBeforeToggle in listOf(false, true)) {
                for (browseFinishesBeforeToggle in listOf(false, true)) {
                    val state = ArtistSubscriptionState()
                    state.applyBrowse(initiallySubscribed, state.revision)
                    val beforeToggle = state.revision
                    val requested = state.beginToggle()!!
                    val browseRevision = if (browseStartsBeforeToggle) beforeToggle else state.revision
                    assertEquals(!initiallySubscribed, requested)
                    assertNull(state.beginToggle())

                    if (browseFinishesBeforeToggle) {
                        state.applyBrowse(initiallySubscribed, browseRevision)
                        assertEquals(requested, state.isSubscribed)
                        state.finishToggle(requested, succeeded = true)
                    } else {
                        state.finishToggle(requested, succeeded = true)
                        state.applyBrowse(initiallySubscribed, browseRevision)
                    }

                    assertEquals(requested, state.isSubscribed)
                    assertEquals(initiallySubscribed, state.beginToggle())
                }
            }
        }
    }

    @Test
    fun failedToggleRollsBackAndRejectsOverlappingBrowseInEitherResponseOrder() {
        for (initiallySubscribed in listOf(false, true)) {
            for (browseFinishesBeforeToggle in listOf(false, true)) {
                val state = ArtistSubscriptionState()
                state.applyBrowse(initiallySubscribed, state.revision)
                val requested = state.beginToggle()!!
                val browseRevision = state.revision

                if (browseFinishesBeforeToggle) {
                    state.applyBrowse(requested, browseRevision)
                    state.finishToggle(requested, succeeded = false)
                } else {
                    state.finishToggle(requested, succeeded = false)
                    state.applyBrowse(requested, browseRevision)
                }

                assertEquals(initiallySubscribed, state.isSubscribed)
                assertEquals(requested, state.beginToggle())
            }
        }
    }

    @Test
    fun browseStartedAfterMutationCompletesCanReconcileRemoteChanges() {
        val state = ArtistSubscriptionState()
        val requested = state.beginToggle()!!
        state.finishToggle(requested, succeeded = true)
        state.applyBrowse(false, state.revision)
        assertEquals(false, state.isSubscribed)
        assertEquals(true, state.beginToggle())
    }
}
