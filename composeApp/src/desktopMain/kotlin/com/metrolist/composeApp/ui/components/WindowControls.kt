/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)

package com.metrolist.composeApp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Menu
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import com.metrolist.composeApp.state.LibraryState
import com.metrolist.shared.settings.Settings

enum class OperatingSystem {
    WINDOWS,
    MACOS,
    LINUX,
}

fun getEffectiveOS(): OperatingSystem {
    if (Settings.shared.macosWindowButtons) return OperatingSystem.MACOS
    val osName = System.getProperty("os.name").lowercase()
    return when {
        osName.contains("win") -> OperatingSystem.WINDOWS
        osName.contains("mac") || osName.contains("darwin") -> OperatingSystem.MACOS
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
    Row(
        modifier = modifier
            .height(48.dp)
            .padding(start = 12.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Close button (red) - left
        var closeHovered by remember { mutableStateOf(false) }
        Surface(
            modifier = Modifier
                .size(16.dp)
                .onPointerEvent(PointerEventType.Enter) { closeHovered = true }
                .onPointerEvent(PointerEventType.Exit) { closeHovered = false },
            color = Color(0xFFfc615d),
            shape = CircleShape,
            onClick = onClose,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (closeHovered) {
                    Icon(
                        Icons.Default.Close,
                        null,
                        modifier = Modifier.size(10.dp),
                        tint = Color(0xFFA20008),
                    )
                }
            }
        }
        // Minimize button (yellow) - middle
        Spacer(modifier = Modifier.width(12.dp))
        var minimizeHovered by remember { mutableStateOf(false) }
        Surface(
            modifier = Modifier
                .size(16.dp)
                .onPointerEvent(PointerEventType.Enter) { minimizeHovered = true }
                .onPointerEvent(PointerEventType.Exit) { minimizeHovered = false },
            color = Color(0xFFfdbc40),
            shape = CircleShape,
            onClick = onMinimize,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (minimizeHovered) {
                    Icon(
                        Icons.Default.HorizontalRule,
                        null,
                        modifier = Modifier.size(10.dp),
                        tint = Color(0xFFB3711A),
                    )
                }
            }
        }
        // Maximize button (green) - right
        Spacer(modifier = Modifier.width(12.dp))
        var maximizeHovered by remember { mutableStateOf(false) }
        Surface(
            modifier = Modifier
                .size(16.dp)
                .onPointerEvent(PointerEventType.Enter) { maximizeHovered = true }
                .onPointerEvent(PointerEventType.Exit) { maximizeHovered = false },
            color = Color(0xFF34c749),
            shape = CircleShape,
            onClick = onMaximize,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (maximizeHovered) {
                    Icon(
                        Icons.Default.CropSquare,
                        null,
                        modifier = Modifier.size(10.dp),
                        tint = Color(0xFF026A15),
                    )
                }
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
            modifier = Modifier.size(28.dp),
            shape = CircleShape,
            color = colorScheme.surfaceContainerHigh,
            onClick = onToggleSidebar,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Menu,
                    "Toggle sidebar",
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurface,
                )
            }
        }
        if (isSidebarExpanded) {
            Surface(
                modifier = Modifier.size(28.dp),
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh,
                onClick = {
                    LibraryState.isEditingSidebar = !LibraryState.isEditingSidebar
                },
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Edit,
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
    var showToken by remember { mutableStateOf(false) }
    var showAuthDialog by remember { mutableStateOf(false) }

    Popup(
        alignment = Alignment.BottomStart,
        offset = IntOffset(x = 280, y = -80),
        onDismissRequest = onDismiss,
        properties =
            androidx.compose.ui.window
                .PopupProperties(focusable = false),
    ) {
        com.metrolist.composeApp.ui.layouts.AccountMenu(
            colorScheme = colorScheme,
            onDismiss = onDismiss,
        )
    }
}
