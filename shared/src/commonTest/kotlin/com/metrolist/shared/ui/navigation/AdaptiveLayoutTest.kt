package com.metrolist.shared.ui.navigation

import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.window.core.layout.WindowSizeClass
import kotlin.test.Test
import kotlin.test.assertEquals

class AdaptiveLayoutTest {
    @Test
    fun classifiesAllMaterialWidthBreakpoints() {
        val cases =
            listOf(
                599 to AdaptiveWidthBreakpoint.COMPACT,
                600 to AdaptiveWidthBreakpoint.MEDIUM,
                839 to AdaptiveWidthBreakpoint.MEDIUM,
                840 to AdaptiveWidthBreakpoint.EXPANDED,
                1199 to AdaptiveWidthBreakpoint.EXPANDED,
                1200 to AdaptiveWidthBreakpoint.LARGE,
                1599 to AdaptiveWidthBreakpoint.LARGE,
                1600 to AdaptiveWidthBreakpoint.EXTRA_LARGE,
            )

        cases.forEach { (width, expected) ->
            assertEquals(
                expected,
                calculateAdaptiveLayout(
                    formFactor = AdaptiveFormFactor.TOUCH,
                    windowSizeClass = WindowSizeClass(width, 900),
                ).widthBreakpoint,
            )
        }
    }

    @Test
    fun classifiesAllMaterialHeightBreakpoints() {
        val cases =
            listOf(
                479 to AdaptiveHeightBreakpoint.COMPACT,
                480 to AdaptiveHeightBreakpoint.MEDIUM,
                899 to AdaptiveHeightBreakpoint.MEDIUM,
                900 to AdaptiveHeightBreakpoint.EXPANDED,
            )

        cases.forEach { (height, expected) ->
            assertEquals(
                expected,
                calculateAdaptiveLayout(
                    formFactor = AdaptiveFormFactor.TOUCH,
                    windowSizeClass = WindowSizeClass(840, height),
                ).heightBreakpoint,
            )
        }
    }

    @Test
    fun choosesNavigationForEverySupportedFormFactor() {
        assertEquals(
            NavigationSuiteType.ShortNavigationBarCompact,
            calculateAdaptiveLayout(AdaptiveFormFactor.TOUCH, 412, 915).navigationSuiteType,
        )
        assertEquals(
            NavigationSuiteType.ShortNavigationBarMedium,
            calculateAdaptiveLayout(AdaptiveFormFactor.TOUCH, 915, 412).navigationSuiteType,
        )
        assertEquals(
            NavigationSuiteType.WideNavigationRailCollapsed,
            calculateAdaptiveLayout(AdaptiveFormFactor.TOUCH, 800, 1280).navigationSuiteType,
        )
        assertEquals(
            NavigationSuiteType.ShortNavigationBarMedium,
            calculateAdaptiveLayout(AdaptiveFormFactor.TOUCH, 840, 700, isTabletop = true).navigationSuiteType,
        )
        assertEquals(
            NavigationSuiteType.WideNavigationRailExpanded,
            calculateAdaptiveLayout(
                AdaptiveFormFactor.DESKTOP,
                1440,
                900,
                navigationRailExpanded = true,
            ).navigationSuiteType,
        )
        assertEquals(
            NavigationSuiteType.WideNavigationRailExpanded,
            calculateAdaptiveLayout(AdaptiveFormFactor.TELEVISION, 1920, 1080).navigationSuiteType,
        )
        assertEquals(
            NavigationSuiteType.WideNavigationRailExpanded,
            calculateAdaptiveLayout(AdaptiveFormFactor.AUTOMOTIVE, 1280, 720).navigationSuiteType,
        )
        assertEquals(
            NavigationSuiteType.ShortNavigationBarCompact,
            calculateAdaptiveLayout(AdaptiveFormFactor.AUTOMOTIVE, 480, 960).navigationSuiteType,
        )
    }

    @Test
    fun followsMaterialPaneRecommendationsAndLimits() {
        val medium = calculateAdaptiveLayout(AdaptiveFormFactor.TOUCH, 700, 1000)
        val expanded = calculateAdaptiveLayout(AdaptiveFormFactor.TOUCH, 1000, 700)
        val extraLarge = calculateAdaptiveLayout(AdaptiveFormFactor.DESKTOP, 1800, 1000)
        val shortExtraLarge = calculateAdaptiveLayout(AdaptiveFormFactor.DESKTOP, 1800, 400)

        assertEquals(1, medium.recommendedPaneCount)
        assertEquals(2, medium.maximumPaneCount)
        assertEquals(2, expanded.recommendedPaneCount)
        assertEquals(2, expanded.maximumPaneCount)
        assertEquals(2, extraLarge.recommendedPaneCount)
        assertEquals(3, extraLarge.maximumPaneCount)
        assertEquals(1, shortExtraLarge.recommendedPaneCount)
        assertEquals(1, shortExtraLarge.maximumPaneCount)
    }
}
