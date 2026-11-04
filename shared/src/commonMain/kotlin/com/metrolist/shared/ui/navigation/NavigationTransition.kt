package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Hosts shared elements between destinations. Null on hosts without one, where screens fall back to the plain transition. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalNavSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** Where [NavSharedTransitionLayout] draws its overlay, for clips expressed in overlay coordinates. */
class NavOverlayCoordinates {
    var coordinates: LayoutCoordinates? = null
    var contentCoordinates: LayoutCoordinates? = null

    /** Corner radius each side of a shared album artwork currently draws with, so the other side can animate to it. */
    val radii = mutableStateMapOf<String, Dp>()
}

val LocalNavOverlayCoordinates = staticCompositionLocalOf<NavOverlayCoordinates?> { null }

/** The enter/exit scope of the destination being composed. */
val LocalNavVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

private val SharedAxisDistance = 30.dp
private const val FADE_THROUGH_SCALE = 0.92f
private const val SHARED_AXIS_SCALE = 0.8f
private const val SHARED_AXIS_EXPANDED_SCALE = 1.1f

/** Uses the theme's effects curve, with a delay that keeps destination text from overlapping. */
private fun FiniteAnimationSpec<Float>.effectsTween(delayMillis: Int = 0): TweenSpec<Float> {
    val animation = TargetBasedAnimation(this, Float.VectorConverter, 0f, 1f)
    val durationMillis = (animation.durationNanos / 1_000_000).toInt().coerceAtLeast(1)
    return tween(
        durationMillis = durationMillis,
        delayMillis = delayMillis,
        easing =
            Easing { fraction ->
                when (fraction) {
                    0f -> 0f
                    1f -> 1f
                    else -> animation.getValueFromNanos((fraction * animation.durationNanos).toLong()).coerceIn(0f, 1f)
                }
            },
    )
}

@Immutable
class NavigationMotion internal constructor(
    private val scheme: MotionScheme,
    val enabled: Boolean = true,
    private val axisDistance: Int = 30,
    private val layoutDirection: LayoutDirection = LayoutDirection.Ltr,
) {
    internal val fadeOutSpec = scheme.fastEffectsSpec<Float>().effectsTween()
    internal val fadeInSpec = scheme.defaultEffectsSpec<Float>().effectsTween(delayMillis = fadeOutSpec.durationMillis)
    internal val predictiveFadeSpec = scheme.fastEffectsSpec<Float>()
    val popupEnter: EnterTransition
        get() =
            if (enabled) {
                fadeIn(
                    scheme.fastEffectsSpec(),
                ) + scaleIn(scheme.fastSpatialSpec(), initialScale = 0.8f)
            } else {
                EnterTransition.None
            }
    val popupExit: ExitTransition
        get() = if (enabled) fadeOut(scheme.fastEffectsSpec()) else ExitTransition.None

    fun transition(
        pattern: NavigationPattern = NavigationPattern.FadeThrough,
        direction: NavigationDirection = NavigationDirection.FORWARD,
        predictive: Boolean = false,
    ): ContentTransform {
        if (!enabled) return EnterTransition.None togetherWith ExitTransition.None
        val enter = fadeIn(if (predictive) predictiveFadeSpec else fadeInSpec)
        val exit = fadeOut(if (predictive) predictiveFadeSpec else fadeOutSpec)
        return when (pattern) {
            NavigationPattern.ContainerTransform -> {
                enter togetherWith exit
            }

            NavigationPattern.SharedAxisX -> {
                val sign =
                    (if (direction == NavigationDirection.FORWARD) 1 else -1) *
                        (if (layoutDirection == LayoutDirection.Ltr) 1 else -1)
                (enter + slideInHorizontally(scheme.defaultSpatialSpec()) { sign * axisDistance }) togetherWith
                    (exit + slideOutHorizontally(scheme.defaultSpatialSpec()) { -sign * axisDistance })
            }

            NavigationPattern.SharedAxisZ -> {
                val forward = direction == NavigationDirection.FORWARD
                (
                    enter +
                        scaleIn(
                            scheme.defaultSpatialSpec(),
                            initialScale = if (forward) SHARED_AXIS_SCALE else SHARED_AXIS_EXPANDED_SCALE,
                        )
                ) togetherWith
                    (
                        exit +
                            scaleOut(
                                scheme.defaultSpatialSpec(),
                                targetScale = if (forward) SHARED_AXIS_EXPANDED_SCALE else SHARED_AXIS_SCALE,
                            )
                    )
            }

            NavigationPattern.FadeThrough -> {
                (enter + scaleIn(scheme.fastSpatialSpec(), initialScale = FADE_THROUGH_SCALE)) togetherWith exit
            }

            NavigationPattern.Fade -> {
                popupEnter togetherWith popupExit
            }
        }
    }

    fun predictiveBackTransition(pattern: NavigationPattern? = null): ContentTransform =
        if (pattern != null) {
            transition(pattern, NavigationDirection.BACK, predictive = true)
        } else if (enabled) {
            (scaleIn(scheme.fastSpatialSpec(), initialScale = FADE_THROUGH_SCALE) + fadeIn(predictiveFadeSpec))
                .togetherWith(scaleOut(scheme.fastSpatialSpec(), targetScale = FADE_THROUGH_SCALE) + fadeOut(predictiveFadeSpec))
        } else {
            EnterTransition.None togetherWith ExitTransition.None
        }
}

