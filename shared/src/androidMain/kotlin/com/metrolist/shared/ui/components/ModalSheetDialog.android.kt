package com.metrolist.shared.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal actual fun ModalSheetDialog(
    onDismissRequest: () -> Unit,
    properties: ModalBottomSheetProperties,
    contentColor: Color,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                securePolicy = properties.securePolicy,
                dismissOnBackPress = properties.shouldDismissOnBackPress,
                dismissOnClickOutside = properties.shouldDismissOnClickOutside,
            ),
    ) {
        val view = LocalView.current
        SideEffect {
            // The shared sheet draws its own scrim, including behind the system bars.
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.setDimAmount(0f)
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = contentColor.luminance() < 0.5f
                isAppearanceLightNavigationBars = contentColor.luminance() < 0.5f
            }
        }
        content()
    }
}
