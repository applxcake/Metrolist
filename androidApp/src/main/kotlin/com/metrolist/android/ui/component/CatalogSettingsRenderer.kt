package com.metrolist.android.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.android.ui.screens.settings.IntegerChooserSettingsItem
import com.metrolist.android.ui.screens.settings.ListChooserSettingsItem
import com.metrolist.android.ui.screens.settings.NavigationSettingsItem
import com.metrolist.android.ui.screens.settings.SettingsSubScreenItem
import com.metrolist.android.ui.screens.settings.SwitchSettingsItem
import com.metrolist.shared.settings.catalog.CatalogContext
import com.metrolist.shared.settings.catalog.CatalogSetting
import com.metrolist.shared.settings.catalog.CatalogTextResolver
import com.metrolist.shared.settings.catalog.SettingBinding
import com.metrolist.shared.settings.catalog.SettingKind

@Composable
fun catalogSettingsItems(
    settings: List<CatalogSetting>,
    resolver: CatalogTextResolver,
    context: CatalogContext = CatalogContext(),
    custom: @Composable (CatalogSetting) -> SettingsSubScreenItem? = { null },
): List<SettingsSubScreenItem> =
    settings.mapNotNull { setting ->
        if (!setting.visibleWhen(context)) return@mapNotNull null
        val title = resolver.resolve(setting.textKey)
        val description = setting.descriptionKey?.let(resolver::resolve)
        val enabled = setting.enabledWhen(context)
        when (setting.kind) {
            SettingKind.SWITCH -> {
                val binding = setting.binding ?: return@mapNotNull null

                @Suppress("UNCHECKED_CAST")
                val typed = binding as SettingBinding<Boolean>
                val sourceValue = typed.read()
                var value by remember(setting.id, sourceValue) { mutableStateOf(sourceValue) }
                SwitchSettingsItem(title, description, value, { next ->
                    value = next
                    typed.write(next)
                }, enabled)
            }

            SettingKind.ACTION -> {
                SettingsSubScreenItem(title, description, enabled = enabled, onClick = { setting.action?.invoke() })
            }

            SettingKind.NAVIGATION -> {
                NavigationSettingsItem(title, description, enabled = enabled, onClick = { setting.action?.invoke() })
            }

            SettingKind.CHOICE -> {
                val binding = setting.binding ?: return@mapNotNull null
                val options = setting.options

                @Suppress("UNCHECKED_CAST")
                val typed = binding as SettingBinding<String>
                val sourceValue = typed.read()
                val selected = options.firstOrNull { it.id == sourceValue } ?: options.firstOrNull() ?: return@mapNotNull null
                var value by remember(setting.id, sourceValue) { mutableStateOf(sourceValue) }
                ListChooserSettingsItem(
                    title = title,
                    description = description,
                    options = options,
                    selectedOption = options.firstOrNull { it.id == value } ?: selected,
                    optionToString = { resolver.resolve(it.textKey) },
                    enabled = enabled,
                    onOptionSelected = {
                        value = it.id
                        typed.write(it.id)
                    },
                )
            }

            SettingKind.SLIDER -> {
                val binding = setting.binding ?: return@mapNotNull null
                val range = setting.range ?: return@mapNotNull null

                @Suppress("UNCHECKED_CAST")
                val typed = binding as SettingBinding<Float>
                val sourceValue = typed.read()
                var value by remember(setting.id, sourceValue) { mutableStateOf(sourceValue) }
                IntegerChooserSettingsItem(
                    title = title,
                    description = description,
                    value = value.toInt(),
                    valueRange = range.min..range.max,
                    steps = ((range.max - range.min) / range.step).toInt().coerceAtLeast(1) - 1,
                    isPercentage = false,
                    enabled = enabled,
                    onValueChange = {
                        value = it.toFloat()
                        typed.write(value)
                    },
                )
            }

            SettingKind.CUSTOM -> {
                custom(setting)
            }
        }
    }
