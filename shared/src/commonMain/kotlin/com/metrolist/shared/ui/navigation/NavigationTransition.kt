package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp

/** Hosts shared elements between destinations. Null on hosts without one, where screens fall back to the plain transition. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalNavSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** Where [NavSharedTransitionLayout] draws its overlay, for clips expressed in overlay coordinates. */
class NavOverlayCoordinates {
    var coordinates: LayoutCoordinates? = null

    /** Corner radius each side of a shared album artwork currently draws with, so the other side can animate to it. */
    val radii = mutableStateMapOf<String, Dp>()
}

val LocalNavOverlayCoordinates = staticCompositionLocalOf<NavOverlayCoordinates?> { null }

/** The enter/exit scope of the destination being composed. */
val LocalNavVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Fade through between destinations, with scale driven by the theme's Expressive [MotionScheme]. */
@Immutable
class NavigationMotion internal constructor(
    private val scheme: MotionScheme,
) {
    internal val fadeOutSpec = tween<Float>(durationMillis = 90)
    internal val fadeInSpec = tween<Float>(durationMillis = 220, delayMillis = fadeOutSpec.durationMillis)
    internal val predictiveFadeSpec = scheme.fastEffectsSpec<Float>()

    fun transition(): ContentTransform =
        // Keep the outgoing title and grid invisible before the incoming page starts to appear.
        (scaleIn(scheme.fastSpatialSpec(), initialScale = 0.96f) + fadeIn(fadeInSpec))
            .togetherWith(scaleOut(scheme.fastSpatialSpec(), targetScale = 0.96f) + fadeOut(fadeOutSpec))

    fun predictiveBackTransition(): ContentTransform =
        (scaleIn(scheme.fastSpatialSpec(), initialScale = 0.96f) + fadeIn(predictiveFadeSpec))
            .togetherWith(scaleOut(scheme.fastSpatialSpec(), targetScale = 0.96f) + fadeOut(predictiveFadeSpec))
}

@Composable
fun rememberNavigationMotion(): NavigationMotion {
    val scheme = MaterialTheme.motionScheme
    return remember(scheme) { NavigationMotion(scheme) }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NavSharedTransitionLayout(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable () -> Unit,
) {
    val overlay = remember { NavOverlayCoordinates() }
    SharedTransitionLayout(modifier) {
        CompositionLocalProvider(
            LocalNavSharedTransitionScope provides this,
            LocalNavOverlayCoordinates provides overlay,
        ) {
            Box(
                Modifier.fillMaxSize().onPlaced { overlay.coordinates = it },
                contentAlignment = contentAlignment,
            ) { content() }
        }
    }
}

/** Always its own scope: the overlay then draws inside the caller's clip, below window chrome such as the desktop top bar and player. */
@Composable
fun NavigationTransition(
    route: Screen,
    content: @Composable (Screen) -> Unit,
) {
    val motion = rememberNavigationMotion()
    NavSharedTransitionLayout {
        AnimatedContent(
            targetState = route,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { motion.transition() },
            label = "navigationTransition",
        ) { destination ->
            CompositionLocalProvider(
                LocalNavVisibilityScope provides this,
                LocalAlbumArtworkSource provides (destination as? Screen.Album)?.artworkSource,
            ) { content(destination) }
        }
    }
}
