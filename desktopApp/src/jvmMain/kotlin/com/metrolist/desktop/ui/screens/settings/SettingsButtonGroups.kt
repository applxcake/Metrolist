/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Connected button group where each option is a regular button with an optional [ImageVector] icon. */
@Composable
fun <T> SettingsButtonGroup(
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    iconProvider: ((T, Boolean) -> ImageVector?)? = null,
    labelProvider: (T) -> String,
) {
    BoxWithConstraints {
        val isCompact = maxWidth < 600.dp

        ButtonGroup(
            modifier =
                Modifier
                    .then(if (isCompact) Modifier.fillMaxWidth() else Modifier)
                    .height(44.dp),
            overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            options.forEachIndexed { index, option ->
                val isSelected = option == selectedOption
                val buttonModifier =
                    if (isCompact) {
                        Modifier.weight(1f).fillMaxHeight()
                    } else {
                        Modifier.fillMaxHeight()
                    }

                customItem(
                    buttonGroupContent = {
                        val shapes =
                            when {
                                options.size == 1 -> {
                                    ButtonDefaults.shapes()
                                }

                                index == 0 -> {
                                    ButtonDefaults.shapes(
                                        shape = ButtonGroupDefaults.connectedLeadingButtonShape,
                                        pressedShape = ButtonGroupDefaults.connectedLeadingButtonPressShape,
                                    )
                                }

                                index == options.lastIndex -> {
                                    ButtonDefaults.shapes(
                                        shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                                        pressedShape = ButtonGroupDefaults.connectedTrailingButtonPressShape,
                                    )
                                }

                                else -> {
                                    ButtonDefaults.shapes(
                                        shape = MaterialTheme.shapes.small,
                                        pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                    )
                                }
                            }

                        val icon = iconProvider?.invoke(option, isSelected)

                        Button(
                            onClick = { onOptionSelected(option) },
                            shapes = shapes,
                            colors =
                                if (isSelected) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.25f),
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                            contentPadding = PaddingValues(horizontal = if (isCompact) 8.dp else 16.dp),
                            modifier = buttonModifier,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (icon != null) {
                                        Icon(icon, null, modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        labelProvider(option),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    },
                    menuContent = { menuState ->
                        DropdownMenuItem(
                            text = { Text(labelProvider(option)) },
                            leadingIcon = iconProvider?.invoke(option, isSelected)?.let { { Icon(it, null) } },
                            onClick = {
                                onOptionSelected(option)
                                menuState.dismiss()
                            },
                        )
                    },
                )
            }
        }
    }
}

/** Connected button group whose icons are arbitrary composables (e.g. color swatches). */
@Composable
fun <T> SettingsButtonGroupCustomIcon(
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    iconProvider: (@Composable (T, Boolean) -> Unit)? = null,
    labelProvider: (T) -> String,
) {
    BoxWithConstraints {
        val isCompact = maxWidth < 600.dp

        ButtonGroup(
            modifier =
                Modifier
                    .then(if (isCompact) Modifier.fillMaxWidth() else Modifier)
                    .height(44.dp),
            overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            options.forEachIndexed { index, option ->
                val isSelected = option == selectedOption
                val buttonModifier =
                    if (isCompact) {
                        Modifier.weight(1f).fillMaxHeight()
                    } else {
                        Modifier.fillMaxHeight()
                    }

                customItem(
                    buttonGroupContent = {
                        val shapes =
                            when {
                                options.size == 1 -> {
                                    ButtonDefaults.shapes()
                                }

                                index == 0 -> {
                                    ButtonDefaults.shapes(
                                        shape = ButtonGroupDefaults.connectedLeadingButtonShape,
                                        pressedShape = ButtonGroupDefaults.connectedLeadingButtonPressShape,
                                    )
                                }

                                index == options.lastIndex -> {
                                    ButtonDefaults.shapes(
                                        shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                                        pressedShape = ButtonGroupDefaults.connectedTrailingButtonPressShape,
                                    )
                                }

                                else -> {
                                    ButtonDefaults.shapes(
                                        shape = MaterialTheme.shapes.small,
                                        pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                                    )
                                }
                            }

                        Button(
                            onClick = { onOptionSelected(option) },
                            shapes = shapes,
                            colors =
                                if (isSelected) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.25f),
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                            contentPadding = PaddingValues(horizontal = if (isCompact) 8.dp else 16.dp),
                            modifier = buttonModifier,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    iconProvider?.invoke(option, isSelected)
                                    Text(
                                        labelProvider(option),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    },
                    menuContent = { menuState ->
                        DropdownMenuItem(
                            text = { Text(labelProvider(option)) },
                            leadingIcon = iconProvider?.let { { it(option, isSelected) } },
                            onClick = {
                                onOptionSelected(option)
                                menuState.dismiss()
                            },
                        )
                    },
                )
            }
        }
    }
}

/** Tall connected button group (icon over label), used for prominent mode choices such as Light/Dark. */
@Composable
fun <T> SettingsLargeButtonGroup(
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    iconProvider: (T, Boolean) -> ImageVector,
    labelProvider: (T) -> String,
) {
    BoxWithConstraints {
        val isCompact = maxWidth < 600.dp

        ButtonGroup(
            modifier =
                Modifier
                    .height(110.dp)
                    .then(if (isCompact) Modifier.fillMaxWidth() else Modifier.width(260.dp)),
            overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            options.forEachIndexed { index, option ->
                val isSelected = option == selectedOption

                customItem(
                    buttonGroupContent = {
                        val shapes =
                            if (index == 0) {
                                ButtonDefaults.shapes(
                                    shape = ButtonGroupDefaults.connectedLeadingButtonShape,
                                    pressedShape = ButtonGroupDefaults.connectedLeadingButtonPressShape,
                                )
                            } else {
                                ButtonDefaults.shapes(
                                    shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                                    pressedShape = ButtonGroupDefaults.connectedTrailingButtonPressShape,
                                )
                            }

                        Button(
                            onClick = { onOptionSelected(option) },
                            shapes = shapes,
                            colors =
                                if (isSelected) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.3f),
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(iconProvider(option, isSelected), null, modifier = Modifier.size(32.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    labelProvider(option),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    menuContent = { menuState ->
                        DropdownMenuItem(
                            text = { Text(labelProvider(option)) },
                            leadingIcon = { Icon(iconProvider(option, isSelected), null) },
                            onClick = {
                                onOptionSelected(option)
                                menuState.dismiss()
                            },
                        )
                    },
                )
            }
        }
    }
}
