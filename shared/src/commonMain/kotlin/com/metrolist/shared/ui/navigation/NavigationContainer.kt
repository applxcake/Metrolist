package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape

/** A popup offer lasts until a popup consumes it or navigation clears it. */
class NavigationContainerState {
    val input = NavigationInputState()
    internal var pendingPopup: NavigationPopupOrigin? = null

    internal fun takePopupSource(): NavigationPopupOrigin? = pendingPopup.also { pendingPopup = null }
}

val LocalNavigationContainerState = staticCompositionLocalOf<NavigationContainerState?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.navigationContainerTransform(
    source: String?,
    shape: Shape,
    visibilityScope: AnimatedVisibilityScope? = LocalNavVisibilityScope.current,
    fadeContent: Boolean = true,
): Modifier {
    val scope = LocalNavSharedTransitionScope.current
    val visibility = visibilityScope
    val motion = rememberNavigationMotion()
    if (source == null || scope == null || visibility == null || !motion.enabled) return this
    val boundsSpec = MaterialTheme.motionScheme.fastSpatialSpec<Rect>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    return with(scope) {
        val contentState = rememberSharedContentState("container:$source")
        sharedBounds(
            contentState,
            animatedVisibilityScope = visibility,
            boundsTransform = BoundsTransform { _, _ -> boundsSpec },
            enter = if (fadeContent) fadeIn(effects) else EnterTransition.None,
            exit = if (fadeContent) fadeOut(effects) else ExitTransition.None,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }.blockInput(!visibility.transition.acceptsInput(EnterExitState.Visible))
}

@Composable
fun NavigationDestination(
    route: Screen,
    visibility: AnimatedVisibilityScope,
    content: @Composable () -> Unit,
) {
    val input = LocalNavigationContainerState.current?.input
    val settled = visibility.transition.acceptsInput(EnterExitState.Visible)
    CompositionLocalProvider(
        LocalNavVisibilityScope provides visibility,
        LocalAlbumArtworkSource provides (route as? Screen.Album)?.artworkSource,
    ) {
        Box(Modifier.fillMaxSize().blockInput(!(input?.acceptsInput(route, settled) ?: settled))) { content() }
    }
}
