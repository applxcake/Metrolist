@file:OptIn(ExperimentalMaterial3Api::class)
package com.metrolist.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.unit.IntOffset
import com.metrolist.desktop.state.AppState

/**
 * Standard Windows-style controls for title bar
 * Extracted from Main.kt to reduce file size and improve reusability
 */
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

/**
 * Floating circular window controls for layouts without title bar
 */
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

/**
 * Floating sidebar controls for layouts without title bar
 */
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
                Icon(Icons.Default.Menu, "Toggle sidebar", modifier = Modifier.size(16.dp), tint = colorScheme.onSurface)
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

/**
 * Overlay window controls that appear in fullscreen/expanded mode
 * Semi-transparent buttons positioned at top-right corner
 */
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

/**
 * Floating account panel popup
 * Extracted from Main.kt for better organization
 */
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
        // Use the FullAccountMenuPanel component that already exists
        com.metrolist.desktop.ui.layouts.FullAccountMenuPanel(
            colorScheme = colorScheme,
            onDismiss = onDismiss
        )
    }
}