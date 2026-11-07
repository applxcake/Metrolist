package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.launch

private val SheetBackEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal actual fun ModalSheetDialog(
    onDismissRequest: suspend () -> Unit,
    properties: ModalBottomSheetProperties,
    contentColor: Color,
    content: @Composable (backProgress: Float) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val onDismiss = rememberUpdatedState(onDismissRequest)
    Dialog(
        onDismissRequest = { scope.launch { onDismiss.value() } },
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                securePolicy = properties.securePolicy,
                dismissOnBackPress = properties.shouldDismissOnBackPress,
                dismissOnClickOutside = properties.shouldDismissOnClickOutside,
            ),
    ) {
        val back = rememberNavigationEventState(NavigationEventInfo.None)
        val progress = remember { Animatable(0f) }
        var completing by remember { mutableStateOf(false) }
        NavigationBackHandler(
            state = back,
            isBackEnabled = properties.shouldDismissOnBackPress,
            onBackCompleted = {
                if (!completing) {
                    completing = true
                    scope.launch {
                        try {
                            onDismiss.value()
                        } finally {
                            completing = false
                        }
                    }
                }
            },
        )
        val gesture = back.transitionState as? NavigationEventTransitionState.InProgress
        val returnSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        LaunchedEffect(gesture, completing) {
            if (!completing) {
                if (gesture != null) {
                    progress.snapTo(SheetBackEasing.transform(gesture.latestEvent.progress))
                } else {
                    progress.animateTo(0f, returnSpec)
                }
            }
        }
        val view = LocalView.current
        SideEffect {
            // The shared sheet draws its own scrim, including behind the system bars.
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.setDimAmount(0f)
            // Compose owns the sheet slide and scrim fade, including when the window closes.
            window.setWindowAnimations(0)
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = contentColor.luminance() < 0.5f
                isAppearanceLightNavigationBars = contentColor.luminance() < 0.5f
            }
        }
        content(progress.value)
    }
}
