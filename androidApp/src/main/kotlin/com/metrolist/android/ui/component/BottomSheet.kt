/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.NavigationBarAnimationSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.pow

private class BottomSheetClipShape(
    private val progress: Float,
    private val cornerRadius: Float,
    private val collapsedHeaderHeightPx: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val p = progress.coerceIn(0f, 1f)
        val visibleHeight =
            if (p <= 0f) {
                collapsedHeaderHeightPx
            } else {
                collapsedHeaderHeightPx + (size.height - collapsedHeaderHeightPx) * p
            }
        val rect = Rect(0f, 0f, size.width, visibleHeight.coerceIn(0f, size.height))
        return if (cornerRadius > 0f) {
            Outline.Rounded(
                RoundRect(
                    rect = rect,
                    topLeft = CornerRadius(cornerRadius),
                    topRight = CornerRadius(cornerRadius),
                ),
            )
        } else {
            Outline.Rectangle(rect)
        }
    }
}

/**
 * Bottom Sheet
 * Modified from [ViMusic](https://github.com/vfsfitvnm/ViMusic)
 */
@Composable
fun BottomSheet(
    state: BottomSheetState,
    modifier: Modifier = Modifier,
    collapsedHeaderHeight: Dp = state.collapsedBound,
    background: @Composable (BoxScope.() -> Unit) = { },
    prepareDismissal: (() -> (() -> Unit))? = null,
    collapsedContentAlpha: (Float) -> Float = { progress -> 1f - (progress * 4).coerceAtMost(1f) },
    contentAlpha: (Float) -> Float = { progress -> ((progress - 0.15f) * 4).coerceIn(0f, 1f) },
    isCollapsedContentClickable: Boolean = true,
    collapsedContent: @Composable BoxScope.() -> Unit,
    isExpandable: Boolean = true,
    isDraggableWhenCollapsed: Boolean = true,
    preserveContentWhenCollapsed: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val mandatoryGestureBottom = WindowInsets.mandatorySystemGestures.getBottom(density)
    val currentPrepareDismissal by rememberUpdatedState(prepareDismissal)

    val isOpening by remember(state) { derivedStateOf { state.progress > 0f } }
    val handlesBack by remember(state) { derivedStateOf { state.progress > 0.2f && !state.isDismissed } }
    // Resizing for the IME can briefly give a collapsed sheet positive progress.
    LaunchedEffect(state.isExpanded) {
        if (state.isExpanded) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    val dragGestureModifier =
        if (isExpandable) {
            Modifier.pointerInput(state, mandatoryGestureBottom, collapsedHeaderHeight) {
                val velocityTracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val headerHeightPx = with(density) { collapsedHeaderHeight.toPx() }
                    if (state.isCollapsed && down.position.y > headerHeightPx) return@awaitEachGesture
                    val translationY = with(density) { (state.expandedBound - state.value).toPx().coerceAtLeast(0f) }
                    val dragAccepted = down.position.y + translationY < size.height - mandatoryGestureBottom
                    if (!dragAccepted) return@awaitEachGesture

                    val onDismiss = currentPrepareDismissal?.invoke()
                    val dragStartValue = state.value
                    velocityTracker.resetTracking()
                    val drag =
                        awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            velocityTracker.addPointerInputChange(change)
                            change.consume()
                            state.dispatchRawDelta(overSlop)
                        } ?: return@awaitEachGesture
                    val completed =
                        verticalDrag(drag.id) { change ->
                            velocityTracker.addPointerInputChange(change)
                            state.dispatchRawDelta(change.positionChange().y)
                            change.consume()
                        }
                    if (completed) {
                        val velocity = -velocityTracker.calculateVelocity().y
                        velocityTracker.resetTracking()
                        state.performFling(velocity, onDismiss)
                    } else {
                        velocityTracker.resetTracking()
                        state.snapTo(dragStartValue)
                    }
                }
            }
        } else {
            Modifier
        }

    Box(
        modifier =
            modifier
                .graphicsLayer {
                    // background fades during about 10%-61% progress
                    alpha = (1.4f * (state.progress.coerceAtLeast(0.1f) - 0.1f).pow(0.5f)).coerceIn(0f, 1f)
                }.fillMaxSize(),
        content = background,
    )
    Box(
        modifier =
            modifier
                .fillMaxSize()
                // Use graphicsLayer for offset and clipping to ensure hardware acceleration and 120Hz support
                .graphicsLayer {
                    val y =
                        (state.expandedBound - state.value)
                            .toPx()
                            .coerceAtLeast(0f)
                    translationY = y
                    val cornerRadius = 16.dp.toPx() * (1f - state.progress.coerceIn(0f, 1f))
                    shape =
                        BottomSheetClipShape(
                            progress = state.progress,
                            cornerRadius = cornerRadius,
                            collapsedHeaderHeightPx = collapsedHeaderHeight.toPx(),
                        )
                    clip = true
                }.then(if (state.isCollapsed && !isDraggableWhenCollapsed) Modifier else dragGestureModifier),
    ) {
        if (handlesBack) {
            BackHandler(onBack = state::collapseSoft)
        }

        // main content
        // When preserveContentWhenCollapsed is true, always compose the content
        // to preserve remember state across collapse/expand cycles (e.g., for
        // animated covers that need to keep ExoPlayer instances alive).
        // Do not mount expanded content while sliding between dismissed and collapsed.
        if (!state.isDismissed && (preserveContentWhenCollapsed || (isOpening && !state.isCollapsed))) {
            Box(
                modifier =
                    Modifier
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            if (state.isCollapsed) {
                                layout(0, 0) { }
                            } else {
                                layout(placeable.width, placeable.height) {
                                    placeable.placeRelative(0, 0)
                                }
                            }
                        }.fillMaxSize()
                        .focusProperties { canFocus = state.isExpanded }
                        .graphicsLayer {
                            alpha = contentAlpha(state.progress).coerceIn(0f, 1f)
                        },
                content = content,
            )
        }

        if (!state.isExpanded && !state.isDismissed) {
            val collapsedModifier =
                Modifier
                    .focusProperties { canFocus = false }
                    .graphicsLayer {
                        alpha = collapsedContentAlpha(state.progress).coerceIn(0f, 1f)
                    }.then(
                        if (isCollapsedContentClickable) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { if (isExpandable) state.expandSoft() },
                            )
                        } else {
                            Modifier
                        },
                    ).fillMaxWidth()
                    .height(collapsedHeaderHeight)

            Box(
                modifier = collapsedModifier,
                content = collapsedContent,
            )
        }
    }
}

