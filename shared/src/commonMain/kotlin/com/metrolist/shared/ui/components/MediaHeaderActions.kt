@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.add_to_favorites
import com.metrolist.shared.generated.resources.clear_search
import com.metrolist.shared.generated.resources.edit_playlist
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.remove_from_favorites
import com.metrolist.shared.generated.resources.search_songs
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun MediaHeaderActions(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownload: (() -> Unit)? = null,
    playLabel: String,
    shuffleLabel: String,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    buttonHeight: Dp = 48.dp,
    wrapContent: Boolean = false,
    isSearchAvailable: Boolean = true,
    onMoreOptions: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    searchPlaceholder: String = stringResource(Res.string.search_songs),
) {
    Column(modifier = modifier) {
        Row(
            modifier = if (wrapContent) Modifier else Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (wrapContent) 12.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val playModifier =
                when {
                    wrapContent -> Modifier.heightIn(min = buttonHeight)
                    else -> Modifier.weight(1f).heightIn(min = buttonHeight)
                }
            val shuffleModifier =
                when {
                    wrapContent -> Modifier.heightIn(min = buttonHeight)
                    else -> Modifier.weight(1f).heightIn(min = buttonHeight)
                }

            Button(
                onClick = onPlayAll,
                modifier = playModifier,
                shape = RoundedCornerShape(100.dp),
                contentPadding = PaddingValues(horizontal = if (buttonHeight < 44.dp) 12.dp else 16.dp, vertical = 8.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            ) {
                Icon(
                    MetrolistIcons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(if (buttonHeight < 44.dp) 20.dp else 24.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    playLabel,
                    style = if (buttonHeight < 44.dp) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            FilledTonalButton(
                onClick = onShuffle,
                modifier = shuffleModifier,
                shape = RoundedCornerShape(100.dp),
                contentPadding = PaddingValues(horizontal = if (buttonHeight < 44.dp) 12.dp else 16.dp, vertical = 8.dp),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    ),
            ) {
                Icon(
                    MetrolistIcons.Default.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(if (buttonHeight < 44.dp) 18.dp else 20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    shuffleLabel,
                    style = if (buttonHeight < 44.dp) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isSearchAvailable) {
                FilledTonalIconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier.size(buttonHeight),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor =
                                if (isSearchOpen) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                },
                            contentColor =
                                if (isSearchOpen) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                        ),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = if (isSearchOpen) MetrolistIcons.Default.Close else MetrolistIcons.Default.Search,
                        contentDescription =
                            stringResource(
                                if (isSearchOpen) Res.string.clear_search else Res.string.search_songs,
                            ),
                    )
                }
            }

            if (onEdit != null) {
                FilledTonalIconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(buttonHeight),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        ),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Default.Edit,
                        contentDescription = stringResource(Res.string.edit_playlist),
                    )
                }
            }

            if (onFavorite != null) {
                FilledTonalIconToggleButton(
                    checked = isFavorite,
                    onCheckedChange = { onFavorite() },
                    modifier = Modifier.size(buttonHeight),
                    shapes = IconButtonDefaults.toggleableShapes(),
                    colors =
                        IconButtonDefaults.filledTonalIconToggleButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            checkedContainerColor = MaterialTheme.colorScheme.secondary,
                            checkedContentColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                ) {
                    Icon(
                        imageVector = if (isFavorite) MetrolistIcons.Filled.Favorite else MetrolistIcons.Default.FavoriteBorder,
                        contentDescription =
                            stringResource(
                                if (isFavorite) Res.string.remove_from_favorites else Res.string.add_to_favorites,
                            ),
                    )
                }
            }

            if (onMoreOptions != null) {
                FilledTonalIconButton(
                    onClick = onMoreOptions,
                    modifier = Modifier.size(buttonHeight),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        ),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Default.MoreVert,
                        contentDescription = stringResource(Res.string.more_options),
                    )
                }
            }
        }
        if (onDownload != null) {
            TextButton(onClick = onDownload, shapes = ButtonDefaults.shapes()) {
                Icon(MetrolistIcons.Outlined.Download, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.action_download))
            }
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