@Composable
fun rememberNavigationMotion(): NavigationMotion {
    val scheme = MaterialTheme.motionScheme
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val distance = with(LocalDensity.current) { SharedAxisDistance.roundToPx() }
    val direction = LocalLayoutDirection.current
    return remember(scheme, scale, distance, direction) { NavigationMotion(scheme, scale > 0f, distance, direction) }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NavSharedTransitionLayout(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable () -> Unit,
) {
    val parent = LocalNavSharedTransitionScope.current
    val parentOverlay = LocalNavOverlayCoordinates.current
    if (parent != null) {
        Box(modifier.onPlaced { parentOverlay?.contentCoordinates = it }, contentAlignment = contentAlignment) { content() }
        return
    }
    val overlay = remember { NavOverlayCoordinates() }
    SharedTransitionLayout(modifier) {
        CompositionLocalProvider(
            LocalNavSharedTransitionScope provides this,
            LocalNavOverlayCoordinates provides overlay,
        ) {
            Box(
                Modifier.fillMaxSize().resetPopupSource(LocalNavigationContainerState.current).onPlaced { overlay.coordinates = it },
                contentAlignment = contentAlignment,
            ) { content() }
        }
    }
}

/** Marks the content viewport inside the window's shared transition host. */
@Composable
fun NavigationTransition(
    route: Screen,
    content: @Composable (Screen) -> Unit,
) {
    val motion = rememberNavigationMotion()
    val state = LocalNavigationContainerState.current
    val savedState = rememberSaveableStateHolder()
    NavSharedTransitionLayout {
        AnimatedContent(
            targetState = route,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val direction = state?.direction ?: NavigationDirection.FORWARD
                motion.transition(
                    navigationPattern(
                        initialState,
                        targetState,
                        direction,
                        state?.topLevelSwitch == true,
                        state?.sourceFor(if (direction == NavigationDirection.BACK) initialState else targetState) != null,
                    ),
                    direction,
                )
            },
            label = "navigationTransition",
        ) { destination ->
            NavigationDestination(destination, this) {
                savedState.SaveableStateProvider(destination.toString()) { content(destination) }
            }
        }
    }
}

/** Shares one transition host across navigation content and the controls that open it. */
@Composable
fun NavigationContentProvider(
    vararg values: ProvidedValue<*>,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(*values) { NavSharedTransitionLayout(content = content) }
}
