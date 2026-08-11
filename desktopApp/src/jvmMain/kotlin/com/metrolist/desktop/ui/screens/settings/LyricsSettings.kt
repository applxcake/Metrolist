package com.metrolist.desktop.ui.screens.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.LyricsState
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import sh.calvin.reorderable.ReorderableColumn
import kotlin.math.roundToInt

@Composable
fun LyricsSettingsScreen(colorScheme: ColorScheme) {
    val orderKey = Settings.shared.lyricsProviderOrder
    val enabledKey = Settings.shared.lyricsEnabledProviders

    var localOrder by remember { mutableStateOf(LyricsProvider.parseUserOrderFromStoredCsv(orderKey)) }
    var localEnabled by remember {
        mutableStateOf(LyricsProvider.parseEnabledFromStoredCsv(enabledKey))
    }

    LaunchedEffect(orderKey, enabledKey) {
        localOrder = LyricsProvider.parseUserOrderFromStoredCsv(orderKey)
        localEnabled = LyricsProvider.parseEnabledFromStoredCsv(enabledKey)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Lyrics",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            SettingsGroup(
                title = "Lyrics sources",
                colorScheme = colorScheme,
                searchKeywords = listOf("lyrics", "providers", "priority", "reorder"),
            ) {
                var sourcesExpanded by remember { mutableStateOf(false) }

                SettingsExpandableActionRow(
                    title = "Sources",
                    subtitle = "Drag to set priority. Toggle to enable or disable each source.",
                    colorScheme = colorScheme,
                    expanded = sourcesExpanded,
                    onToggle = { sourcesExpanded = !sourcesExpanded },
                ) {
                    ReorderableColumn(
                        list = localOrder,
                        onSettle = { fromIndex, toIndex ->
                            val newMutableList = localOrder.toMutableList()
                            val item = newMutableList.removeAt(fromIndex)
                            newMutableList.add(toIndex, item)
                            localOrder = newMutableList
                            LyricsState.updateLyricsProviderOrder(newMutableList)
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) { _, provider, isDragging ->
                        ReorderableItem {
                            val elevation by animateDpAsState(if (isDragging) 8.dp else 2.dp, tween(200))
                            Surface(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .shadow(elevation, RoundedCornerShape(12.dp)),
                                shape = RoundedCornerShape(12.dp),
                                color =
                                    if (isDragging) {
                                        colorScheme.surfaceContainerHigh
                                    } else {
                                        colorScheme.surfaceContainerLow
                                    },
                            ) {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        MetrolistIcons.Default.DragIndicator,
                                        contentDescription = "Drag to reorder",
                                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier =
                                            Modifier
                                                .size(24.dp)
                                                .draggableHandle(),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = lyricsProviderLabel(provider),
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Switch(
                                        checked = provider in localEnabled,
                                        onCheckedChange = { enabled ->
                                            localEnabled =
                                                if (enabled) {
                                                    localEnabled + provider
                                                } else {
                                                    localEnabled - provider
                                                }
                                            LyricsState.updateLyricsEnabledProviders(localEnabled.toList())
                                        },
                                        thumbContent = {
                                            Icon(
                                                imageVector =
                                                    if (provider in localEnabled) {
                                                        MetrolistIcons.Filled.Check
                                                    } else {
                                                        MetrolistIcons.Filled.Close
                                                    },
                                                contentDescription = null,
                                                modifier = Modifier.size(SwitchDefaults.IconSize),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsGroup(
                title = "Lyrics display",
                colorScheme = colorScheme,
                searchKeywords = listOf("lyrics", "display", "show"),
            ) {
                LyricsDisplayGroupContent(colorScheme)
            }
        }

        item {
            SettingsGroup(
                title = "AI Translation",
                colorScheme = colorScheme,
                searchKeywords =
                    listOf(
                        "ai",
                        "translation",
                        "translate",
                        "lyrics",
                        "model",
                        "api",
                        "deepl",
                        "openai",
                        "openrouter",
                        "anthropic",
                        "gemini",
                        "google",
                    ),
            ) {
                AiTranslationGroupContent(colorScheme)
            }
        }

        item {
            SettingsGroup(
                title = "Romanization",
                colorScheme = colorScheme,
                searchKeywords =
                    listOf(
                        "romanize",
                        "romanization",
                        "transliterate",
                        "japanese",
                        "korean",
                        "chinese",
                        "arabic",
                        "thai",
                        "hindi",
                        "cyrillic",
                    ),
            ) {
                RomanizationGroupContent(colorScheme)
            }
        }
    }
}

// ──────────────────────────────────────────
// AI Translation
// ──────────────────────────────────────────

private val defaultBaseUrls =
    linkedMapOf(
        "OpenRouter" to "https://openrouter.ai/api/v1/chat/completions",
        "OpenAI" to "https://api.openai.com/v1/chat/completions",
        "OpenAI-compatible" to "https://api.openai.com/v1/chat/completions",
        "Anthropic" to "https://api.anthropic.com/v1/messages",
        "Anthropic-compatible" to "https://api.anthropic.com/v1/messages",
        "Gemini" to "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent",
        "Gemini-compatible" to "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent",
        "Perplexity" to "https://api.perplexity.ai/chat/completions",
        "Mistral" to "https://api.mistral.ai/v1/chat/completions",
        "XAi" to "https://api.x.ai/v1/chat/completions",
        "DeepL" to "",
        "DeepL (keyless)" to "",
        "Google Translate" to "",
        "Custom" to "",
    )

private val defaultModels =
    mapOf(
        "OpenRouter" to
            listOf(
                "google/gemini-flash-latest",
                "google/gemini-flash-lite-latest",
                "google/gemini-pro-latest",
                "openai/gpt-5-nano",
                "openai/gpt-4o-mini",
                "anthropic/claude-3.5-haiku",
            ),
        "OpenAI" to listOf("gpt-5-nano", "gpt-4o-mini", "gpt-4o"),
        "OpenAI-compatible" to listOf("gpt-5-nano", "gpt-4o-mini", "gpt-4o"),
        "Anthropic" to listOf("claude-3-5-haiku-latest", "claude-sonnet-4-5", "claude-3-7-sonnet-latest"),
        "Anthropic-compatible" to listOf("claude-3-5-haiku-latest", "claude-sonnet-4-5", "claude-3-7-sonnet-latest"),
        "Gemini" to listOf("gemini-flash-latest", "gemini-flash-lite-latest", "gemini-pro-latest", "gemini-2.0-flash"),
        "Gemini-compatible" to listOf("gemini-flash-latest", "gemini-flash-lite-latest", "gemini-pro-latest", "gemini-2.0-flash"),
        "Perplexity" to listOf("sonar", "sonar-pro"),
        "Mistral" to listOf("mistral-small-latest", "mistral-large-latest"),
        "XAi" to listOf("grok-4-1-fast"),
    )

private val defaultDetectorModels =
    mapOf(
        "OpenRouter" to "google/gemini-flash-latest",
        "OpenAI" to "gpt-5-nano",
        "OpenAI-compatible" to "gpt-5-nano",
        "Anthropic" to "claude-3-5-haiku-latest",
        "Anthropic-compatible" to "claude-3-5-haiku-latest",
        "Gemini" to "gemini-flash-latest",
        "Gemini-compatible" to "gemini-flash-latest",
        "Perplexity" to "sonar",
        "Mistral" to "mistral-small-latest",
        "XAi" to "grok-4-1-fast",
    )

private val targetLanguageCodes =
    listOf(
        "device",
        "en",
        "id",
        "es",
        "fr",
        "de",
        "it",
        "pt",
        "ru",
        "ja",
        "ko",
        "zh",
        "zh-TW",
        "ar",
        "hi",
        "pa",
        "tr",
        "vi",
        "uk",
        "ms",
        "tl",
        "th",
        "pl",
        "nl",
        "sv",
        "el",
        "cs",
        "hu",
        "ro",
        "da",
        "fi",
        "no",
        "he",
        "bn",
        "ta",
        "te",
        "mr",
        "gu",
        "kn",
        "ml",
        "sw",
        "fa",
        "ur",
        "ne",
        "si",
        "km",
        "lo",
        "my",
        "kk",
        "uz",
        "bg",
        "sr",
        "hr",
        "sk",
        "sl",
        "lt",
        "lv",
        "et",
        "sq",
        "mk",
        "hy",
        "ka",
        "az",
    )

private fun isDirectTranslationProvider(provider: String): Boolean = provider == "DeepL (keyless)" || provider == "Google Translate"

private fun localizedLanguageName(code: String): String =
    if (code == "device") {
        "Device language"
    } else {
        runCatching {
            java.util.Locale
                .forLanguageTag(code)
                .getDisplayName(java.util.Locale.getDefault())
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.getDefault()) else it.toString() }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: code
    }

private fun localizedAiProvider(provider: String): String =
    when (provider) {
        "OpenRouter" -> "OpenRouter"
        "OpenAI" -> "OpenAI"
        "OpenAI-compatible" -> "OpenAI-compatible"
        "Anthropic" -> "Anthropic"
        "Anthropic-compatible" -> "Anthropic-compatible"
        "Gemini" -> "Google Gemini"
        "Gemini-compatible" -> "Gemini-compatible"
        "Perplexity" -> "Perplexity"
        "Mistral" -> "Mistral"
        "XAi" -> "xAI (Grok)"
        "DeepL" -> "DeepL"
        "DeepL (keyless)" -> "DeepL (keyless)"
        "Google Translate" -> "Google Translate"
        "Custom" -> "Custom"
        else -> provider
    }

@Composable
private fun ColumnScope.AiTranslationGroupContent(colorScheme: ColorScheme) {
    var enabled by remember { mutableStateOf(Settings.shared.lyricsAiTranslationEnabled) }
    var provider by remember { mutableStateOf(Settings.shared.lyricsAiProvider) }
    var activationMode by remember { mutableStateOf(Settings.shared.lyricsAiActivationMode) }
    var mode by remember { mutableStateOf(Settings.shared.lyricsAiTranslationMode) }
    var language by remember { mutableStateOf(Settings.shared.lyricsAiTargetLanguage) }
    var model by remember { mutableStateOf(Settings.shared.lyricsAiModel) }
    var detectorModel by remember { mutableStateOf(Settings.shared.lyricsAiDetectorModel) }
    var baseUrl by remember { mutableStateOf(Settings.shared.lyricsAiBaseUrl) }
    var apiKey by remember { mutableStateOf(Settings.shared.lyricsAiApiKey) }
    var deepLApiKey by remember { mutableStateOf(Settings.shared.lyricsDeepLApiKey) }
    var deepLFormality by remember { mutableStateOf(Settings.shared.lyricsDeepLFormality) }
    var systemPrompt by remember { mutableStateOf(Settings.shared.lyricsAiSystemPrompt) }

    fun setProvider(value: String) {
        provider = value
        Settings.shared.lyricsAiProvider = value
        val default = defaultBaseUrls[value].orEmpty()
        if (default.isNotBlank()) {
            baseUrl = default
            Settings.shared.lyricsAiBaseUrl = default
        }
        defaultModels[value]?.firstOrNull()?.let {
            model = it
            Settings.shared.lyricsAiModel = it
        }
        defaultDetectorModels[value]?.let {
            detectorModel = it
            Settings.shared.lyricsAiDetectorModel = it
        }
        if (isDirectTranslationProvider(value)) {
            mode = "Literal"
            Settings.shared.lyricsAiTranslationMode = "Literal"
        }
    }

    // Enable toggle
    SettingsToggle(
        title = "Enable AI translation",
        subtitle = "Translate or romanize lyrics using an AI provider.",
        checked = enabled,
        onCheckedChange = {
            enabled = it
            Settings.shared.lyricsAiTranslationEnabled = it
        },
        colorScheme = colorScheme,
    )

    // Activation mode
    var activationExpanded by remember { mutableStateOf(false) }
    SettingsExpandableActionRow(
        title = "Trigger",
        subtitle =
            if (activationMode ==
                "Manual"
            ) {
                "Manual – tap the translate button in the lyrics panel"
            } else {
                "Automatic – translated when lyrics load"
            },
        colorScheme = colorScheme,
        expanded = activationExpanded,
        onToggle = { activationExpanded = !activationExpanded },
        enabled = enabled,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Automatic", "Manual").forEach { value ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                activationMode = value
                                Settings.shared.lyricsAiActivationMode = value
                                activationExpanded = false
                            }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = activationMode == value, onClick = {
                        activationMode = value
                        Settings.shared.lyricsAiActivationMode = value
                        activationExpanded = false
                    })
                    Spacer(Modifier.width(8.dp))
                    Text(value, style = MaterialTheme.typography.bodyLarge, color = colorScheme.onSurface)
                }
            }
        }
    }

    // Translation mode
    var modeExpanded by remember { mutableStateOf(false) }
    SettingsExpandableActionRow(
        title = "Mode",
        subtitle =
            when (mode) {
                "Transcribed" -> "Transcribed – phonetic transliteration into target script"
                else -> "Literal – translate meaning into target language"
            },
        colorScheme = colorScheme,
        expanded = modeExpanded,
        onToggle = { modeExpanded = !modeExpanded },
        enabled = enabled && !isDirectTranslationProvider(provider),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                "Literal" to "Translate meaning into target language",
                "Transcribed" to "Phonetically transliterate into target script",
            ).forEach { (value, desc) ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                mode = value
                                Settings.shared.lyricsAiTranslationMode = value
                                modeExpanded = false
                            }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = mode == value, onClick = {
                        mode = value
                        Settings.shared.lyricsAiTranslationMode = value
                        modeExpanded = false
                    })
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(value, style = MaterialTheme.typography.bodyLarge, color = colorScheme.onSurface)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    // Target language
    var languageDialog by remember { mutableStateOf(false) }
    if (languageDialog) {
        AiLanguagePickerDialog(
            current = language,
            colorScheme = colorScheme,
            onDismiss = { languageDialog = false },
            onSelect = {
                language = it
                Settings.shared.lyricsAiTargetLanguage = it
                languageDialog = false
            },
        )
    }
    SettingsActionRow(
        title = "Target language",
        subtitle = localizedLanguageName(language),
        colorScheme = colorScheme,
        enabled = enabled,
        onClick = { if (enabled) languageDialog = true },
    )

    // Provider
    var providerExpanded by remember { mutableStateOf(false) }
    SettingsExpandableActionRow(
        title = "AI provider",
        subtitle = localizedAiProvider(provider),
        colorScheme = colorScheme,
        expanded = providerExpanded,
        onToggle = { providerExpanded = !providerExpanded },
        enabled = enabled,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            defaultBaseUrls.keys.forEach { value ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                setProvider(value)
                                providerExpanded = false
                            }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = provider == value, onClick = {
                        setProvider(value)
                        providerExpanded = false
                    })
                    Spacer(Modifier.width(8.dp))
                    Text(localizedAiProvider(value), style = MaterialTheme.typography.bodyLarge, color = colorScheme.onSurface)
                }
            }
        }
    }

    // API Key
    var apiKeyDialog by remember { mutableStateOf(false) }
    if (apiKeyDialog) {
        TextInputDialog(
            title = if (provider == "DeepL") "DeepL API key" else "AI API key",
            currentValue = if (provider == "DeepL") deepLApiKey else apiKey,
            placeholder = "Enter API key",
            colorScheme = colorScheme,
            onDismiss = { apiKeyDialog = false },
            onConfirm = {
                if (provider == "DeepL") {
                    deepLApiKey = it
                    Settings.shared.lyricsDeepLApiKey = it
                } else {
                    apiKey = it
                    Settings.shared.lyricsAiApiKey = it
                }
                apiKeyDialog = false
            },
        )
    }
    val currentKey = if (provider == "DeepL") deepLApiKey else apiKey
    SettingsActionRow(
        title = if (provider == "DeepL") "DeepL API key" else "AI API key",
        subtitle = if (currentKey.isBlank()) "Required" else "Configured ✓",
        colorScheme = colorScheme,
        enabled = enabled && !isDirectTranslationProvider(provider),
        onClick = { if (enabled && !isDirectTranslationProvider(provider)) apiKeyDialog = true },
    )

    // Base URL
    var baseUrlDialog by remember { mutableStateOf(false) }
    if (baseUrlDialog) {
        TextInputDialog(
            title = "Base URL / endpoint",
            currentValue = baseUrl,
            placeholder = defaultBaseUrls[provider].orEmpty().ifBlank { "https://..." },
            colorScheme = colorScheme,
            onDismiss = { baseUrlDialog = false },
            onConfirm = {
                baseUrl = it
                Settings.shared.lyricsAiBaseUrl = it
                baseUrlDialog = false
            },
        )
    }
    SettingsActionRow(
        title = "Base URL",
        subtitle = baseUrl.ifBlank { defaultBaseUrls[provider].orEmpty().ifBlank { "Default" } },
        colorScheme = colorScheme,
        enabled = enabled && provider != "DeepL" && !isDirectTranslationProvider(provider),
        onClick = { if (enabled && provider != "DeepL" && !isDirectTranslationProvider(provider)) baseUrlDialog = true },
    )

    // Translation model
    var modelDialog by remember { mutableStateOf(false) }
    if (modelDialog) {
        ModelPickerDialog(
            title = "Translation model",
            currentValue = model,
            suggestions = defaultModels[provider] ?: emptyList(),
            colorScheme = colorScheme,
            onDismiss = { modelDialog = false },
            onConfirm = {
                model = it
                Settings.shared.lyricsAiModel = it
                modelDialog = false
            },
        )
    }
    SettingsActionRow(
        title = "Translation model",
        subtitle = model.ifBlank { "Provider default" },
        colorScheme = colorScheme,
        enabled = enabled && provider != "DeepL" && !isDirectTranslationProvider(provider),
        onClick = { if (enabled && provider != "DeepL" && !isDirectTranslationProvider(provider)) modelDialog = true },
    )

    // Detector model
    var detectorModelDialog by remember { mutableStateOf(false) }
    if (detectorModelDialog) {
        ModelPickerDialog(
            title = "Language detector model",
            currentValue = detectorModel,
            suggestions = defaultModels[provider] ?: emptyList(),
            colorScheme = colorScheme,
            onDismiss = { detectorModelDialog = false },
            onConfirm = {
                detectorModel = it
                Settings.shared.lyricsAiDetectorModel = it
                detectorModelDialog = false
            },
        )
    }
    SettingsActionRow(
        title = "Language detector model",
        subtitle =
            if (activationMode ==
                "Automatic"
            ) {
                detectorModel.ifBlank { "Same as translation model" }
            } else {
                "Only used in Automatic mode"
            },
        colorScheme = colorScheme,
        enabled = enabled && provider != "DeepL" && !isDirectTranslationProvider(provider),
        onClick = { if (enabled && provider != "DeepL" && !isDirectTranslationProvider(provider)) detectorModelDialog = true },
    )

    // DeepL formality
    var formalityExpanded by remember { mutableStateOf(false) }
    SettingsExpandableActionRow(
        title = "DeepL formality",
        subtitle =
            when (deepLFormality) {
                "prefer_more" -> "More formal"
                "prefer_less" -> "Less formal"
                else -> "Default"
            },
        colorScheme = colorScheme,
        expanded = formalityExpanded,
        onToggle = { formalityExpanded = !formalityExpanded },
        enabled = enabled && provider == "DeepL",
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("default" to "Default", "prefer_more" to "More formal", "prefer_less" to "Less formal").forEach { (value, label) ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                deepLFormality = value
                                Settings.shared.lyricsDeepLFormality = value
                                formalityExpanded = false
                            }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = deepLFormality == value, onClick = {
                        deepLFormality = value
                        Settings.shared.lyricsDeepLFormality = value
                        formalityExpanded = false
                    })
                    Spacer(Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.bodyLarge, color = colorScheme.onSurface)
                }
            }
        }
    }

    // System prompt
    var systemPromptDialog by remember { mutableStateOf(false) }
    if (systemPromptDialog) {
        TextInputDialog(
            title = "System prompt",
            currentValue = systemPrompt,
            placeholder = "Leave blank for default prompt",
            multiLine = true,
            colorScheme = colorScheme,
            onDismiss = { systemPromptDialog = false },
            onConfirm = {
                systemPrompt = it
                Settings.shared.lyricsAiSystemPrompt = it
                systemPromptDialog = false
            },
        )
    }
    SettingsActionRow(
        title = "System prompt",
        subtitle = systemPrompt.ifBlank { "Default – instructs the AI to translate song lyrics line by line" },
        colorScheme = colorScheme,
        enabled = enabled && provider != "DeepL" && !isDirectTranslationProvider(provider),
        onClick = { if (enabled && provider != "DeepL" && !isDirectTranslationProvider(provider)) systemPromptDialog = true },
    )
}

