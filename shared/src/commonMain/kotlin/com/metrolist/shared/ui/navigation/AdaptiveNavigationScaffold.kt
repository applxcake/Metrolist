package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteColors
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldValue
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.adaptive.navigationsuite.rememberNavigationSuiteScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.window.core.layout.WindowSizeClass

class AdaptiveNavigationItem<T>(
    val key: T,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
)

/** Device conventions that cannot be inferred from an app window's dimensions. */
enum class AdaptiveFormFactor {
    /** Phones, foldables, and tablets; the current app window determines the layout. */
    TOUCH,

    DESKTOP,
    TELEVISION,

    /** The parked app UI. Android Auto and driving-mode AAOS use the system MediaLibrary host. */
    AUTOMOTIVE,
}

enum class AdaptiveWidthBreakpoint {
    COMPACT,
    MEDIUM,
    EXPANDED,
    LARGE,
    EXTRA_LARGE,
}

enum class AdaptiveHeightBreakpoint {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

@Immutable
data class AdaptiveLayout(
    val formFactor: AdaptiveFormFactor,
    val widthBreakpoint: AdaptiveWidthBreakpoint,
    val heightBreakpoint: AdaptiveHeightBreakpoint,
    val recommendedPaneCount: Int,
    val maximumPaneCount: Int,
    val navigationSuiteType: NavigationSuiteType,
)

val NavigationSuiteType.isNavigationBar: Boolean
    get() =
        this == NavigationSuiteType.ShortNavigationBarCompact ||
            this == NavigationSuiteType.ShortNavigationBarMedium ||
            this == NavigationSuiteType.NavigationBar

@Composable
fun currentAdaptiveLayout(formFactor: AdaptiveFormFactor): AdaptiveLayout {
    val adaptiveInfo = currentWindowAdaptiveInfoV2()
    return calculateAdaptiveLayout(
        formFactor = formFactor,
        windowSizeClass = adaptiveInfo.windowSizeClass,
        isTabletop = adaptiveInfo.windowPosture.isTabletop,
    )
}

internal fun calculateAdaptiveLayout(
    formFactor: AdaptiveFormFactor,
    minWidthDp: Int,
    minHeightDp: Int,
    isTabletop: Boolean = false,
): AdaptiveLayout =
    calculateAdaptiveLayout(
        formFactor = formFactor,
        windowSizeClass = WindowSizeClass(minWidthDp, minHeightDp),
        isTabletop = isTabletop,
    )

internal fun calculateAdaptiveLayout(
    formFactor: AdaptiveFormFactor,
    windowSizeClass: WindowSizeClass,
    isTabletop: Boolean = false,
): AdaptiveLayout {
    val widthBreakpoint =
        when {
            windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXTRA_LARGE_LOWER_BOUND) -> {
                AdaptiveWidthBreakpoint.EXTRA_LARGE
            }

            windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_LARGE_LOWER_BOUND) -> {
                AdaptiveWidthBreakpoint.LARGE
            }

            windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) -> {
                AdaptiveWidthBreakpoint.EXPANDED
            }

            windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> {
                AdaptiveWidthBreakpoint.MEDIUM
            }

            else -> {
                AdaptiveWidthBreakpoint.COMPACT
            }
        }
    val heightBreakpoint =
        when {
            windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_EXPANDED_LOWER_BOUND) -> {
                AdaptiveHeightBreakpoint.EXPANDED
            }

            windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND) -> {
                AdaptiveHeightBreakpoint.MEDIUM
            }

            else -> {
                AdaptiveHeightBreakpoint.COMPACT
            }
        }
    val hasRoomForMultiplePanes =
        heightBreakpoint != AdaptiveHeightBreakpoint.COMPACT &&
            widthBreakpoint >= AdaptiveWidthBreakpoint.EXPANDED
    val recommendedPaneCount = if (hasRoomForMultiplePanes) 2 else 1
    val maximumPaneCount =
        when {
            heightBreakpoint == AdaptiveHeightBreakpoint.COMPACT -> 1
            widthBreakpoint == AdaptiveWidthBreakpoint.EXTRA_LARGE -> 3
            widthBreakpoint >= AdaptiveWidthBreakpoint.MEDIUM -> 2
            else -> 1
        }
    val automaticNavigationType =
        when {
            widthBreakpoint == AdaptiveWidthBreakpoint.COMPACT -> NavigationSuiteType.ShortNavigationBarCompact
            heightBreakpoint == AdaptiveHeightBreakpoint.COMPACT || isTabletop -> NavigationSuiteType.ShortNavigationBarMedium
            else -> NavigationSuiteType.WideNavigationRailCollapsed
        }
    val navigationSuiteType =
        when {
            formFactor == AdaptiveFormFactor.TELEVISION -> {
                NavigationSuiteType.WideNavigationRailExpanded
            }

            formFactor == AdaptiveFormFactor.AUTOMOTIVE && !automaticNavigationType.isNavigationBar -> {
                NavigationSuiteType.WideNavigationRailExpanded
            }

            else -> {
                automaticNavigationType
            }
        }

    return AdaptiveLayout(
        formFactor = formFactor,
        widthBreakpoint = widthBreakpoint,
        heightBreakpoint = heightBreakpoint,
        recommendedPaneCount = recommendedPaneCount,
        maximumPaneCount = maximumPaneCount,
        navigationSuiteType = navigationSuiteType,
    )
}

@Composable
fun <T> AdaptiveNavigationScaffold(
    layout: AdaptiveLayout,
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    navigationVisible: Boolean = true,
    navigationSuiteType: NavigationSuiteType = layout.navigationSuiteType,
    navigationSuiteColors: NavigationSuiteColors = NavigationSuiteDefaults.colors(),
    containerColor: Color = Color.Transparent,
    navigationItemVerticalArrangement: Arrangement.Vertical = Arrangement.Top,
    itemModifier: @Composable (T) -> Modifier = { Modifier },
    navigationHeader: @Composable (NavigationSuiteType) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val navigationItems: @Composable () -> Unit = {
        items.forEach { item ->
            val selected = item.key == selectedKey
            NavigationSuiteItem(
                selected = selected,
                onClick = { onSelect(item.key) },
                icon = {
                    AnimatedContent(
                        targetState = selected,
                        transitionSpec = {
                            (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith
                                (fadeOut() + scaleOut(targetScale = 0.8f))
                        },
                        contentKey = { it },
                    ) { isSelected ->
                        Icon(
                            imageVector = if (isSelected) item.selectedIcon else item.icon,
                            contentDescription = item.label,
                        )
                    }
                },
                label = { Text(item.label) },
                modifier = itemModifier(item.key),
                navigationSuiteType = navigationSuiteType,
            )
        }
    }

    val state =
        rememberNavigationSuiteScaffoldState(
            if (navigationVisible) NavigationSuiteScaffoldValue.Visible else NavigationSuiteScaffoldValue.Hidden,
        )
    LaunchedEffect(navigationVisible) {
        if (navigationVisible) state.show() else state.hide()
    }

    NavigationSuiteScaffold(
        navigationItems = navigationItems,
        modifier = modifier,
        navigationSuiteType = navigationSuiteType,
        navigationSuiteColors = navigationSuiteColors,
        state = state,
        containerColor = containerColor,
        navigationItemVerticalArrangement = navigationItemVerticalArrangement,
        primaryActionContent = { navigationHeader(navigationSuiteType) },
        content = content,
    )
}
