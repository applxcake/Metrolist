package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/** The one screen transition used for every push, pop and predictive back, driven by the theme's Expressive [MotionScheme]. */
@Immutable
class NavigationMotion internal constructor(
    private val scheme: MotionScheme,
) {
    fun transition(): ContentTransform =
        (scaleIn(scheme.fastSpatialSpec(), initialScale = 0.96f) + fadeIn(scheme.fastEffectsSpec()))
            .togetherWith(scaleOut(scheme.fastSpatialSpec(), targetScale = 0.96f) + fadeOut(scheme.fastEffectsSpec()))
}

@Composable
fun rememberNavigationMotion(): NavigationMotion {
    val scheme = MaterialTheme.motionScheme
    return remember(scheme) { NavigationMotion(scheme) }
}

@Composable
fun NavigationTransition(
    route: Screen,
    content: @Composable (Screen) -> Unit,
) {
    val motion = rememberNavigationMotion()
    AnimatedContent(
        targetState = route,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = { motion.transition() },
        label = "navigationTransition",
    ) { destination ->
        content(destination)
    }
}