// ──────────────────────────────────────────
// Romanization
// ──────────────────────────────────────────

private val defaultRomanizationLanguages =
    linkedMapOf(
        "Japanese" to true,
        "Korean" to true,
        "Chinese" to true,
        "Arabic" to true,
        "Hindi" to true,
        "Punjabi" to true,
        "Thai" to true,
        "Russian" to true,
        "Ukrainian" to true,
        "Serbian" to true,
        "Bulgarian" to true,
        "Belarusian" to true,
        "Kyrgyz" to true,
        "Macedonian" to true,
    )

private fun parseRomanizationLanguages(value: String): Map<String, Boolean> {
    val parsed =
        value
            .split(',')
            .mapNotNull { part ->
                val pieces = part.split(':', limit = 2)
                val language = pieces.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                language to (pieces.getOrNull(1)?.toBooleanStrictOrNull() ?: true)
            }.toMap()
    return defaultRomanizationLanguages.mapValues { (language, defaultValue) -> parsed[language] ?: defaultValue }
}

@Composable
private fun ColumnScope.RomanizationGroupContent(colorScheme: ColorScheme) {
    var enabled by remember { mutableStateOf(Settings.shared.lyricsRomanizationEnabled) }
    var asMain by remember { mutableStateOf(Settings.shared.lyricsRomanizeAsMain) }
    var syllableRomanization by remember { mutableStateOf(Settings.shared.lyricsSyllableRomanizationEnabled) }
    var cyrillicByLine by remember { mutableStateOf(Settings.shared.lyricsRomanizeCyrillicByLine) }
    var languages by remember { mutableStateOf(parseRomanizationLanguages(Settings.shared.lyricsRomanizeLanguages)) }

    fun persistLanguages(value: Map<String, Boolean>) {
        languages = value
        Settings.shared.lyricsRomanizeLanguages = value.entries.joinToString(",") { (lang, checked) -> "$lang:$checked" }
    }

    SettingsToggle(
        title = "Enable romanization",
        subtitle = "Transcribe non-Latin lyrics to Latin script using local algorithms.",
        checked = enabled,
        onCheckedChange = {
            enabled = it
            Settings.shared.lyricsRomanizationEnabled = it
        },
        colorScheme = colorScheme,
    )
    SettingsToggle(
        title = "Show romanization as main lyrics",
        subtitle = "Display romanized text in place of the original lyrics instead of below them.",
        checked = asMain,
        onCheckedChange = {
            asMain = it
            Settings.shared.lyricsRomanizeAsMain = it
        },
        colorScheme = colorScheme,
        enabled = enabled,
    )
    SettingsToggle(
        title = "Syllable romanization under words",
        subtitle = "Show romanization directly underneath each word in word-synced lyrics (Apple Music style).",
        checked = syllableRomanization,
        onCheckedChange = {
            syllableRomanization = it
            Settings.shared.lyricsSyllableRomanizationEnabled = it
        },
        colorScheme = colorScheme,
        enabled = enabled,
    )
    SettingsToggle(
        title = "Detect Cyrillic per line",
        subtitle = "Detect the language of each line independently for mixed-language songs.",
        checked = cyrillicByLine,
        onCheckedChange = {
            cyrillicByLine = it
            Settings.shared.lyricsRomanizeCyrillicByLine = it
        },
        colorScheme = colorScheme,
        enabled = enabled,
    )

    var languagesExpanded by remember { mutableStateOf(false) }
    SettingsExpandableActionRow(
        title = "Languages",
        subtitle = "${languages.values.count { it }} of ${languages.size} enabled",
        colorScheme = colorScheme,
        expanded = languagesExpanded,
        onToggle = { languagesExpanded = !languagesExpanded },
        enabled = enabled,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            languages.forEach { (language, checked) ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                persistLanguages(languages + (language to !checked))
                            }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        language,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = checked,
                        onCheckedChange = { persistLanguages(languages + (language to it)) },
                        thumbContent = {
                            Icon(
                                imageVector = if (checked) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.Close,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize),
                            )
                        },
                    )
                }
            }
        }
    }
}

