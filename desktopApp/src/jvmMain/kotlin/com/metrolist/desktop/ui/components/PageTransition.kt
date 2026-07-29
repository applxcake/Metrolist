/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import com.metrolist.shared.state.NavigationState

@Composable
fun PageTransition(
    pageKey: String,
    content: @Composable (String) -> Unit,
) {
    AnimatedContent(
        targetState = pageKey,
        transitionSpec = {
            val isBack = NavigationState.lastDirection == NavigationState.NavDirection.BACK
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
        label = "pageTransition",
    ) { key ->
        content(key)
    }
}
