package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import kotlin.uuid.Uuid

/** Measured before the button opens a window, so dialog coordinates never replace the source. */
internal data class NavigationPopupOrigin(
    val source: NavigationPopupSource,
    val windowBounds: Rect,
    val screenBounds: Rect,
    val shape: Shape,
)

internal class NavigationPopupSource {
    val token = Uuid.random().toString()
    var coordinates: LayoutCoordinates? = null
    var active by mutableStateOf(false)
}

/** The root clears the previous offer before a child identifies the control receiving this input. */
internal fun Modifier.resetPopupSource(state: NavigationContainerState?): Modifier =
    onPreviewKeyEvent {
        if (it.type == KeyEventType.KeyDown) state?.pendingPopup = null
        false
    }.pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) state?.pendingPopup = null
            }
        }
    }

@Composable
fun Modifier.navigationPopupSource(shape: Shape = CircleShape): Modifier {
    val state = LocalNavigationContainerState.current ?: return this
    val source = remember { NavigationPopupSource() }
    val enabled = rememberNavigationMotion().enabled

    fun offer() {
        val coordinates = source.coordinates?.takeIf { it.isAttached } ?: return
        val size = coordinates.size.toSize()
        val end = Offset(size.width, size.height)
        val window = Rect(coordinates.localToWindow(Offset.Zero), coordinates.localToWindow(end))
        val screen = Rect(coordinates.localToScreen(Offset.Zero), coordinates.localToScreen(end))
        if (window.isUsable() && screen.isUsable()) state.pendingPopup = NavigationPopupOrigin(source, window, screen, shape)
    }
    val transition = updateTransition(if (source.active) EnterExitState.PostExit else EnterExitState.Visible, label = "popupSource")
    val visibility =
        remember(transition) {
            object : AnimatedVisibilityScope {
                override val transition = transition
            }
        }
    val shared = Modifier.navigationContainerTransform(source.token, shape, visibility)
    return then(shared)
        .onGloballyPositioned { source.coordinates = it }
        .graphicsLayer { alpha = if (source.active && enabled) 0f else 1f }
        .onPreviewKeyEvent {
            if (it.type == KeyEventType.KeyDown && (it.key == Key.Enter || it.key == Key.Spacebar || it.key == Key.DirectionCenter)) offer()
            false
        }.pointerInput(source, state, shape) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press) offer()
                }
            }
        }
}

internal fun Rect.isUsable(): Boolean =
    left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() && width.isFinite() && height.isFinite() && width > 0f &&
        height > 0f

internal data class ContainerBoundsFrame(
    val bounds: Rect,
    val scaleX: Float,
    val scaleY: Float,
    val translation: Offset,
)

internal fun containerBoundsFrame(
    source: Rect,
    target: Rect,
    progress: Float,
): ContainerBoundsFrame? {
    if (!source.isUsable() || !target.isUsable() || !progress.isFinite()) return null
    val bounds = lerp(source, target, progress.coerceIn(0f, 1f))
    return ContainerBoundsFrame(bounds, bounds.width / target.width, bounds.height / target.height, bounds.topLeft - target.topLeft)
}

/** Separate windows cannot draw into the navigation overlay. Their transparent host spans the parent window. */
@Composable
internal fun Modifier.navigationContainerTransform(
    origin: NavigationPopupOrigin?,
    progress: Float,
    separateWindow: Boolean,
    shape: Shape,
): Modifier {
    if (origin == null || !rememberNavigationMotion().enabled) return this
    if (!separateWindow) {
        return navigationContainerTransform(
            origin.source.token,
            PopupContainerShape(origin, shape, progress.coerceIn(0f, 1f), 1f, 1f),
            fadeContent = false,
        )
    }
    var target by remember { mutableStateOf<Rect?>(null) }
    return onPlaced {
        target = Rect(it.localToScreen(Offset.Zero), it.size.toSize()).takeIf(Rect::isUsable)
    }.graphicsLayer {
        val frame = target?.let { containerBoundsFrame(origin.screenBounds, it, progress) }
        scaleX = frame?.scaleX ?: 1f
        scaleY = frame?.scaleY ?: 1f
        translationX = frame?.translation?.x ?: 0f
        translationY = frame?.translation?.y ?: 0f
        clip = frame != null
        if (frame != null) {
            transformOrigin = TransformOrigin(0f, 0f)
            this.shape = PopupContainerShape(origin, shape, progress.coerceIn(0f, 1f), frame.scaleX, frame.scaleY)
        }
    }
}

/** A persistent sheet keeps its drag and back state while sharing bounds with the button that opened it. */
@Composable
fun Modifier.navigationPopupContainer(
    visible: Boolean,
    shape: Shape,
): Modifier {
    val containers = LocalNavigationContainerState.current
    val origin = remember { containers?.takePopupSource() } ?: return this
    SideEffect { origin.source.active = visible }
    DisposableEffect(origin) { onDispose { origin.source.active = false } }
    val transition = updateTransition(if (visible) EnterExitState.Visible else EnterExitState.PostExit, label = "persistentPopup")
    val visibility =
        remember(transition) {
            object : AnimatedVisibilityScope {
                override val transition = transition
            }
        }
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val progress by transition.animateFloat(transitionSpec = { spec }, label = "persistentPopupShape") {
        if (it == EnterExitState.Visible) 1f else 0f
    }
    return navigationContainerTransform(
        origin.source.token,
        PopupContainerShape(origin, shape, progress.coerceIn(0f, 1f), 1f, 1f),
        visibility,
        fadeContent = false,
    ).onPreviewKeyEvent { !visible }
        .pointerInput(visible) {
            if (!visible) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }
}

internal fun containerCornerRadius(
    source: CornerRadius,
    target: CornerRadius,
    progress: Float,
    scaleX: Float,
    scaleY: Float,
): CornerRadius =
    CornerRadius((source.x + (target.x - source.x) * progress) / scaleX, (source.y + (target.y - source.y) * progress) / scaleY)

private class PopupContainerShape(
    val origin: NavigationPopupOrigin,
    val destination: Shape,
    val progress: Float,
    val scaleX: Float,
    val scaleY: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val start = origin.shape.createOutline(origin.screenBounds.size, layoutDirection, density).rounded(origin.screenBounds.size)
        val end = destination.createOutline(size, layoutDirection, density).rounded(size)

        fun corner(
            a: CornerRadius,
            b: CornerRadius,
        ): CornerRadius = containerCornerRadius(a, b, progress, scaleX, scaleY)
        return Outline.Rounded(
            RoundRect(
                Rect(Offset.Zero, size),
                corner(start.topLeftCornerRadius, end.topLeftCornerRadius),
                corner(start.topRightCornerRadius, end.topRightCornerRadius),
                corner(start.bottomRightCornerRadius, end.bottomRightCornerRadius),
                corner(start.bottomLeftCornerRadius, end.bottomLeftCornerRadius),
            ),
        )
    }

    private fun Outline.rounded(size: Size): RoundRect =
        (this as? Outline.Rounded)?.roundRect ?: RoundRect(Rect(Offset.Zero, size), CornerRadius.Zero)
}
