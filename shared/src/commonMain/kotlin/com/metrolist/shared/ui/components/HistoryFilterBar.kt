@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.playlist_direction_ascending
import com.metrolist.shared.generated.resources.playlist_direction_descending
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.ExpressiveSelectionMenu
import com.metrolist.shared.ui.menu.trackPressPosition
import com.metrolist.shared.ui.theme.MdSpacing
import org.jetbrains.compose.resources.stringResource

data class HistoryFilterBarText(
    val searchLabel: String,
    val sortLabels: Map<HistorySortMode, String>,
    val sortOptions: String,
    val select: String,
    val unselect: String,
    val selectAll: String,
    val deselectAll: String,
    val delete: (Int) -> String,
)

@Composable
fun HistoryFilterBar(
    text: HistoryFilterBarText,
    query: String,
    onQueryChange: (String) -> Unit,
    sort: HistorySortMode,
    onSortChange: (HistorySortMode) -> Unit,
    sortDirection: SortDirection,
    onSortDirectionChange: (SortDirection) -> Unit,
    isSelectMode: Boolean,
    onSelectModeChange: (Boolean) -> Unit,
    selectedCount: Int,
    selectAllEnabled: Boolean,
    allDisplayedSelected: Boolean,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    showSearch: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var sortExpanded by remember { mutableStateOf(false) }
    var sortMenuOffset by remember { mutableStateOf(IntOffset.Zero) }
    val textFieldState = rememberTextFieldState(initialText = query)
    val latestQuery by rememberUpdatedState(query)
    val latestOnQueryChange by rememberUpdatedState(onQueryChange)

    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) {
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { text ->
                if (text != latestQuery) {
                    latestOnQueryChange(text)
                }
            }
    }

    val searchBarColors =
        SearchBarDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
    ) {
        if (showSearch) {
            SearchBar(
                inputField = {
                    SearchBarDefaults.InputField(
                        state = textFieldState,
                        onSearch = {},
                        expanded = true,
                        onExpandedChange = {},
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(text.searchLabel) },
                        leadingIcon = {
                            Icon(
                                imageVector = MetrolistIcons.Default.Search,
                                contentDescription = null,
                            )
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(
                                        imageVector = MetrolistIcons.Default.Clear,
                                        contentDescription = null,
                                    )
                                }
                            }
                        },
                        colors = searchBarColors.inputFieldColors,
                    )
                },
                expanded = false,
                onExpandedChange = {},
                modifier = Modifier.fillMaxWidth(),
                colors = searchBarColors,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                windowInsets = WindowInsets(0),
                content = {},
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.trackPressPosition { sortMenuOffset = it.round() }) {
                SplitButtonLayout(
                    leadingButton = {
                        SplitButtonDefaults.TonalLeadingButton(
                            onClick = { sortExpanded = true },
                        ) {
                            Text(
                                text = text.sortLabels.getValue(sort),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    trailingButton = {
                        SplitButtonDefaults.TrailingButton(
                            colors = ButtonDefaults.filledTonalButtonColors(),
                            elevation = ButtonDefaults.filledTonalButtonElevation(),
                            onClick = {
                                onSortDirectionChange(
                                    if (sortDirection ==
                                        SortDirection.ASCENDING
                                    ) {
                                        SortDirection.DESCENDING
                                    } else {
                                        SortDirection.ASCENDING
                                    },
                                )
                            },
                            modifier =
                                Modifier.clip(
                                    RoundedCornerShape(
                                        topStart = 4.dp,
                                        bottomStart = 4.dp,
                                        topEnd = 24.dp,
                                        bottomEnd = 24.dp,
                                    ),
                                ),
                            shapes = SplitButtonDefaults.trailingButtonShapesFor(SplitButtonDefaults.SmallContainerHeight),
                        ) {
                            val rotation by animateFloatAsState(
                                targetValue = if (sortDirection == SortDirection.ASCENDING) 180f else 0f,
                                label = "History sort arrow",
                            )
                            Icon(
                                imageVector = MetrolistIcons.Outlined.KeyboardArrowDown,
                                contentDescription =
                                    stringResource(
                                        if (sortDirection ==
                                            SortDirection.ASCENDING
                                        ) {
                                            Res.string.playlist_direction_descending
                                        } else {
                                            Res.string.playlist_direction_ascending
                                        },
                                    ),
                                modifier =
                                    Modifier
                                        .size(SplitButtonDefaults.TrailingIconSize)
                                        .graphicsLayer { rotationZ = rotation },
                            )
                        }
                    },
                )
                ExpressiveSelectionMenu(
                    expanded = sortExpanded,
                    onDismissRequest = { sortExpanded = false },
                    anchorOffset = sortMenuOffset,
                    options = HistorySortMode.entries,
                    selectedOption = sort,
                    optionLabel = { text.sortLabels.getValue(it) },
                    onOptionSelected = { option -> onSortChange(option) },
                )
            }
            TextButton(
                onClick = { onSelectModeChange(!isSelectMode) },
                enabled = selectAllEnabled,
            ) {
                Text(
                    text = if (isSelectMode) text.unselect else text.select,
                )
            }
            if (isSelectMode && selectAllEnabled) {
                TextButton(onClick = onSelectAll) {
                    Text(
                        text = if (allDisplayedSelected) text.deselectAll else text.selectAll,
                    )
                }
            }
            if (isSelectMode && selectedCount > 0) {
                TextButton(onClick = onDeleteSelected) {
                    Text(
                        text = text.delete(selectedCount),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
