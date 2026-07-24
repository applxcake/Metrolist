/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import com.metrolist.desktop.state.LibraryState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.OsUtil

enum class OperatingSystem {
    WINDOWS,
    MACOS,
    LINUX,
}

fun getEffectiveOS(): OperatingSystem {
    if (Settings.shared.macosWindowButtons) return OperatingSystem.MACOS
    return when {
        OsUtil.isWindows -> OperatingSystem.WINDOWS
        OsUtil.isMac -> OperatingSystem.MACOS
        else -> OperatingSystem.LINUX
    }
}

@Composable
fun WindowControls(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    if (Settings.shared.enableSystemWindowFrame) {
        return
    }
    MacOSWindowControls(
        onClose = onClose,
        onMinimize = onMinimize,
        onMaximize = onMaximize,
        colorScheme = colorScheme,
        modifier = modifier,
    )
}

@Composable
private fun MacOSWindowControls(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    var isGroupHovered by remember { mutableStateOf(false) }

    Row(
        modifier =
            modifier
                .height(48.dp)
                .padding(start = 12.dp)
                .onPointerEvent(PointerEventType.Enter) { isGroupHovered = true }
                .onPointerEvent(PointerEventType.Exit) { isGroupHovered = false },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Close button (red) - left
        val closeInteraction = remember { MutableInteractionSource() }
        val closePressed by closeInteraction.collectIsPressedAsState()
        val showCloseSymbol = isGroupHovered || closePressed

        Box(
            modifier =
                Modifier
                    .size(16.dp)
                    .semantics { contentDescription = "Close window" }
                    .clip(CircleShape)
                    .background(Color(0xFFFF5F56), CircleShape)
                    .clickable(
                        interactionSource = closeInteraction,
                        indication = null,
                        onClick = onClose,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (showCloseSymbol) {
                Icon(
                    MetrolistIcons.Default.Close,
                    null,
                    modifier = Modifier.size(10.dp),
                    tint = Color(0xFF4C0000),
                )
            }
        }

        // Minimize button (yellow) - middle
        val minimizeInteraction = remember { MutableInteractionSource() }
        val minimizePressed by minimizeInteraction.collectIsPressedAsState()
        val showMinimizeSymbol = isGroupHovered || minimizePressed

        Box(
            modifier =
                Modifier
                    .size(16.dp)
                    .semantics { contentDescription = "Minimize window" }
                    .clip(CircleShape)
                    .background(Color(0xFFFFBD2E), CircleShape)
                    .clickable(
                        interactionSource = minimizeInteraction,
                        indication = null,
                        onClick = onMinimize,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (showMinimizeSymbol) {
                Icon(
                    MetrolistIcons.Default.HorizontalRule,
                    null,
                    modifier = Modifier.size(10.dp),
                    tint = Color(0xFF995C00),
                )
            }
        }

        // Maximize button (green) - right
        val maximizeInteraction = remember { MutableInteractionSource() }
        val maximizePressed by maximizeInteraction.collectIsPressedAsState()
        val showMaximizeSymbol = isGroupHovered || maximizePressed

        Box(
            modifier =
                Modifier
                    .size(16.dp)
                    .semantics { contentDescription = "Maximize window" }
                    .clip(CircleShape)
                    .background(Color(0xFF27C93F), CircleShape)
                    .clickable(
                        interactionSource = maximizeInteraction,
                        indication = null,
                        onClick = onMaximize,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (showMaximizeSymbol) {
                Icon(
                    MetrolistIcons.Default.CropSquare,
                    null,
                    modifier = Modifier.size(10.dp),
                    tint = Color(0xFF0D591B),
                )
            }
        }
    }
}

@Composable
fun FloatingSidebarControls(
    onToggleSidebar: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    isSidebarExpanded: Boolean = false,
) {
    Row(
        modifier = modifier.padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = colorScheme.surfaceContainerHigh,
            onClick = onToggleSidebar,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    MetrolistIcons.Default.Menu,
                    "Toggle sidebar",
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurface,
                )
            }
        }
        if (isSidebarExpanded) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh,
                onClick = {
                    LibraryState.isEditingSidebar = !LibraryState.isEditingSidebar
                },
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        MetrolistIcons.Default.Edit,
                        "Edit sidebar",
                        modifier = Modifier.size(16.dp),
                        tint = colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingAccountPanel(
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Popup(
        alignment = Alignment.BottomStart,
        offset = IntOffset(x = 280, y = -80),
        onDismissRequest = onDismiss,
        properties =
            androidx.compose.ui.window
                .PopupProperties(focusable = true),
    ) {
        com.metrolist.desktop.ui.layouts.AccountMenu(
            colorScheme = colorScheme,
            onDismiss = onDismiss,
        )
    }
}
