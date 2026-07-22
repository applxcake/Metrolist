/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.metrolist.android.R
import com.metrolist.android.ui.tv.RequestTvFocus
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.shared.ui.icons.MetrolistIcons

/**
 * Text input dialog item that opens a dialog with a text field.
 *
 * @param title The main title text
 * @param description Optional description text
 * @param dialogTitle Title shown in the dialog
 * @param dialogDescription Description text shown in the dialog (below the text field)
 * @param label Label for the text field
 * @param currentValue Current value to display
 * @param placeholder Placeholder text for the input field
 * @param enabled Whether the item is interactive
 * @param isBeta Whether this item is in BETA - shows [BETA] tag after title
 * @param onValueChange Callback when value is confirmed
 */
@Composable
fun TextInputSettingsItem(
    title: String,
    description: String? = null,
    dialogTitle: String = title,
    dialogDescription: String? = null,
    label: String,
    currentValue: String,
    placeholder: String? = null,
    enabled: Boolean = true,
    isBeta: Boolean = false,
    onValueChange: (String) -> Unit,
): SettingsSubScreenItem {
    var showDialog by remember { mutableStateOf(false) }

    if (showDialog) {
        TextInputDialog(
            title = dialogTitle,
            label = label,
            currentValue = currentValue,
            placeholder = placeholder,
            dialogDescription = dialogDescription,
            onDismiss = { showDialog = false },
            onConfirm = { newValue ->
                onValueChange(newValue)
                showDialog = false
            },
        )
    }

    return SettingsSubScreenItem(
        title = title,
        description = description ?: currentValue.takeIf { it.isNotBlank() },
        enabled = enabled,
        isBeta = isBeta,
        onClick =
            if (enabled) {
                { showDialog = true }
            } else {
                null
            },
    )
}

/**
 * Dialog for text input with Material 3 Expressive styling.
 */
@Composable
fun TextInputDialog(
    title: String,
    label: String,
    currentValue: String,
    placeholder: String? = null,
    dialogDescription: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var textValue by remember { mutableStateOf(currentValue) }
    val fieldFocusRequester = remember { FocusRequester() }
    RequestTvFocus(fieldFocusRequester)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(24.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = textValue,
                onValueChange = { textValue = it },
                label = { Text(label) },
                placeholder = placeholder?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth().focusRequester(fieldFocusRequester).tvFocusHighlight(RoundedCornerShape(4.dp)),
                singleLine = true,
                shape = RoundedCornerShape(4.dp),
                colors =
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
            )

            // Dialog description with info icon
            if (dialogDescription != null) {
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = dialogDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(100.dp),
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp)),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onConfirm(textValue) },
                    shape = RoundedCornerShape(100.dp),
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp)),
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

/**
 * Navigation item that opens another sub-screen.
 * Shows an arrow indicator on the right.
 *
 * @param title The main title text
 * @param description Optional description text
 * @param currentValue Optional current value to display below the description
 * @param enabled Whether the item is interactive
 * @param isBeta Whether this item is in BETA - shows [BETA] tag after title
 * @param onClick Callback when the item is clicked
 */
