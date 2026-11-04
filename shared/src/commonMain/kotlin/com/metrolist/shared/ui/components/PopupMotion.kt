package com.metrolist.shared.ui.components

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.ui.navigation.rememberNavigationMotion
import androidx.compose.ui.window.Dialog as PlatformDialog

private val LocalPopupTransition = staticCompositionLocalOf<Transition<Boolean>?> { null }

/** Retains a dialog's window while its content fades out, including after an action button closes it. */
@Composable
fun PopupVisibility(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    val transition = updateTransition(state, label = "popupVisibility")
    if (state.currentState || state.targetState) {
        CompositionLocalProvider(LocalPopupTransition provides transition, content = content)
    }
}

/** The transition belongs to the caller, so it also works inside a separate dialog window. */
@Composable
fun Modifier.popupMotion(): Modifier {
    val ownState = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { ownState.targetState = true }
    val ownTransition = updateTransition(ownState, label = "popupEntrance")
    val transition = LocalPopupTransition.current ?: ownTransition
    val enabled = rememberNavigationMotion().enabled
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val alpha by transition.animateFloat(transitionSpec = { effects }, label = "popupAlpha") { if (it) 1f else 0f }
    val scale by transition.animateFloat(transitionSpec = { spatial }, label = "popupScale") {
        if (it || transition.currentState) 1f else 0.8f
    }
    val acceptsInput = transition.targetState
    return graphicsLayer {
        this.alpha = if (enabled) alpha.coerceIn(0f, 1f) else 1f
        scaleX = if (enabled) scale else 1f
        scaleY = if (enabled) scale else 1f
    }.then(if (acceptsInput) Modifier else Modifier.clearAndSetSemantics {})
        .onPreviewKeyEvent { !acceptsInput }
        .pointerInput(acceptsInput) {
            // The closing window stays mounted for its fade and must not accept another action.
            if (!acceptsInput) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }
}

/** Keeps the last payload available until a nullable dialog has finished closing. */
@Composable
fun <T : Any> PopupContent(
    value: T?,
    content: @Composable (T) -> Unit,
) {
    var retained by remember { mutableStateOf(value) }
    if (value != null) retained = value
    PopupVisibility(value != null) { retained?.let { content(it) } }
}

@Composable
fun Dialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    PlatformDialog(onDismissRequest, properties) {
        CompositionLocalProvider(LocalDensity provides density) {
            Box(Modifier.popupMotion()) { content() }
        }
    }
}
