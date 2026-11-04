package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.createChildTransition
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.metrolist.shared.ui.navigation.LocalNavVisibilityScope
import com.metrolist.shared.ui.navigation.LocalNavigationContainerState
import com.metrolist.shared.ui.navigation.NavigationPopupOrigin
import com.metrolist.shared.ui.navigation.navigationContainerTransform
import com.metrolist.shared.ui.navigation.rememberNavigationMotion
import com.metrolist.shared.ui.navigation.resetPopupSource
import androidx.compose.ui.window.Dialog as PlatformDialog
import androidx.compose.ui.window.Popup as PlatformPopup

private data class PopupSession(
    val transition: Transition<Boolean>,
    val origin: NavigationPopupOrigin?,
)

private val LocalPopupSession = staticCompositionLocalOf<PopupSession?> { null }

@Composable
internal fun rememberPopupOrigin(): NavigationPopupOrigin? {
    val containers = LocalNavigationContainerState.current
    val origin = remember { containers?.takePopupSource() }
    DisposableEffect(origin) {
        origin?.source?.active = true
        onDispose { origin?.source?.active = false }
    }
    return origin
}

/** Retains the window, source bounds and input barrier until the closing transform finishes. */
@Composable
fun PopupVisibility(
    visible: Boolean,
    onHidden: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    val transition = updateTransition(state, label = "popupVisibility")
    var requested by remember { mutableStateOf(false) }
    LaunchedEffect(visible, state.isIdle, state.currentState) {
        if (visible) requested = true
        if (requested && !visible && state.isIdle && !state.currentState) onHidden?.invoke()
    }
    if (state.currentState || state.targetState) {
        val origin = rememberPopupOrigin()
        val visibilityTransition =
            transition.createChildTransition(label = "popupContainerVisibility") {
                if (it) EnterExitState.Visible else EnterExitState.PostExit
            }
        val visibility =
            remember(visibilityTransition) {
                object : AnimatedVisibilityScope {
                    override val transition = visibilityTransition
                }
            }
        CompositionLocalProvider(
            LocalPopupSession provides PopupSession(transition, origin),
            LocalNavVisibilityScope provides visibility,
            content = content,
        )
    }
}

@Composable
fun Modifier.popupMotion(
    shape: Shape = MaterialTheme.shapes.extraLarge,
    separateWindow: Boolean = true,
    boundsProgress: Float? = null,
    interactive: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
): Modifier {
    val session = LocalPopupSession.current
    val transition =
        session?.transition ?: run {
            val state = remember { MutableTransitionState(false) }
            LaunchedEffect(Unit) { state.targetState = true }
            updateTransition(state, label = "popupEntrance")
        }
    val origin = if (session != null) session.origin else rememberPopupOrigin()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val alpha by transition.animateFloat(transitionSpec = { effects }, label = "popupAlpha") { if (it) 1f else 0f }
    val progress by transition.animateFloat(transitionSpec = { spatial }, label = "popupBounds") { if (it) 1f else 0f }
    val acceptsInput = transition.targetState && interactive
    val transform = origin != null && rememberNavigationMotion().enabled
    return navigationContainerTransform(origin, boundsProgress?.let { minOf(it, progress) } ?: progress, separateWindow, shape)
        .drawBehind { if (transform) drawOutline(shape.createOutline(size, layoutDirection, this), containerColor) }
        .graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) }
        .then(if (acceptsInput) Modifier else Modifier.clearAndSetSemantics {})
        .onPreviewKeyEvent { !acceptsInput }
        .pointerInput(acceptsInput) {
            if (!acceptsInput) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }
}

@Composable
internal fun PopupSourceProvider(content: @Composable (Boolean) -> Unit) {
    val parent = LocalPopupSession.current
    if (parent != null) {
        content(parent.origin != null)
    } else {
        val state = remember { MutableTransitionState(false) }
        LaunchedEffect(Unit) { state.targetState = true }
        val transition = updateTransition(state, label = "sheetContainer")
        val origin = rememberPopupOrigin()
        CompositionLocalProvider(LocalPopupSession provides PopupSession(transition, origin)) { content(origin != null) }
    }
}

/** Reserves transparent space for the whole path between a button and a separate window's container. */
@Composable
internal fun Modifier.popupWindowBounds(
    windowSize: IntSize,
    onDismissRequest: () -> Unit,
    dismissOnClickOutside: Boolean = true,
    positionProvider: PopupPositionProvider? = null,
): Modifier {
    val origin = LocalPopupSession.current?.origin ?: return this
    var contentBounds by remember { mutableStateOf(Rect.Zero) }
    return resetPopupSource(LocalNavigationContainerState.current)
        .pointerInput(dismissOnClickOutside, onDismissRequest) {
            detectTapGestures { position ->
                if (dismissOnClickOutside && !contentBounds.contains(position)) onDismissRequest()
            }
        }.layout { measurable, constraints ->
            val width = constraints.constrainWidth(windowSize.width)
            val height = constraints.constrainHeight(windowSize.height)
            val child = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = width, maxHeight = height))
            val offset =
                positionProvider?.calculatePosition(
                    origin.windowBounds.roundToIntRect(),
                    IntSize(width, height),
                    layoutDirection,
                    IntSize(child.width, child.height),
                ) ?: IntOffset((width - child.width) / 2, (height - child.height) / 2)
            contentBounds = Rect(offset.toOffset(), IntSize(child.width, child.height).toSize())
            layout(width, height) { child.place(offset) }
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
internal fun popupDialogProperties(properties: DialogProperties): DialogProperties =
    if (LocalPopupSession.current?.origin != null) {
        DialogProperties(properties.dismissOnBackPress, properties.dismissOnClickOutside, usePlatformDefaultWidth = false)
    } else {
        properties
    }

@Composable
fun Dialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val windowSize = LocalWindowInfo.current.containerSize
    PlatformDialog(onDismissRequest, popupDialogProperties(properties)) {
        CompositionLocalProvider(LocalDensity provides density) {
            Box(Modifier.popupWindowBounds(windowSize, onDismissRequest, properties.dismissOnClickOutside).popupMotion()) { content() }
        }
    }
}

@Composable
internal fun Popup(
    popupPositionProvider: PopupPositionProvider,
    onDismissRequest: () -> Unit,
    properties: PopupProperties = PopupProperties(focusable = true),
    content: @Composable () -> Unit,
) {
    val windowSize = LocalWindowInfo.current.containerSize
    val sourced = LocalPopupSession.current?.origin != null
    val position =
        if (sourced) {
            remember {
                object : PopupPositionProvider {
                    override fun calculatePosition(
                        anchorBounds: IntRect,
                        windowSize: IntSize,
                        layoutDirection: LayoutDirection,
                        popupContentSize: IntSize,
                    ) = IntOffset.Zero
                }
            }
        } else {
            popupPositionProvider
        }
    PlatformPopup(position, onDismissRequest, properties = properties) {
        Box(Modifier.popupWindowBounds(windowSize, onDismissRequest, properties.dismissOnClickOutside, popupPositionProvider)) { content() }
    }
}
