@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.window.PopupProperties
import com.metrolist.shared.ui.menu.CursorDropdownMenu
import com.metrolist.shared.ui.navigation.LocalNavigationContainerState
import androidx.compose.material3.DropdownMenu as MaterialDropdownMenu
import androidx.compose.material3.DropdownMenuPopup as MaterialDropdownMenuPopup

internal class PopupMenuTransformState {
    private var wasExpanded = false
    private var transform = false

    fun update(
        expanded: Boolean,
        hasSource: Boolean,
    ): Boolean {
        if (expanded && !wasExpanded) transform = hasSource
        wasExpanded = expanded
        return transform
    }
}

@Composable
private fun useContainerTransform(expanded: Boolean): Boolean {
    val state = remember { PopupMenuTransformState() }
    return state.update(expanded, LocalNavigationContainerState.current?.pendingPopup != null)
}

@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset.Zero,
    properties: PopupProperties = PopupProperties(focusable = true),
    shape: Shape = MenuDefaults.shape,
    containerColor: Color = MenuDefaults.containerColor,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (useContainerTransform(expanded)) {
        CursorDropdownMenu(
            expanded,
            DpOffset.Zero,
            onDismissRequest,
            offset,
            modifier = modifier,
            properties = properties,
            shape = shape,
            containerColor = containerColor,
            content = content,
        )
    } else {
        MaterialDropdownMenu(
            expanded,
            onDismissRequest,
            modifier = modifier,
            offset = offset,
            properties = properties,
            shape = shape,
            containerColor = containerColor,
            content = content,
        )
    }
}

@Composable
fun DropdownMenuPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (useContainerTransform(expanded)) {
        CursorDropdownMenu(expanded, DpOffset.Zero, onDismissRequest, scrollContent = false, content = content)
    } else {
        MaterialDropdownMenuPopup(expanded, onDismissRequest, content = content)
    }
}