@Composable
fun NavigationSettingsItem(
    title: String,
    description: String? = null,
    currentValue: String? = null,
    enabled: Boolean = true,
    isBeta: Boolean = false,
    onClick: () -> Unit,
): SettingsSubScreenItem {
    val fullDescription =
        buildString {
            description?.let { append(it) }
            currentValue?.let {
                if (isNotEmpty()) append(" • ")
                append(it)
            }
        }.takeIf { it.isNotEmpty() }

    return SettingsSubScreenItem(
        title = title,
        description = fullDescription,
        enabled = enabled,
        isBeta = isBeta,
        trailingContent = {
            Icon(
                imageVector = MetrolistIcons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        },
        onClick = onClick,
    )
}

/**
 * Switch settings item using Material 3 Expressive style.
 * The switch includes a checkmark icon when enabled.
 *
 * @param title The main title text
 * @param description Optional description text
 * @param checked Current state of the switch
 * @param onCheckedChange Callback when switch state changes
 * @param enabled Whether the item is interactive
 * @param isBeta Whether this item is in BETA - shows [BETA] tag after title
 */
@Composable
fun SwitchSettingsItem(
    title: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    isBeta: Boolean = false,
): SettingsSubScreenItem =
    SettingsSubScreenItem(
        title = title,
        description = description,
        enabled = enabled,
        isBeta = isBeta,
        trailingContent = {
            ExpressiveSwitch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
        checked = checked,
        onClick =
            if (enabled) {
                { onCheckedChange(!checked) }
            } else {
                null
            },
    )

/**
 * Material 3 Expressive Switch with checkmark when enabled and close when disabled.
 */
@Composable
internal fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val isTvRow = LocalSettingsRowIsTv.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.focusProperties { canFocus = !isTvRow },
        enabled = enabled,
        colors =
            SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                checkedBorderColor = MaterialTheme.colorScheme.primary,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
            ),
        thumbContent = {
            if (checked) {
                Icon(
                    imageVector = MetrolistIcons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                    tint = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = MetrolistIcons.Filled.Close,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

/**
 * Integer/Percentage chooser item that opens a slider dialog.
 *
 * @param title The main title text
 * @param description Optional description text
 * @param value Current value
 * @param valueRange Range of valid values (default 0f..100f)
 * @param steps Number of steps in the slider (default 99 for integer values)
 * @param isPercentage Whether to display value as percentage
 * @param enabled Whether the item is interactive
 * @param isBeta Whether this item is in BETA - shows [BETA] tag after title
 * @param onValueChange Callback when value changes (called after dialog confirmation)
 */
@Composable
fun IntegerChooserSettingsItem(
    title: String,
    description: String? = null,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    steps: Int = 99,
    isPercentage: Boolean = true,
    enabled: Boolean = true,
    isBeta: Boolean = false,
    onValueChange: (Int) -> Unit,
): SettingsSubScreenItem {
    var showDialog by remember { mutableStateOf(false) }

    val displayValue =
        if (isPercentage) {
            "$value%"
        } else {
            value.toString()
        }

    if (showDialog) {
        IntegerChooserDialog(
            title = title,
            currentValue = value,
            valueRange = valueRange,
            steps = steps,
            isPercentage = isPercentage,
            onDismiss = { showDialog = false },
            onConfirm = { newValue ->
                onValueChange(newValue)
                showDialog = false
            },
        )
    }

    return SettingsSubScreenItem(
        title = title,
        description = description ?: displayValue,
        enabled = enabled,
        isBeta = isBeta,
        onClick =
            if (enabled) {
                { showDialog = true }
            } else {
                null
            },
    )
}

/**
 * Dialog for choosing an integer value with a slider.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IntegerChooserDialog(
    title: String,
    currentValue: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    isPercentage: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var sliderValue by remember { mutableFloatStateOf(currentValue.toFloat()) }
    val sliderFocusRequester = remember { FocusRequester() }
    RequestTvFocus(sliderFocusRequester)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(24.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Value display
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text =
                        if (isPercentage) {
                            "${sliderValue.toInt()}%"
                        } else {
                            sliderValue.toInt().toString()
                        },
                    style =
                        MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Slider
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                valueRange = valueRange,
                steps = steps,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(sliderFocusRequester)
                        .tvFocusHighlight(RoundedCornerShape(12.dp)),
                colors =
                    SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = { onConfirm(sliderValue.toInt()) },
                ) {
                    Text(stringResource(R.string.ok))
                }
            }
        }
    }
}

/**
 * List chooser item that opens a radio button selection dialog.
 *
 * @param title The main title text
 * @param description Optional description text
 * @param options List of options to choose from
 * @param selectedOption Currently selected option
 * @param optionIcon Optional leading content for each option
 * @param enabled Whether the item is interactive
 * @param isBeta Whether this item is in BETA - shows [BETA] tag after title
 * @param onOptionSelected Callback when an option is selected
 */
@Composable
fun <T> ListChooserSettingsItem(
    title: String,
    description: String? = null,
    options: List<T>,
    selectedOption: T,
    optionToString: @Composable (T) -> String = { it.toString() },
    optionIcon: (@Composable (T) -> Unit)? = null,
    enabled: Boolean = true,
    isBeta: Boolean = false,
    onOptionSelected: (T) -> Unit,
): SettingsSubScreenItem {
    var showDialog by remember { mutableStateOf(false) }

    if (showDialog) {
        ListChooserDialog(
            title = title,
            options = options,
            selectedOption = selectedOption,
            optionToString = optionToString,
            optionIcon = optionIcon,
            onDismiss = { showDialog = false },
            onOptionSelected = { option ->
                onOptionSelected(option)
                showDialog = false
            },
        )
    }

    return SettingsSubScreenItem(
        title = title,
        description = description ?: optionToString(selectedOption),
        enabled = enabled,
        isBeta = isBeta,
        onClick =
            if (enabled) {
                { showDialog = true }
            } else {
                null
            },
    )
}

/**
 * Dialog for choosing from a list of options with radio buttons.
 */
@Composable
fun <T> ListChooserDialog(
    title: String,
    options: List<T>,
    selectedOption: T,
    optionToString: @Composable (T) -> String,
    optionIcon: (@Composable (T) -> Unit)? = null,
    onDismiss: () -> Unit,
    onOptionSelected: (T) -> Unit,
) {
    val selectedFocusRequester = remember { FocusRequester() }
    RequestTvFocus(selectedFocusRequester, selectedOption)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(options) { option ->
                    Surface(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .then(if (option == selectedOption) Modifier.focusRequester(selectedFocusRequester) else Modifier)
                                .tvFocusHighlight(RoundedCornerShape(12.dp))
                                .clickable { onOptionSelected(option) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (option == selectedOption) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            if (optionIcon != null) {
                                optionIcon(option)
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            RadioButton(
                                selected = option == selectedOption,
                                onClick = null,
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = optionToString(option),
                                style = MaterialTheme.typography.bodyLarge,
                                color =
                                    if (option ==
                                        selectedOption
                                    ) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}
