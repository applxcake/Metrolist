package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable

@Composable
fun NavigationTransition(
    route: Screen,
    direction: NavigationDirection,
    content: @Composable (Screen) -> Unit,
) {
    AnimatedContent(
        targetState = route,
        transitionSpec = {
            val isBack = direction == NavigationDirection.BACK
            val enterSign = if (isBack) -1 else 1
            val exitSign = if (isBack) 1 else -1
            val fadeDuration = tween<Float>(200, easing = FastOutSlowInEasing)
            (
                fadeIn(fadeDuration) +
                    slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { (it * 0.06f * enterSign).toInt() }
            ) togetherWith (
                fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                    slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { (it * 0.06f * exitSign).toInt() }
            )
        },
        label = "navigationTransition",
    ) { destination ->
        content(destination)
    }
}