// ──────────────────────────────────────────
// Shared dialogs
// ──────────────────────────────────────────

@Composable
private fun AiLanguagePickerDialog(
    current: String,
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Target language") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                items(targetLanguageCodes) { code ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelect(code) }
                                .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = current == code, onClick = { onSelect(code) })
                        Spacer(Modifier.width(8.dp))
                        Text(localizedLanguageName(code), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        containerColor = colorScheme.surface,
    )
}

@Composable
private fun ModelPickerDialog(
    title: String,
    currentValue: String,
    suggestions: List<String>,
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(currentValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Model ID") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (suggestions.isNotEmpty()) {
                    Text("Suggestions:", style = MaterialTheme.typography.labelMedium, color = colorScheme.onSurfaceVariant)
                    suggestions.forEach { suggestion ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { text = suggestion }
                                    .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = text == suggestion, onClick = { text = suggestion })
                            Spacer(Modifier.width(8.dp))
                            Text(suggestion, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurface)
                        }
                    }
                }
            }
        },
        containerColor = colorScheme.surface,
    )
}

@Composable
private fun TextInputDialog(
    title: String,
    currentValue: String,
    placeholder: String = "",
    multiLine: Boolean = false,
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(currentValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(placeholder, color = colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = !multiLine,
                minLines = if (multiLine) 3 else 1,
                maxLines = if (multiLine) 8 else 1,
            )
        },
        containerColor = colorScheme.surface,
    )
}

