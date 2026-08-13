package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.metrolist.shared.settings.catalog.CatalogContext
import com.metrolist.shared.settings.catalog.CatalogSetting
import com.metrolist.shared.settings.catalog.CatalogTextResolver
import com.metrolist.shared.settings.catalog.SettingBinding
import com.metrolist.shared.settings.catalog.SettingKind

@Composable
fun CatalogSettingsGroup(
    title: String,
    settings: List<CatalogSetting>,
    resolver: CatalogTextResolver,
    colorScheme: ColorScheme,
    context: CatalogContext = CatalogContext(),
    custom: @Composable (CatalogSetting) -> Material3SettingsItem? = { null },
) {
    Material3SettingsGroup(
        title = title,
        colorScheme = colorScheme,
        searchKeywords = settings.flatMap { it.keywords },
        items =
            buildList {
                settings.forEach { setting ->
                    if (!setting.visibleWhen(context)) return@forEach
                    val enabled = setting.enabledWhen(context)
                    val label = resolver.resolve(setting.textKey)
                    val description = setting.descriptionKey?.let(resolver::resolve)
                    when (setting.kind) {
                        SettingKind.SWITCH -> {
                            val binding = setting.binding ?: return@forEach

                            @Suppress("UNCHECKED_CAST")
                            val typed = binding as SettingBinding<Boolean>
                            val sourceValue = typed.read()
                            var value by remember(setting.id, sourceValue) { mutableStateOf(sourceValue) }
                            add(
                                Material3SettingsItem(
                                    title = { Text(label) },
                                    description = description?.let { d -> { Text(d) } },
                                    checked = value,
                                    enabled = enabled,
                                    onClick = {
                                        value = !value
                                        typed.write(value)
                                    },
                                    trailingContent = { SettingsSwitch(checked = value, enabled = enabled) },
                                ),
                            )
                        }

                        SettingKind.ACTION, SettingKind.NAVIGATION -> {
                            add(
                                Material3SettingsItem(
                                    title = { Text(label) },
                                    description = description?.let { d -> { Text(d) } },
                                    enabled = enabled,
                                    onClick = { setting.action?.invoke() },
                                ),
                            )
                        }

                        SettingKind.CHOICE -> {
                            @Suppress("UNCHECKED_CAST")
                            val binding = setting.binding as? SettingBinding<String> ?: return@forEach
                            val sourceValue = binding.read()
                            var value by remember(setting.id, sourceValue) { mutableStateOf(sourceValue) }
                            var expanded by remember(setting.id) { mutableStateOf(false) }
                            add(
                                Material3SettingsItem(
                                    title = { Text(label) },
                                    description =
                                        description?.let { d -> { Text(d) } }
                                            ?: setting.options.firstOrNull { it.id == value }?.let { option ->
                                                { Text(resolver.resolve(option.textKey)) }
                                            },
                                    trailingContent = {
                                        SettingsChevron(
                                            expanded = expanded,
                                            enabled = enabled,
                                            colorScheme = colorScheme,
                                        )
                                    },
                                    enabled = enabled,
                                    onClick = { expanded = !expanded },
                                ),
                            )
                            if (expanded) {
                                setting.options.forEach { option ->
                                    add(
                                        Material3SettingsItem(
                                            title = { Text(resolver.resolve(option.textKey)) },
                                            enabled = enabled,
                                            onClick = {
                                                value = option.id
                                                binding.write(value)
                                                expanded = false
                                            },
                                        ),
                                    )
                                }
                            }
                        }

                        SettingKind.SLIDER -> {
                            val range = setting.range ?: return@forEach

                            @Suppress("UNCHECKED_CAST")
                            val binding = setting.binding as? SettingBinding<Float> ?: return@forEach
                            val sourceValue = binding.read()
                            var value by remember(setting.id, sourceValue) { mutableStateOf(sourceValue) }
                            add(
                                Material3SettingsItem(
                                    title = {
                                        Column {
                                            Text(label, color = colorScheme.onSurface)
                                            Slider(
                                                value = value,
                                                onValueChange = {
                                                    value = it
                                                    binding.write(it)
                                                },
                                                valueRange = range.min..range.max,
                                                enabled = enabled,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    },
                                    enabled = enabled,
                                    onClick = null,
                                ),
                            )
                        }

                        SettingKind.CUSTOM -> {
                            custom(setting)?.let { add(it) }
                        }
                    }
                }
            },
    )
}
