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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.ui.tv.RequestTvFocus
import com.metrolist.shared.ui.tv.tvFocusHighlight
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.ui.components.ExpressiveSwitch as SharedExpressiveSwitch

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
    SharedExpressiveSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.focusProperties { canFocus = !isTvRow },
        enabled = enabled,
    )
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
    RequestTvFocus(selectedFocusRequester)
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
                Text(stringResource(Res.string.cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}
