package com.metrolist.android.ui.menu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.shared.ui.menu.LocalContextMenuAnchor
import com.metrolist.shared.ui.menu.MediaContextMenu
import com.metrolist.shared.ui.menu.MediaMenuModel
import com.metrolist.shared.ui.navigation.LocalUseDesktopUi
import com.metrolist.shared.ui.theme.ComponentShapes
import com.metrolist.shared.ui.components.rememberModalSheetState as rememberBottomSheetState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MediaMenuBottomSheet(
    onDismissRequest: () -> Unit,
    scrollContent: Boolean = true,
    model: MediaMenuModel? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalUseDesktopUi.current && model != null) {
        MediaContextMenu(model = model, expanded = true, offset = LocalContextMenuAnchor.current.offset, onDismiss = onDismissRequest)
        return
    }
    val sheetState = rememberBottomSheetState(SheetValue.Hidden)
    val bottomPadding = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = ComponentShapes.BottomSheetShape,
    ) {
        if (!scrollContent) {
            content()
            return@AdaptiveModalBottomSheet
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = bottomPadding),
            content = content,
        )
    }
}
