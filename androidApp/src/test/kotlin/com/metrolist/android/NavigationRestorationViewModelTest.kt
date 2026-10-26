package com.metrolist.android

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationRestorationViewModelTest {
    @Test
    fun navigationSaveKeySurvivesActivityRecreationButNotProcessRecreation() {
        val retainedOwner =
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        val restartedOwner =
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        val original = ViewModelProvider(retainedOwner)[NavigationRestorationViewModel::class.java]
        val recreatedActivity = ViewModelProvider(retainedOwner)[NavigationRestorationViewModel::class.java]
        val restartedProcess = ViewModelProvider(restartedOwner)[NavigationRestorationViewModel::class.java]

        assertEquals(original.saveKey, recreatedActivity.saveKey)
        assertNotEquals(original.saveKey, restartedProcess.saveKey)
        assertTrue(original.shouldResetLibraryFilter("ALBUMS"))
        assertFalse(recreatedActivity.shouldResetLibraryFilter("ALBUMS"))
        assertTrue(restartedProcess.shouldResetLibraryFilter("ALBUMS"))
    }

    @Test
    fun homeStartupKeepsTheSavedLibraryFilter() {
        val state = NavigationRestorationViewModel()

        assertFalse(state.shouldResetLibraryFilter("HOME"))
        assertFalse(state.shouldResetLibraryFilter("ALBUMS"))
    }
}
