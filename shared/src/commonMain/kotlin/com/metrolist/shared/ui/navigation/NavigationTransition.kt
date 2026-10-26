package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/** Screen transitions driven by the theme's Expressive [MotionScheme]. */
@Immutable
class NavigationMotion internal constructor(
    private val scheme: MotionScheme,
    layoutDirection: LayoutDirection,
) {
    // New screens enter from the reading direction's end.
    private val forward = if (layoutDirection == LayoutDirection.Rtl) -1 else 1

    /** Shared-axis push: the new screen springs in from the end while the old one drifts back and fades. */
    fun push(): ContentTransform =
        (slideInHorizontally(scheme.defaultSpatialSpec()) { forward * it / 5 } + fadeIn(scheme.defaultEffectsSpec()))
            .togetherWith(slideOutHorizontally(scheme.defaultSpatialSpec()) { -forward * it / 10 } + fadeOut(scheme.fastEffectsSpec()))

    /** Reverse of [push], so going back reads as returning along the same axis. */
    fun pop(): ContentTransform =
        (slideInHorizontally(scheme.defaultSpatialSpec()) { -forward * it / 10 } + fadeIn(scheme.defaultEffectsSpec()))
            .togetherWith(slideOutHorizontally(scheme.defaultSpatialSpec()) { forward * it / 5 } + fadeOut(scheme.fastEffectsSpec()))

    /** Predictive back: the leaving screen shrinks away under the gesture while the previous one settles in behind it. */
    fun predictivePop(): ContentTransform =
        (fadeIn(scheme.defaultEffectsSpec()) + scaleIn(scheme.defaultSpatialSpec(), initialScale = 0.96f))
            .togetherWith(fadeOut(scheme.defaultEffectsSpec()) + scaleOut(scheme.defaultSpatialSpec(), targetScale = 0.9f))

    /** Fade-through for changes without a direction, such as desktop destinations and popups. */
    fun fadeThrough(): ContentTransform =
        (fadeIn(scheme.defaultEffectsSpec()) + scaleIn(scheme.defaultSpatialSpec(), initialScale = 0.92f))
            .togetherWith(fadeOut(scheme.fastEffectsSpec()))
}

@Composable
fun rememberNavigationMotion(): NavigationMotion {
    val scheme = MaterialTheme.motionScheme
    val layoutDirection = LocalLayoutDirection.current
    return remember(scheme, layoutDirection) { NavigationMotion(scheme, layoutDirection) }
}

@Composable
fun NavigationTransition(
    route: Screen,
    content: @Composable (Screen) -> Unit,
) {
    val motion = rememberNavigationMotion()
    AnimatedContent(
        targetState = route,
        transitionSpec = { motion.fadeThrough() },
        label = "navigationTransition",
    ) { destination ->
        content(destination)
    }
}