// ──────────────────────────────────────────
// Lyrics Display
// ──────────────────────────────────────────

@Composable
private fun ColumnScope.LyricsDisplayGroupContent(colorScheme: ColorScheme) {
    var textPositionExpanded by remember { mutableStateOf(false) }
    SettingsExpandableActionRow(
        title = "Lyrics text position",
        subtitle =
            when (Settings.shared.lyricsTextPosition.uppercase()) {
                "LEFT" -> "Left"
                "RIGHT" -> "Right"
                else -> "Center"
            },
        colorScheme = colorScheme,
        expanded = textPositionExpanded,
        onToggle = { textPositionExpanded = !textPositionExpanded },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("LEFT", "CENTER", "RIGHT").forEach { value ->
                val label =
                    when (value) {
                        "LEFT" -> "Left"
                        "RIGHT" -> "Right"
                        else -> "Center"
                    }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                Settings.shared.lyricsTextPosition = value
                                textPositionExpanded = false
                            }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = Settings.shared.lyricsTextPosition.uppercase() == value,
                        onClick = {
                            Settings.shared.lyricsTextPosition = value
                            textPositionExpanded = false
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colorScheme.onSurface,
                    )
                }
            }
        }
    }
    SettingsToggle(
        title = "Respect agent positioning",
        subtitle =
            "When on, first agent is left and second is right. When off, both agents follow the lyrics text position.",
        checked = Settings.shared.respectAgentPositioning,
        onCheckedChange = { Settings.shared.respectAgentPositioning = it },
        colorScheme = colorScheme,
    )
    SettingsToggle(
        title = "Change lyrics on tap",
        subtitle = "When on, tapping a line seeks to the start of that line. When off, taps do nothing.",
        checked = Settings.shared.lyricsClickToSeek,
        onCheckedChange = { Settings.shared.lyricsClickToSeek = it },
        colorScheme = colorScheme,
    )
    SettingsToggle(
        title = "Auto-scroll lyrics",
        subtitle = "Scroll synced lyrics automatically with playback.",
        checked = Settings.shared.lyricsAutoScroll,
        onCheckedChange = { Settings.shared.lyricsAutoScroll = it },
        colorScheme = colorScheme,
    )
    SettingsToggle(
        title = "Show lyrics on player",
        subtitle = "Show the active lyric line below the album art.",
        checked = Settings.shared.showLyricsOnPlayer,
        onCheckedChange = { Settings.shared.showLyricsOnPlayer = it },
        colorScheme = colorScheme,
    )
    AnimationStyleSelector(colorScheme)
    TextSizeSelector(colorScheme)
    LineSpacingSelector(colorScheme)
}

