package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.navigation.acceptsInput
import com.metrolist.shared.ui.navigation.blockInput
import com.metrolist.shared.ui.navigation.navigationContainerTransform
import com.metrolist.shared.ui.navigation.rememberNavigationMotion

internal class AccountMenuDismissal {
    var visible by mutableStateOf(true)
        private set
    private var action: (() -> Unit)? = null

    fun dismiss(afterDismiss: () -> Unit = {}) {
        if (visible) {
            action = afterDismiss
            visible = false
        }
    }

    fun finish(onDismiss: () -> Unit) {
        val pending = action
        action = null
        onDismiss()
        pending?.invoke()
    }
}

internal fun accountMenuContentAlpha(progress: Float): Float = ((progress - 0.5f) * 2f).coerceIn(0f, 1f)

@Composable
internal fun AccountMenuContainer(
    modifier: Modifier,
    shape: Shape,
    color: Color,
    content: @Composable () -> Unit,
) {
    val transition = checkNotNull(LocalPopupSession.current).transition
    val origin = rememberPopupOrigin()
    val transform = origin != null && rememberNavigationMotion().enabled
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val progress by transition.animateFloat(transitionSpec = { spatial }, label = "accountMenuBounds") { if (it) 1f else 0f }
    val alpha by transition.animateFloat(transitionSpec = { effects }, label = "accountMenuAlpha") { if (it) 1f else 0f }
    Box(
        modifier
            .navigationContainerTransform(origin, progress, separateWindow = true, shape = shape)
            .graphicsLayer { this.alpha = if (transform) 1f else alpha.coerceIn(0f, 1f) }
            .then(if (transform) Modifier else Modifier.shadow(6.dp, shape))
            .background(color)
            .semantics { isTraversalGroup = true }
            .pointerInput(Unit) { detectTapGestures {} }
            .blockInput(!transition.acceptsInput(true)),
    ) {
        val source = origin?.source?.content
        if (transform && source != null) {
            Canvas(Modifier.matchParentSize().graphicsLayer { this.alpha = accountMenuContentAlpha(1f - progress) }) {
                if (source.size.width > 0 && source.size.height > 0) {
                    withTransform({ scale(size.width / source.size.width, size.height / source.size.height, Offset.Zero) }) {
                        drawLayer(source)
                    }
                }
            }
        }
        Box(Modifier.graphicsLayer { this.alpha = if (transform) accountMenuContentAlpha(progress) else 1f }) {
            CompositionLocalProvider(LocalContentColor provides contentColorFor(color), content = content)
        }
    }
}