@Stable
class BottomSheetState(
    draggableState: DraggableState,
    private val coroutineScope: CoroutineScope,
    private val animatable: Animatable<Dp, AnimationVector1D>,
    private val onAnchorChanged: (Int) -> Unit,
    val collapsedBound: Dp,
) : DraggableState by draggableState {
    val dismissedBound: Dp
        get() = animatable.lowerBound ?: 0.dp

    val expandedBound: Dp
        get() = animatable.upperBound ?: collapsedBound

    val value by animatable.asState()

    val isDismissed by derivedStateOf {
        animatable.lowerBound?.let { abs(value.value - it.value) < 0.5f } ?: false
    }

    val isCollapsed by derivedStateOf {
        abs(value.value - collapsedBound.value) < 0.5f
    }

    val isExpanded by derivedStateOf {
        animatable.upperBound?.let { abs(value.value - it.value) < 0.5f } ?: false
    }

    val progress by derivedStateOf {
        val upper = animatable.upperBound
        if (upper != null) {
            1f - (upper - animatable.value) / (upper - collapsedBound)
        } else {
            0f
        }
    }

    fun collapse(animationSpec: AnimationSpec<Dp>) {
        onAnchorChanged(COLLAPSED_ANCHOR)
        coroutineScope.launch {
            animatable.animateTo(collapsedBound, animationSpec)
        }
    }

    fun expand(animationSpec: AnimationSpec<Dp>) {
        onAnchorChanged(EXPANDED_ANCHOR)
        coroutineScope.launch {
            animatable.upperBound?.let { animatable.animateTo(it, animationSpec) }
        }
    }

    private fun collapse() {
        collapse(SpringSpec())
    }

    private fun expand() {
        expand(SpringSpec())
    }

    fun collapseSoft() {
        collapse(spring(stiffness = Spring.StiffnessMediumLow))
    }

    suspend fun collapseAndWait() {
        onAnchorChanged(COLLAPSED_ANCHOR)
        animatable.animateTo(collapsedBound, spring(stiffness = Spring.StiffnessMediumLow))
    }

    fun expandSoft() {
        expand(spring(stiffness = Spring.StiffnessMediumLow))
    }

    fun dismiss(onComplete: (() -> Unit)? = null) {
        onAnchorChanged(DISMISSED_ANCHOR)
        coroutineScope.launch {
            animatable.lowerBound?.let {
                animatable.animateTo(it)
                onComplete?.invoke()
            }
        }
    }

    suspend fun dismissAndWait() {
        onAnchorChanged(DISMISSED_ANCHOR)
        animatable.lowerBound?.let { animatable.animateTo(it) }
    }

    fun snapTo(value: Dp) {
        coroutineScope.launch {
            animatable.snapTo(value)
        }
    }

    fun performFling(
        velocity: Float,
        onDismiss: (() -> Unit)?,
    ) {
        if (velocity > 250) {
            expand()
        } else if (velocity < -250) {
            if (value < collapsedBound && onDismiss != null) {
                dismiss(onDismiss)
            } else {
                collapse()
            }
        } else {
            val dismissThreshold = dismissedBound + (collapsedBound - dismissedBound) / 2
            val expandThreshold = collapsedBound + (expandedBound - collapsedBound) / 2

            when {
                value < dismissThreshold -> {
                    if (onDismiss != null) {
                        dismiss(onDismiss)
                    } else {
                        collapse()
                    }
                }

                value < expandThreshold -> {
                    collapse()
                }

                else -> {
                    expand()
                }
            }
        }
    }

    val preUpPostDownNestedScrollConnection: NestedScrollConnection =
        object : NestedScrollConnection {
            var isTopReached = false

            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (isExpanded && available.y < 0) {
                    isTopReached = false
                }

                return if (!isExpanded && available.y < 0 && source == NestedScrollSource.UserInput) {
                    dispatchRawDelta(available.y)
                    available
                } else if (isTopReached && available.y < 0 && source == NestedScrollSource.UserInput) {
                    dispatchRawDelta(available.y)
                    available
                } else {
                    Offset.Zero
                }
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!isTopReached) {
                    isTopReached = consumed.y == 0f && available.y > 0
                }

                return if (isTopReached && source == NestedScrollSource.UserInput) {
                    dispatchRawDelta(available.y)
                    available
                } else {
                    Offset.Zero
                }
            }

            override suspend fun onPreFling(available: Velocity): Velocity =
                if (isTopReached || (!isExpanded && !isCollapsed)) {
                    val velocity = -available.y
                    performFling(velocity, null)

                    available
                } else {
                    Velocity.Zero
                }

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity {
                isTopReached = false
                if (!isExpanded && !isCollapsed) {
                    performFling(-available.y, null)
                }
                return Velocity.Zero
            }
        }
}

