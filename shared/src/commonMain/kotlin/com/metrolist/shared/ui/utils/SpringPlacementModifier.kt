package com.metrolist.shared.ui.utils.modifier

import androidx.compose.animation.core.DeferredTargetAnimation
import androidx.compose.animation.core.ExperimentalAnimatableApi
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ApproachLayoutModifierNode
import androidx.compose.ui.layout.ApproachMeasureScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round

/**
 * A layout modifier node that smoothly animates an item's placement offset using a
 * physics-based spring, driven by Compose's lookahead layout pass.
 *
 * 
 * While the user is manually scrolling (dragging), the animation is skipped (snap)
 * so item placement tracks the finger exactly; once a programmatic re-flow happens
 * again, the spring resumes.
 */
@OptIn(ExperimentalAnimatableApi::class)
class SpringPlacementModifierNode(
    var lookaheadScope: LookaheadScope,
    var itemKey: Any,
    var isManualScrolling: Boolean,
    var stiffness: Float
) : ApproachLayoutModifierNode, Modifier.Node() {
    private var offsetAnimation = DeferredTargetAnimation(IntOffset.VectorConverter)

    private var isFirstFrame = true

    override fun isMeasurementApproachInProgress(lookaheadSize: IntSize): Boolean = false

    override fun Placeable.PlacementScope.isPlacementApproachInProgress(
        lookaheadCoordinates: LayoutCoordinates
    ): Boolean {
        val target = with(lookaheadScope) {
            lookaheadScopeCoordinates.localLookaheadPositionOf(lookaheadCoordinates).round()
        }
        offsetAnimation.updateTarget(
            target,
            coroutineScope,
            if (isFirstFrame || isManualScrolling) snap() else spring(dampingRatio = 0.95f, stiffness = stiffness)
        )
        return !offsetAnimation.isIdle
    }

    override fun ApproachMeasureScope.approachMeasure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            val coordinates = coordinates
            if (coordinates != null) {
                val target = with(lookaheadScope) {
                    lookaheadScopeCoordinates.localLookaheadPositionOf(coordinates).round()
                }

                if (isFirstFrame) {
                    // updateTarget() launches the anim asynchronosly. its return value
                    // hasn't converged to `target` yet even with snap(), so trusting it here
                    // would fly the item in from a bogus near-zero offset. Seed the animation
                    // but place with zero delta insted.
                    offsetAnimation.updateTarget(target, coroutineScope, snap())
                    isFirstFrame = false
                    placeable.place(0, 0)
                } else {
                    val animatedOffset = offsetAnimation.updateTarget(
                        target,
                        coroutineScope,
                        if (isManualScrolling) snap() else spring(dampingRatio = 0.95f, stiffness = stiffness)
                    )

                    val placementOffset = with(lookaheadScope) {
                        lookaheadScopeCoordinates.localPositionOf(coordinates, Offset.Zero).round()
                    }

                    val delta = animatedOffset - placementOffset
                    placeable.place(delta.x, delta.y)
                }
            } else {
                placeable.place(0, 0)
            }
        }
    }

    fun updateState(newScope: LookaheadScope, newKey: Any, newIsManualScrolling: Boolean, newStiffness: Float) {
        lookaheadScope = newScope
        isManualScrolling = newIsManualScrolling
        stiffness = newStiffness
        if (itemKey != newKey) {
            itemKey = newKey
            offsetAnimation = DeferredTargetAnimation(IntOffset.VectorConverter)
            isFirstFrame = true
        }
    }
}

data class SpringPlacementNodeElement(
    val lookaheadScope: LookaheadScope,
    val itemKey: Any,
    val isManualScrolling: Boolean,
    val stiffness: Float
) : ModifierNodeElement<SpringPlacementModifierNode>() {
    override fun create(): SpringPlacementModifierNode =
        SpringPlacementModifierNode(lookaheadScope, itemKey, isManualScrolling, stiffness)

    override fun update(node: SpringPlacementModifierNode) {
        node.updateState(lookaheadScope, itemKey, isManualScrolling, stiffness)
    }
}

/**
 * Animates this item's placement offset with a spring whenever its position changes
 * within [lookaheadScope], instead of jumping instantly. Pair with `LookaheadScope` on
 * an ancestor and a unique, stable [itemKey] per list item (e.g. the item's list key).
 *
 * @param isManualScrolling when true, placement snaps instead of animating — use this
 *   while the user is actively dragging the list so items track the finger exactly.
 * @param stiffness spring stiffness; higher = snappier, lower = softer/slower settle.
 */
fun Modifier.springPlacement(
    lookaheadScope: LookaheadScope,
    itemKey: Any,
    isManualScrolling: Boolean,
    stiffness: Float = 120f
) = this.then(SpringPlacementNodeElement(lookaheadScope, itemKey, isManualScrolling, stiffness))
