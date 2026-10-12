/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.cancel
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun SettingsChoiceDialog(
    item: SettingsItemRegistration,
    width: Dp,
    onDismiss: () -> Unit,
    onSelected: (SettingsChoice) -> Unit,
) {
    SettingsDialogSurface(onDismiss, width = width) {
        Column(modifier = Modifier.padding(vertical = 24.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(16.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                itemsIndexed(item.choices, key = { _, choice -> choice.id }) { _, choice ->
                    val selected = choice.id == item.selectedChoiceId
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { onSelected(choice) },
                                ).padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        choice.preview?.invoke()
                        Text(
                            text = choice.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Icon(
                                imageVector = MetrolistIcons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.cancel))
                }
            }
        }
    }
}

@Composable
private fun SettingsDialogSurface(
    onDismiss: () -> Unit,
    width: Dp? = null,
    content: @Composable () -> Unit,
) {
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(
            modifier =
                if (width == null) {
                    Modifier.widthIn(min = 280.dp, max = 560.dp)
                } else {
                    Modifier.width(width)
                },
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            content()
        }
    }
}

@Composable
internal fun SettingsSliderDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    val initial = item.sliderValue ?: return
    val range = item.sliderRange ?: return
    var value by remember(item.id, initial) { mutableStateOf(initial) }
    SettingsDialogSurface(onDismiss) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(item.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                item.sliderValueFormatter?.invoke(value) ?: value.roundToInt().toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Slider(
                value = value,
                onValueChange = { value = it },
                valueRange = range,
                steps = item.sliderSteps,
                modifier = Modifier.fillMaxWidth(),
                track = { state ->
                    SliderDefaults.Track(
                        sliderState = state,
                        drawTick = { _, _ -> },
                        drawStopIndicator = null,
                    )
                },
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
                TextButton(
                    onClick = {
                        item.onSliderChanged?.invoke(value)
                        onSettingValueChanged()
                        onDismiss()
                    },
                ) { Text(stringResource(Res.string.done)) }
            }
        }
    }
}

@Composable
internal fun SettingsTextDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    var value by remember(item.id, item.textValue) { mutableStateOf(item.textValue.orEmpty()) }
    var secretVisible by remember(item.id) { mutableStateOf(false) }
    SettingsDialogSurface(onDismiss) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(item.title, style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = item.textPlaceholder?.let { placeholder -> ({ Text(placeholder) }) },
                visualTransformation = if (item.secret && !secretVisible) PasswordVisualTransformation() else VisualTransformation.None,
                trailingIcon =
                    if (item.secret) {
                        {
                            IconButton(onClick = { secretVisible = !secretVisible }) {
                                Icon(
                                    imageVector =
                                        if (secretVisible) {
                                            MetrolistIcons.Filled.VisibilityOff
                                        } else {
                                            MetrolistIcons.Filled.Visibility
                                        },
                                    contentDescription =
                                        stringResource(
                                            if (secretVisible) Res.string.settings_hide_secret else Res.string.settings_show_secret,
                                        ),
                                )
                            }
                        }
                    } else {
                        null
                    },
                singleLine = !item.multiline,
                minLines = if (item.multiline) 4 else 1,
                maxLines = if (item.multiline) 12 else 1,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
                TextButton(
                    onClick = {
                        item.onTextChanged?.invoke(value)
                        onSettingValueChanged()
                        onDismiss()
                    },
                ) { Text(stringResource(Res.string.done)) }
            }
        }
    }
}

@Composable
internal fun SettingsConfirmationDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    SettingsDialogSurface(onDismiss) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(item.title, style = MaterialTheme.typography.headlineSmall)
            item.confirmationMessage?.let { Text(it) }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
                TextButton(
                    onClick = {
                        item.onClick?.invoke()
                        onSettingValueChanged()
                        onDismiss()
                    },
                ) { Text(stringResource(Res.string.clear)) }
            }
        }
    }
}