const val EXPANDED_ANCHOR = 2
const val COLLAPSED_ANCHOR = 1
const val DISMISSED_ANCHOR = 0

@Composable
fun rememberBottomSheetState(
    dismissedBound: Dp,
    expandedBound: Dp,
    collapsedBound: Dp = dismissedBound,
    initialAnchor: Int = DISMISSED_ANCHOR,
): BottomSheetState {
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    var previousAnchor by rememberSaveable {
        mutableIntStateOf(initialAnchor)
    }
    val animatable =
        remember {
            Animatable(0.dp, Dp.VectorConverter)
        }

    return remember(dismissedBound, expandedBound, collapsedBound, coroutineScope) {
        val initialValue =
            when (previousAnchor) {
                EXPANDED_ANCHOR -> expandedBound
                COLLAPSED_ANCHOR -> collapsedBound
                DISMISSED_ANCHOR -> dismissedBound
                else -> error("Unknown BottomSheet anchor")
            }

        animatable.updateBounds(dismissedBound.coerceAtMost(expandedBound), expandedBound)
        coroutineScope.launch {
            animatable.animateTo(initialValue, NavigationBarAnimationSpec)
        }

        BottomSheetState(
            draggableState =
                DraggableState { delta ->
                    coroutineScope.launch {
                        animatable.snapTo(animatable.value - with(density) { delta.toDp() })
                    }
                },
            onAnchorChanged = { previousAnchor = it },
            coroutineScope = coroutineScope,
            animatable = animatable,
            collapsedBound = collapsedBound,
        )
    }
}