@Composable
private fun AnimationStyleSelector(colorScheme: ColorScheme) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf("Apple", "Expressive", "Simple", "None")
    val currentStyle =
        com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle
            .fromString(Settings.shared.lyricsAnimationStyle)
    val labels =
        mapOf(
            "Apple" to "Apple Music",
            "Expressive" to "Expressive",
            "Simple" to "Simple",
            "None" to "None",
        )

    SettingsExpandableActionRow(
        title = "Word-by-word animation style",
        subtitle = labels[currentStyle.id] ?: currentStyle.id,
        colorScheme = colorScheme,
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { value ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                Settings.shared.lyricsAnimationStyle = value
                                expanded = false
                            }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = currentStyle.id == value,
                        onClick = {
                            Settings.shared.lyricsAnimationStyle = value
                            expanded = false
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        labels[value] ?: value,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun TextSizeSelector(colorScheme: ColorScheme) {
    var showDialog by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(Settings.shared.lyricsTextSize) }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    Settings.shared.lyricsTextSize = sliderValue
                    showDialog = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel")
                }
            },
            title = { Text("Lyrics text size") },
            text = {
                Column {
                    Text(
                        "${sliderValue.roundToInt()}sp",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                    Slider(
                        value = sliderValue,
                        onValueChange = { sliderValue = it },
                        valueRange = 10f..40f,
                        steps = 30,
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            SliderDefaults.colors(
                                thumbColor = colorScheme.primary,
                                activeTrackColor = colorScheme.primary,
                                inactiveTrackColor = colorScheme.outline,
                            ),
                    )
                }
            },
            containerColor = colorScheme.surface,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().clickable { showDialog = true }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Lyrics text size",
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
            Text(
                "${Settings.shared.lyricsTextSize.roundToInt()}sp",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LineSpacingSelector(colorScheme: ColorScheme) {
    var showDialog by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(Settings.shared.lyricsLineSpacing * 10f) }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    Settings.shared.lyricsLineSpacing = sliderValue / 10f
                    showDialog = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel")
                }
            },
            title = { Text("Lyrics line spacing") },
            text = {
                Column {
                    Text(
                        "%.1fx".format(sliderValue / 10f),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                    Slider(
                        value = sliderValue,
                        onValueChange = { sliderValue = it },
                        valueRange = 10f..25f,
                        steps = 15,
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            SliderDefaults.colors(
                                thumbColor = colorScheme.primary,
                                activeTrackColor = colorScheme.primary,
                                inactiveTrackColor = colorScheme.outline,
                            ),
                    )
                }
            },
            containerColor = colorScheme.surface,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().clickable { showDialog = true }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Lyrics line spacing",
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
            Text(
                "%.1fx".format(Settings.shared.lyricsLineSpacing),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}
