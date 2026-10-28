package com.metrolist.android

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationRestorationViewModelTest {
    @Test
    fun navigationSaveKeyAndStartupFilterSurviveProcessRecreation() {
        val savedState = SavedStateHandle()
        val original = NavigationRestorationViewModel(savedState)
        assertTrue(original.shouldResetLibraryFilter("ALBUMS"))
        val restoredState = SavedStateHandle(savedState.keys().associateWith { savedState.get<Any?>(it) })
        val restartedProcess = NavigationRestorationViewModel(restoredState)
        assertEquals(original.saveKey, restartedProcess.saveKey)
        assertFalse(restartedProcess.shouldResetLibraryFilter("ALBUMS"))
        val freshLaunch = NavigationRestorationViewModel(SavedStateHandle())
        assertNotEquals(original.saveKey, freshLaunch.saveKey)
        assertTrue(freshLaunch.shouldResetLibraryFilter("ALBUMS"))
    }

    @Test
    fun homeStartupKeepsTheSavedLibraryFilter() {
        val state = NavigationRestorationViewModel(SavedStateHandle())
        assertFalse(state.shouldResetLibraryFilter("HOME"))
        assertFalse(state.shouldResetLibraryFilter("ALBUMS"))
    }
}
