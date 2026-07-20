/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons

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
    switchType: SettingsSwitchType = SettingsSwitchType.Expressive,
): Material3SettingsItem =
    Material3SettingsItem(
        title = { Text(title) },
        description = description?.let { { Text(it) } },
        trailingContent = {
            when (switchType) {
                SettingsSwitchType.Standard -> {
                    Switch(
                        checked = checked,
                        onCheckedChange = null,
                        enabled = enabled,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                }

                SettingsSwitchType.Expressive -> {
                    InertExpressiveSwitch(
                        checked = checked,
                        enabled = enabled,
                    )
                }
            }
        },
        enabled = enabled,
        checked = checked,
        onClick =
            if (enabled) {
                { onCheckedChange(!checked) }
            } else {
                null
            },
    )

@Composable
internal fun InertExpressiveSwitch(
    checked: Boolean,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = null,
        modifier = Modifier.clearAndSetSemantics { },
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
            Icon(
                imageVector = if (checked) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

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

@Composable
fun rememberSettingsIconTones(): Map<String, Pair<Color, Color>> {
    val palette = MaterialTheme.colorScheme
    val colorful = Settings.shared.useColorfulIcons

    return remember(palette, colorful) {
        if (colorful) {
            mapOf(
                "amber" to Pair(Color(0xFF8A4B00), Color(0xFFFFE0B2)),
                "orange" to Pair(Color(0xFF8C3D00), Color(0xFFFFD7BF)),
                "pink" to Pair(Color(0xFF9C1458), Color(0xFFFFD0E6)),
                "rose" to Pair(Color(0xFF8E0D5F), Color(0xFFFFC7E3)),
                "purple" to Pair(Color(0xFF5A3BB2), Color(0xFFE0D4FF)),
                "cyan" to Pair(Color(0xFF005B73), Color(0xFFBEEBFF)),
                "gold" to Pair(Color(0xFF73510B), Color(0xFFFFE9A8)),
                "blue" to Pair(Color(0xFF0057B8), Color(0xFFD6E4FF)),
                "neutral" to Pair(palette.onSurfaceVariant, palette.surfaceContainerHighest),
            )
        } else {
            mapOf(
                "amber" to Pair(palette.onPrimaryContainer, palette.primaryContainer),
                "orange" to Pair(palette.onPrimaryContainer, palette.primaryContainer),
                "pink" to Pair(palette.onPrimaryContainer, palette.primaryContainer),
                "rose" to Pair(palette.onPrimaryContainer, palette.primaryContainer),
                "purple" to Pair(palette.onPrimaryContainer, palette.primaryContainer),
                "cyan" to Pair(palette.onPrimaryContainer, palette.primaryContainer),
                "gold" to Pair(palette.onPrimaryContainer, palette.primaryContainer),
                "blue" to Pair(palette.onPrimaryContainer, palette.primaryContainer),
                "neutral" to Pair(palette.onPrimaryContainer, palette.primaryContainer),
            )
        }
    }
}

/**
 * Enum to specify which type of switch component to use in settings items.
 */
enum class SettingsSwitchType {
    /** Standard Material3 Switch component */
    Standard,

    /** Custom ExpressiveSwitch component with enhanced styling */
    Expressive,
}
