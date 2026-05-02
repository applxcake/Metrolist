/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.Remove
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import com.metrolist.desktop.state.AppState


@Composable
fun WindowControls(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Surface(
            modifier = Modifier.size(46.dp, 48.dp),
            color = Color.Transparent,
            shape = RoundedCornerShape(0.dp),
            onClick = onMinimize
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.Remove,
                    "Minimize",
                    modifier = Modifier.size(18.dp),
                    tint = colorScheme.onSurface
                )
            }
        }
        Surface(
            modifier = Modifier.size(46.dp, 48.dp),
            color = Color.Transparent,
            onClick = onMaximize
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    if (AppState.isMaximized) Icons.Outlined.FilterNone else Icons.Outlined.CropSquare,
                    if (AppState.isMaximized) "Restore" else "Maximize",
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurface
                )
            }
        }
        Surface(
            modifier = Modifier.size(46.dp, 48.dp),
            color = Color.Transparent,
            onClick = onClose
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.Close,
                    "Close",
                    modifier = Modifier.size(20.dp),
                    tint = colorScheme.onSurface
                )
            }
        }
    }
}


@Composable
fun FloatingWindowControls(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PersistentPlayerToggle(colorScheme = colorScheme)
        LyricsDrawerToggle(colorScheme = colorScheme)

        Surface(
            modifier = Modifier.size(28.dp),
            shape = CircleShape,
            color = colorScheme.surfaceContainerHigh,
            onClick = onMinimize
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Remove, "Minimize", modifier = Modifier.size(14.dp), tint = colorScheme.onSurface)
            }
        }
        Surface(
            modifier = Modifier.size(28.dp),
            shape = CircleShape,
            color = colorScheme.surfaceContainerHigh,
            onClick = onMaximize
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    if (AppState.isMaximized) Icons.Outlined.FilterNone else Icons.Outlined.CropSquare,
                    if (AppState.isMaximized) "Restore" else "Maximize",
                    modifier = Modifier.size(12.dp),
                    tint = colorScheme.onSurface
                )
            }
        }
        Surface(
            modifier = Modifier.size(28.dp),
            shape = CircleShape,
            color = colorScheme.surfaceContainerHigh,
            onClick = onClose
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Close, "Close", modifier = Modifier.size(14.dp), tint = colorScheme.onSurface)
            }
        }
    }
}


@Composable
fun FloatingSidebarControls(
    onToggleSidebar: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    isSidebarExpanded: Boolean = false
) {
    Row(
        modifier = modifier.padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.size(28.dp),
            shape = CircleShape,
            color = colorScheme.surfaceContainerHigh,
            onClick = onToggleSidebar
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Menu,
                    "Toggle sidebar",
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurface
                )
            }
        }
        if (isSidebarExpanded) {
            Surface(
                modifier = Modifier.size(28.dp),
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh,
                onClick = {
                    AppState.isEditingSidebar = !AppState.isEditingSidebar
                }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Edit,
                        "Edit sidebar",
                        modifier = Modifier.size(16.dp),
                        tint = colorScheme.onSurface
                    )
                }
            }
        }
    }
}


@Composable
fun OverlayWindowControls(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .padding(16.dp)
            .background(
                Color.Black.copy(alpha = 0.3f),
                RoundedCornerShape(20.dp)
            )
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(32.dp),
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.15f),
            onClick = onMinimize
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.Remove,
                    "Minimize",
                    modifier = Modifier.size(16.dp),
                    tint = Color.White.copy(alpha = 0.9f)
                )
            }
        }
        Surface(
            modifier = Modifier.size(32.dp),
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.15f),
            onClick = onMaximize
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    if (AppState.isMaximized) Icons.Outlined.FilterNone else Icons.Outlined.CropSquare,
                    if (AppState.isMaximized) "Restore" else "Maximize",
                    modifier = Modifier.size(14.dp),
                    tint = Color.White.copy(alpha = 0.9f)
                )
            }
        }
        Surface(
            modifier = Modifier.size(32.dp),
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.15f),
            onClick = onClose
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.Close,
                    "Close",
                    modifier = Modifier.size(16.dp),
                    tint = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}


@Composable
fun FloatingAccountPanel(
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showToken by remember { mutableStateOf(false) }
    var showAuthDialog by remember { mutableStateOf(false) }

    Popup(
        alignment = Alignment.BottomStart,
        offset = IntOffset(x = 280, y = -80),
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = false)
    ) {
        
        com.metrolist.desktop.ui.layouts.FullAccountMenuPanel(
            colorScheme = colorScheme,
            onDismiss = onDismiss
        )
    }
}