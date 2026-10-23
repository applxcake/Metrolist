package com.metrolist.shared.ui.navigation

import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import kotlin.test.Test
import kotlin.test.assertEquals

class AdaptiveInteractionTest {
    @Test
    fun pointerWindowsUseDesktopConventionsOnlyWhenExpandedAndKeepTheirMeasuredLayout() {
        for (width in listOf(360, 600, 839, 840, 1200, 1920)) {
            val touch = calculateAdaptiveLayout(AdaptiveFormFactor.TOUCH, width, 900)
            assertEquals(touch, touch.withPointerInput(false))
            val pointer = touch.withPointerInput(true)
            assertEquals(if (width >= 840) AdaptiveFormFactor.DESKTOP else AdaptiveFormFactor.TOUCH, pointer.formFactor)
            assertEquals(touch.copy(formFactor = pointer.formFactor), pointer)
        }
        for (form in listOf(AdaptiveFormFactor.TELEVISION, AdaptiveFormFactor.AUTOMOTIVE, AdaptiveFormFactor.DESKTOP)) {
            val layout = calculateAdaptiveLayout(form, 1200, 900)
            assertEquals(layout, layout.withPointerInput(true))
            assertEquals(layout, layout.withPointerInput(false))
            if (form == AdaptiveFormFactor.TELEVISION) {
                assertEquals(NavigationSuiteType.WideNavigationRailCollapsed, layout.navigationSuiteType)
            }
        }
    }

    @Test
    fun sidebarKeepsVisibleDestinationOrderAndIgnoresUnknownOrMalformedEntries() {
        assertEquals(
            listOf(Screen.Library, Screen.History, Screen.ListenTogether),
            visibleSidebarScreens("library:true,home:false,unknown:true,broken,stats:invalid,history:true,together:true,library:true"),
        )
        assertEquals(emptyList(), visibleSidebarScreens(""))
    }
}
