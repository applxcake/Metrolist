/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/**
 * Helper functions to reduce code duplication in settings screens.
 * These functions provide common patterns for Material3SettingsItem configurations.
 */

/**
 * Creates a settings item with a switch (toggle) trailing content.
 * Automatically handles click behavior to toggle the switch.
 *
 * @param title The main title text for the setting
 * @param description Optional description text below the title
 * @param checked Current state of the switch
 * @param onCheckedChange Callback when switch state changes
 * @param enabled Whether the setting is interactive
 * @param switchType Type of switch to use (Standard Material3 or Expressive)
 */
@Composable
fun SwitchSettingsItem(
    title: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    switchType: SettingsSwitchType = SettingsSwitchType.Standard,
): Material3SettingsItem =
    Material3SettingsItem(
        title = { Text(title) },
        description = description?.let { { Text(it) } },
        trailingContent = {
            when (switchType) {
                SettingsSwitchType.Standard -> {
                    Switch(
                        checked = checked,
                        onCheckedChange = onCheckedChange,
                        enabled = enabled,
                    )
                }

                SettingsSwitchType.Expressive -> {
                    ExpressiveSwitch(
                        checked = checked,
                        onCheckedChange = onCheckedChange,
                        // Note: ExpressiveSwitch doesn't have enabled parameter
                    )
                }
            }
        },
        enabled = enabled,
        onClick =
            if (enabled) {
                { onCheckedChange(!checked) }
            } else {
                null
            },
    )

/**
 * Creates a settings item for selection/navigation (shows current value, navigates on click).
 * Used for settings that open a selection dialog or navigate to a sub-screen.
 *
 * @param title The main title text for the setting
 * @param currentValue The currently selected value to display
 * @param description Optional custom description (defaults to showing current value)
 * @param enabled Whether the setting is interactive
 * @param onClick Callback when the item is clicked
 */
@Composable
fun SelectionSettingsItem(
    title: String,
    currentValue: String,
    description: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Material3SettingsItem =
    Material3SettingsItem(
        title = { Text(title) },
        description = {
            Text(description ?: currentValue)
        },
        enabled = enabled,
        onClick = if (enabled) onClick else null,
    )

/**
 * Creates a settings item for actions (button-like behavior with no trailing content).
 * Used for actions like "Clear cache", "Export settings", etc.
 *
 * @param title The main title text for the setting
 * @param description Optional description text below the title
 * @param enabled Whether the setting is interactive
 * @param onClick Callback when the item is clicked
 */
@Composable
fun ActionSettingsItem(
    title: String,
    description: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Material3SettingsItem =
    Material3SettingsItem(
        title = { Text(title) },
        description = description?.let { { Text(it) } },
        enabled = enabled,
        onClick = if (enabled) onClick else null,
    )

/**
 * Creates a settings item for informational display (non-interactive).
 * Used for showing app version, build info, etc.
 *
 * @param title The main title text
 * @param value The information to display
 * @param description Optional additional description
 * @param onClick Optional click handler for info items that might show more details
 */
@Composable
fun InfoSettingsItem(
    title: String,
    value: String,
    description: String? = null,
    onClick: (() -> Unit)? = null,
): Material3SettingsItem =
    Material3SettingsItem(
        title = { Text(title) },
        description = {
            if (description != null) {
                Text("$value • $description")
            } else {
                Text(value)
            }
        },
        onClick = onClick,
    )

/**
 * Enum to specify which type of switch component to use in settings items.
 */
enum class SettingsSwitchType {
    /** Standard Material3 Switch component */
    Standard,

    /** Custom ExpressiveSwitch component with enhanced styling */
    Expressive,
}
