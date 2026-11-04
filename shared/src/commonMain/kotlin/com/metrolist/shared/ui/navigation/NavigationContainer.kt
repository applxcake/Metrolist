package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.YTItem
import kotlin.uuid.Uuid

/** A source is offered only during its click callback, so later navigation cannot consume a stale tap. */
class NavigationContainerState {
    internal var pending: Pair<String, String>? = null
    internal var pendingPopup: NavigationPopupOrigin? = null

    internal fun takePopupSource(): NavigationPopupOrigin? = pendingPopup.also { pendingPopup = null }

    private val singletonSources = mutableStateMapOf<Screen, String>()
    var direction by mutableStateOf(NavigationDirection.FORWARD)
        internal set
    var topLevelSwitch by mutableStateOf(false)
        internal set

    internal fun attachSource(route: Screen): Screen {
        pendingPopup = null
        val offered = pending
        if (offered == null) {
            singletonSources.remove(route)
            return route
        }
        val (key, source) = offered
        pending = null
        if (route.containerDestinationKey != key) return route
        val destination = route.withContainerSource(source)
        if (destination.containerSource == null) singletonSources[route] = source
        return destination
    }

    fun sourceFor(route: Screen): String? = route.containerSource ?: singletonSources[route]
}

val LocalNavigationContainerState = staticCompositionLocalOf<NavigationContainerState?> { null }

class NavigationContainerSource internal constructor(
    private val destination: Screen?,
    private val token: String,
    private val state: NavigationContainerState?,
) {
    fun select(onClick: () -> Unit) {
        if (destination == null || state == null) {
            onClick()
            return
        }
        state.pending = destination.containerDestinationKey to token
        try {
            onClick()
        } finally {
            state.pending = null
        }
    }

    @Composable
    fun modifier(shape: Shape): Modifier =
        if (destination != null && state != null) Modifier.navigationContainerTransform(token, shape) else Modifier
}

@Composable
fun rememberNavigationContainerSource(destination: Screen?): NavigationContainerSource {
    val state = LocalNavigationContainerState.current
    val token = rememberSaveable(destination?.containerDestinationKey) { Uuid.random().toString() }
    return remember(destination, token, state) { NavigationContainerSource(destination, token, state) }
}

fun YTItem.containerDestination(): Screen? =
    when (this) {
        is AlbumItem -> Screen.Album(id)
        is ArtistItem -> Screen.Artist(id)
        is PodcastItem -> Screen.Podcast(id)
        is PlaylistItem -> if (id.startsWith("MPSP")) Screen.Podcast(id) else Screen.Playlist(id)
        else -> null
    }

private val ExitingLayoutClip = GenericShape { _, _ -> }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.navigationContainerTransform(
    source: String?,
    shape: Shape,
    visibilityScope: AnimatedVisibilityScope? = LocalNavVisibilityScope.current,
    fadeContent: Boolean = true,
    releaseInputOnExit: Boolean = false,
): Modifier {
    val scope = LocalNavSharedTransitionScope.current
    val visibility = visibilityScope
    val motion = rememberNavigationMotion()
    if (source == null || scope == null || visibility == null || !motion.enabled) return this
    val boundsSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    return with(scope) {
        val contentState = rememberSharedContentState("container:$source")
        // The overlay draws the exiting container. Clip its full-size layout so taps reach the page underneath.
        val layout =
            if (releaseInputOnExit) {
                graphicsLayer {
                    clip = contentState.isMatchFound && visibility.transition.targetState == EnterExitState.PostExit
                    this.shape = ExitingLayoutClip
                }
            } else {
                this@navigationContainerTransform
            }
        layout.sharedBounds(
            contentState,
            animatedVisibilityScope = visibility,
            boundsTransform = BoundsTransform { _, _ -> boundsSpec },
            enter = if (fadeContent) fadeIn(effects) else EnterTransition.None,
            exit = if (fadeContent) fadeOut(effects) else ExitTransition.None,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

@Composable
fun NavigationDestination(
    route: Screen,
    visibility: AnimatedVisibilityScope,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalNavVisibilityScope provides visibility,
        LocalAlbumArtworkSource provides (route as? Screen.Album)?.artworkSource,
    ) {
        val source = LocalNavigationContainerState.current?.sourceFor(route) ?: route.containerSource
        Box(
            Modifier.fillMaxSize().navigationContainerTransform(source, MaterialTheme.shapes.large, releaseInputOnExit = true),
        ) { content() }
    }
}

/** Gives a persistent control an exit scope when its tap opens a destination. */
@Composable
fun NavigationContainerControl(
    destination: Screen,
    visible: Boolean,
    content: @Composable (NavigationContainerSource) -> Unit,
) {
    val source = rememberNavigationContainerSource(destination)
    AnimatedVisibility(visible, enter = EnterTransition.None, exit = ExitTransition.None) {
        CompositionLocalProvider(LocalNavVisibilityScope provides this) { content(source) }
    }
}
