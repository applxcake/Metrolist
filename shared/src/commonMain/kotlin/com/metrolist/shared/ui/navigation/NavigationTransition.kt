package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable

fun navigationEnterTransition(): EnterTransition {
    val spec = tween<Float>(durationMillis = 200)
    return scaleIn(initialScale = 0.9f, animationSpec = spec) + fadeIn(animationSpec = spec)
}

fun navigationExitTransition(): ExitTransition {
    val spec = tween<Float>(durationMillis = 200)
    return scaleOut(targetScale = 0.9f, animationSpec = spec) + fadeOut(animationSpec = spec)
}

@Composable
fun NavigationTransition(
    route: Screen,
    content: @Composable (Screen) -> Unit,
) {
    val enter = navigationEnterTransition()
    val exit = navigationExitTransition()
    AnimatedContent(
        targetState = route,
        transitionSpec = { enter togetherWith exit },
        label = "navigationTransition",
    ) { destination ->
        content(destination)
    }
}
