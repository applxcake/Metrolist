package com.metrolist.shared.ui.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerPresentationPolicyTest {
    @Test
    fun musicVideoRequiresActiveVisibleVideoMode() {
        assertTrue(shouldShowMusicVideoSurface(true, true, true))
        assertFalse(shouldShowMusicVideoSurface(false, true, true))
        assertFalse(shouldShowMusicVideoSurface(true, false, true))
        assertFalse(shouldShowMusicVideoSurface(true, true, false))
        assertFalse(shouldShowMusicVideoSurface(true, true, true, presentationAllowed = false))
    }

    @Test
    fun fullScreenLoadingYieldsToVisibleVideoTransitionIndicator() {
        assertTrue(shouldShowPlayerLoadingScreen(true, false))
        assertFalse(shouldShowPlayerLoadingScreen(true, true))
        assertFalse(shouldShowPlayerLoadingScreen(false, false))
    }

    @Test
    fun backgroundingRetainsSettledContentAndResumingReactivatesIt() {
        val foreground = resolvePlayerContentState(true, true, true, false)
        val background = resolvePlayerContentState(true, true, false, false)
        val resumed = resolvePlayerContentState(true, true, true, false)
        val collapsedInBackground = resolvePlayerContentState(false, false, false, false)
        val resumedCollapsed = resolvePlayerContentState(false, false, true, false)

        assertTrue(foreground.isActive)
        assertTrue(foreground.isPositionActive)
        assertTrue(background.isVisible)
        assertTrue(background.isSettled)
        assertFalse(background.isActive)
        assertFalse(background.isPositionActive)
        assertEquals(foreground, resumed)
        assertEquals(PlayerContentState(false, false, false, false), collapsedInBackground)
        assertEquals(collapsedInBackground, resumedCollapsed)
    }

    @Test
    fun sheetTransitionsResumePositionSamplesWithoutActivatingAnimationClocks() {
        for (screenVisible in listOf(true, false)) {
            val transitioning = resolvePlayerContentState(true, false, screenVisible, false)
            assertTrue(transitioning.isVisible)
            assertFalse(transitioning.isSettled)
            assertFalse(transitioning.isActive)
            assertEquals(screenVisible, transitioning.isPositionActive)
        }
    }

    @Test
    fun collapsedAndPictureInPicturePlayersDoNotRetainExpandedContent() {
        for (screenVisible in listOf(true, false)) {
            assertEquals(
                PlayerContentState(false, false, false, false),
                resolvePlayerContentState(false, false, screenVisible, false),
            )
            assertEquals(
                PlayerContentState(false, false, false, false),
                resolvePlayerContentState(true, true, screenVisible, true),
            )
        }
    }

    @Test
    fun videoPresentationSurvivesBackgroundWithoutKeepingPlaybackWorkActive() {
        for (screenVisible in listOf(true, false)) {
            val state = resolvePlayerContentState(true, true, screenVisible, false)
            assertTrue(shouldShowMusicVideoSurface(true, true, true, presentationAllowed = state.isSettled))
            assertEquals(screenVisible, state.isActive)
        }

        val hiddenStates =
            listOf(
                resolvePlayerContentState(false, false, true, false),
                resolvePlayerContentState(true, false, true, false),
                resolvePlayerContentState(true, true, true, true),
            )
        for (state in hiddenStates) {
            assertFalse(shouldShowMusicVideoSurface(true, true, true, presentationAllowed = state.isSettled))
            assertFalse(state.isActive)
        }
    }
}
