package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
    custom: @Composable (CatalogSetting) -> Unit = {},
) {
    SettingsGroup(title = title, colorScheme = colorScheme, searchKeywords = settings.flatMap { it.keywords }) {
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
                    SettingsToggle(label, description, value, { next ->
                        value = next
                        typed.write(next)
                    }, colorScheme, enabled)
                }

                SettingKind.ACTION, SettingKind.NAVIGATION -> {
                    SettingsActionRow(label, description.orEmpty(), colorScheme, enabled) { setting.action?.invoke() }
                }

                SettingKind.CHOICE -> {
                    CatalogChoiceRow(setting, label, description, resolver, colorScheme, enabled)
                }

                SettingKind.SLIDER -> {
                    CatalogSliderRow(setting, label, resolver, colorScheme, enabled)
                }

                SettingKind.CUSTOM -> {
                    custom(setting)
                }
            }
        }
    }
}

@Composable
private fun CatalogChoiceRow(
    setting: CatalogSetting,
    label: String,
    description: String?,
    resolver: CatalogTextResolver,
    colorScheme: ColorScheme,
    enabled: Boolean,
) {
    var expanded by remember(setting.id) { mutableStateOf(false) }

    @Suppress("UNCHECKED_CAST")
    val binding = setting.binding as? SettingBinding<String> ?: return
    val sourceValue = binding.read()
    var value by remember(setting.id, sourceValue) { mutableStateOf(sourceValue) }
    SettingsExpandableActionRow(
        title = label,
        subtitle =
            description ?: setting.options
                .firstOrNull {
                    it.id == value
                }?.let { resolver.resolve(it.textKey) },
        colorScheme = colorScheme,
        expanded = expanded,
        onToggle = {
            expanded =
                !expanded
        },
        enabled = enabled,
    ) {
        setting.options.forEach { option ->
            SettingsActionRow(resolver.resolve(option.textKey), null.orEmpty(), colorScheme, enabled) {
                value = option.id
                binding.write(value)
                expanded =
                    false
            }
        }
    }
}

@Composable
private fun CatalogSliderRow(
    setting: CatalogSetting,
    label: String,
    resolver: CatalogTextResolver,
    colorScheme: ColorScheme,
    enabled: Boolean,
) {
    val range = setting.range ?: return

    @Suppress("UNCHECKED_CAST")
    val binding = setting.binding as? SettingBinding<Float> ?: return
    val sourceValue = binding.read()
    var value by remember(setting.id, sourceValue) { mutableStateOf(sourceValue) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        androidx.compose.material3.Text(label, color = colorScheme.onSurface)
        androidx.compose.material3.Slider(
            value = value,
            onValueChange = {
                value = it
                binding.write(it)
            },
            valueRange =
                range.min..range.max,
            enabled = enabled,
        )
    }
}
