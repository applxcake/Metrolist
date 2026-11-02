@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_to_favorites
import com.metrolist.shared.generated.resources.clear_search
import com.metrolist.shared.generated.resources.edit_playlist
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.remove_from_favorites
import com.metrolist.shared.generated.resources.search_songs
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

private data class HeaderAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val checked: Boolean? = null,
)

@Composable
fun MediaHeaderActions(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
    modifier: Modifier = Modifier,
    buttonHeight: Dp = 48.dp,
    onMoreOptions: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
) {
    val actions =
        listOfNotNull(
            onEdit?.let { HeaderAction(stringResource(Res.string.edit_playlist), MetrolistIcons.Default.Edit, it) },
            onFavorite?.let {
                HeaderAction(
                    stringResource(if (isFavorite) Res.string.remove_from_favorites else Res.string.add_to_favorites),
                    if (isFavorite) MetrolistIcons.Filled.Favorite else MetrolistIcons.Default.FavoriteBorder,
                    it,
                    checked = isFavorite,
                )
            },
            onMoreOptions?.let { HeaderAction(stringResource(Res.string.more_options), MetrolistIcons.Default.MoreVert, it) },
        )
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            ButtonGroup(
                overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
                expandedRatio = 1f,
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEachIndexed { index, action ->
                    customItem(
                        buttonGroupContent = {
                            val interactionSource = remember { MutableInteractionSource() }
                            val shapes =
                                when {
                                    actions.size == 1 -> ToggleButtonDefaults.shapesFor(buttonHeight)
                                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    index == actions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                }.withStaticCorners()
                            if (action.checked != null) {
                                ToggleButton(
                                    checked = action.checked,
                                    onCheckedChange = { action.onClick() },
                                    interactionSource = interactionSource,
                                    modifier = Modifier.animateWidth(interactionSource, 12.dp).height(buttonHeight).width(48.dp),
                                    shapes = shapes,
                                    contentPadding = PaddingValues(0.dp),
                                ) {
                                    Icon(action.icon, action.label, Modifier.size(20.dp))
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = action.onClick,
                                    interactionSource = interactionSource,
                                    modifier = Modifier.animateWidth(interactionSource, 12.dp).height(buttonHeight).width(48.dp),
                                    shapes = ButtonDefaults.shapes(shape = shapes.shape, pressedShape = shapes.pressedShape),
                                    contentPadding = PaddingValues(0.dp),
                                ) {
                                    Icon(action.icon, action.label, Modifier.size(20.dp))
                                }
                            }
                        },
                        menuContent = {
                            DropdownMenuItem(text = { Text(action.label) }, onClick = action.onClick)
                        },
                    )
                }
            }
            MediaPlaybackButtons(
                false,
                onPlayAll,
                onShuffle,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                buttonHeight = buttonHeight,
            )
            MediaPlaybackButtons(
                true,
                onPlayAll,
                onShuffle,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                buttonHeight = buttonHeight,
            )
        },
    ) { measurables, constraints ->
        val buttonConstraints = Constraints(maxHeight = constraints.maxHeight)
        val trailing = measurables[0].measure(buttonConstraints)
        val gap = if (trailing.width > 0) 8.dp.roundToPx() else 0
        val availableWidth = (constraints.maxWidth - trailing.width - gap).coerceAtLeast(0)
        val expanded = measurables[2].measure(buttonConstraints)
        val compact = measurables[1].measure(buttonConstraints.copy(maxWidth = availableWidth))
        val playback = if (expanded.width <= availableWidth) expanded else compact
        val height = constraints.constrainHeight(maxOf(trailing.height, playback.height))
        layout(constraints.maxWidth, height) {
            playback.placeRelative(0, (height - playback.height) / 2)
            trailing.placeRelative(constraints.maxWidth - trailing.width, (height - trailing.height) / 2)
        }
    }
}

@Composable
fun ExpandableSearchBar(
    visible: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(Res.string.search_songs),
    maxWidth: Dp? = null,
) {
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = visible
    AnimatedVisibility(
        visibleState = visibility,
        enter = fadeIn(animationSpec = tween(200)) + expandVertically(animationSpec = tween(250)),
        exit = fadeOut(animationSpec = tween(150)) + shrinkVertically(animationSpec = tween(200)),
        modifier = modifier,
    ) {
        val focusRequester = remember { FocusRequester() }
        val bringIntoViewRequester = remember { BringIntoViewRequester() }
        val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
        LaunchedEffect(visibility.isIdle, visibility.currentState) {
            if (visibility.isIdle && visibility.currentState) {
                focusRequester.requestFocus()
            }
        }
        LaunchedEffect(visibility.isIdle, visibility.currentState, imeBottom) {
            if (visibility.isIdle && visibility.currentState) {
                bringIntoViewRequester.bringIntoView()
            }
        }
        CompactSearchBar(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = placeholder,
            focusRequester = focusRequester,
            onClose = onClose,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (maxWidth != null) Modifier.widthIn(max = maxWidth) else Modifier)
                    .bringIntoViewRequester(bringIntoViewRequester),
        )
    }
}

@Composable
fun CompactSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onClose: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
) {
    val textFieldState = rememberTextFieldState(initialText = query)
    val focusManager = LocalFocusManager.current
    val latestValue by rememberUpdatedState(query)
    val latestOnValueChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) {
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { text ->
            if (text != latestValue) latestOnValueChange(text)
        }
    }

    Surface(
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(100.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = MetrolistIcons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    state = textFieldState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle =
                        MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = {
                        onSearch?.invoke()
                        // iOS has no back gesture to hide the keyboard, so the search key keeps the query and dismisses it.
                        focusManager.clearFocus()
                    },
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(24.dp),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Default.Clear,
                        contentDescription = stringResource(Res.string.clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else if (onClose != null) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(24.dp),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Default.Close,
                        contentDescription = stringResource(Res.string.clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
