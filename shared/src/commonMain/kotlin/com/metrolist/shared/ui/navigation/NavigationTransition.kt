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
import com.metrolist.shared.ui.utils.rememberReduceVisualEffects

fun navigationEnterTransition(reduceVisualEffects: Boolean = false): EnterTransition {
    if (reduceVisualEffects) return EnterTransition.None
    val spec = tween<Float>(durationMillis = 200)
    return scaleIn(initialScale = 0.9f, animationSpec = spec) + fadeIn(animationSpec = spec)
}

fun navigationExitTransition(reduceVisualEffects: Boolean = false): ExitTransition {
    if (reduceVisualEffects) return ExitTransition.None
    val spec = tween<Float>(durationMillis = 200)
    return scaleOut(targetScale = 0.9f, animationSpec = spec) + fadeOut(animationSpec = spec)
}

@Composable
fun NavigationTransition(
    route: Screen,
    content: @Composable (Screen) -> Unit,
) {
    val reduceVisualEffects = rememberReduceVisualEffects()
    val enter = navigationEnterTransition(reduceVisualEffects)
    val exit = navigationExitTransition(reduceVisualEffects)
    AnimatedContent(
        targetState = route,
        transitionSpec = { enter togetherWith exit },
        label = "navigationTransition",
    ) { destination ->
        content(destination)
    }
}
