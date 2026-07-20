/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.shared.settings.Settings

@Composable
fun LyricsAiTranslationSettingsScreen(onNavigateBack: () -> Unit) {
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
    }

    SettingsSubScreen(
        title = stringResource(R.string.settings_ai_lyrics_translation),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = "Runtime",
            items = listOf(
                SwitchSettingsItem(
                    title = "Enable AI translation",
                    description = "Uses cached translations first and coalesces duplicate background requests.",
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        Settings.shared.lyricsAiTranslationEnabled = it
                    },
                ),
                ListChooserSettingsItem(
                    title = "Trigger",
                    description = if (activationMode == "Manual") "Use the lyrics menu switch per track" else "Detect language, then translate only when needed",
                    options = listOf("Automatic", "Manual"),
                    selectedOption = activationMode,
                    optionToString = { it },
                    onOptionSelected = {
                        activationMode = it
                        Settings.shared.lyricsAiActivationMode = it
                    },
                ),
                ListChooserSettingsItem(
                    title = "Mode",
                    options = listOf("Literal", "Transcribed", "Romanized"),
                    selectedOption = mode,
                    optionToString = { it },
                    onOptionSelected = {
                        mode = it
                        Settings.shared.lyricsAiTranslationMode = it
                    },
                ),
                ListChooserSettingsItem(
                    title = "Target language",
                    description = languageNames[language] ?: language,
                    options = languageNames.keys.toList(),
                    selectedOption = language,
                    optionToString = { languageNames[it] ?: it },
                    onOptionSelected = {
                        language = it
                        Settings.shared.lyricsAiTargetLanguage = it
                    },
                ),
            ),
        )

        SettingsSubScreenGroup(
            title = "Provider",
            items = listOf(
                ListChooserSettingsItem(
                    title = "Provider",
                    options = defaultBaseUrls.keys.toList(),
                    selectedOption = provider,
                    optionToString = { it },
                    onOptionSelected = ::setProvider,
                ),
                TextInputSettingsItem(
                    title = if (provider == "DeepL") "DeepL API key" else "AI API key",
                    description = if ((if (provider == "DeepL") deepLApiKey else apiKey).isBlank()) "Required" else "Configured",
                    label = "API key",
                    currentValue = if (provider == "DeepL") deepLApiKey else apiKey,
                    onValueChange = {
                        if (provider == "DeepL") {
                            deepLApiKey = it
                            Settings.shared.lyricsDeepLApiKey = it
                        } else {
                            apiKey = it
                            Settings.shared.lyricsAiApiKey = it
                        }
                    },
                ),
                TextInputSettingsItem(
                    title = "Base URL",
                    description = baseUrl,
                    label = "Endpoint URL",
                    currentValue = baseUrl,
                    enabled = provider != "DeepL",
                    placeholder = defaultBaseUrls[provider].orEmpty(),
                    onValueChange = {
                        baseUrl = it
                        Settings.shared.lyricsAiBaseUrl = it
                    },
                ),
                ListChooserSettingsItem(
                    title = "Recommended model",
                    description = model.ifBlank { "Provider default" },
                    options = modelOptionsFor(provider, model),
                    selectedOption = model.takeIf { it in modelOptionsFor(provider, model) } ?: "Custom",
                    optionToString = { it },
                    enabled = provider != "DeepL",
                    onOptionSelected = {
                        if (it != "Custom") {
                            model = it
                            Settings.shared.lyricsAiModel = it
                        }
                    },
                ),
                TextInputSettingsItem(
                    title = "Model",
                    description = model.ifBlank { "Provider default" },
                    label = "Model",
                    currentValue = model,
                    enabled = provider != "DeepL",
                    onValueChange = {
                        model = it
                        Settings.shared.lyricsAiModel = it
                    },
                ),
                TextInputSettingsItem(
                    title = "Detector model",
                    description = if (activationMode == "Automatic") detectorModel.ifBlank { "Same provider default" } else "Used only in automatic mode",
                    label = "Cheap language detector model",
                    currentValue = detectorModel,
                    enabled = provider != "DeepL",
                    placeholder = defaultDetectorModels[provider],
                    onValueChange = {
                        detectorModel = it
                        Settings.shared.lyricsAiDetectorModel = it
                    },
                ),
                ListChooserSettingsItem(
                    title = "DeepL formality",
                    options = listOf("default", "prefer_more", "prefer_less"),
                    selectedOption = deepLFormality,
                    optionToString = { it },
                    enabled = provider == "DeepL",
                    onOptionSelected = {
                        deepLFormality = it
                        Settings.shared.lyricsDeepLFormality = it
                    },
                ),
            ),
        )

        SettingsSubScreenGroup(
            title = "Prompt",
            description = "Optional. Use {lineCount} when you need the exact input line count in your prompt.",
        ) {
            TextInputSettingsItem(
                title = "System prompt",
                description = systemPrompt.ifBlank { "Default precise JSON-array prompt" },
                label = "Prompt",
                currentValue = systemPrompt,
                onValueChange = {
                    systemPrompt = it
                    Settings.shared.lyricsAiSystemPrompt = it
                },
            ).let { SettingsSubScreenItemRow(it, isFirst = true, isLast = true) }
        }
    }
}

@Composable
fun LyricsRomanizationSettingsScreen(onNavigateBack: () -> Unit) {
    var enabled by remember { mutableStateOf(Settings.shared.lyricsRomanizationEnabled) }
    var asMain by remember { mutableStateOf(Settings.shared.lyricsRomanizeAsMain) }
    var cyrillicByLine by remember { mutableStateOf(Settings.shared.lyricsRomanizeCyrillicByLine) }
    var languages by remember { mutableStateOf(parseRomanizationLanguages(Settings.shared.lyricsRomanizeLanguages)) }

    fun persistLanguages(value: Map<String, Boolean>) {
        languages = value
        Settings.shared.lyricsRomanizeLanguages = value.entries.joinToString(",") { (language, checked) -> "$language:$checked" }
    }

    SettingsSubScreen(
        title = stringResource(R.string.lyrics_romanize_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = "Display",
            items = listOf(
                SwitchSettingsItem(
                    title = "Romanize lyrics",
                    description = "Adds local romanization below matching lyric lines without network calls.",
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        Settings.shared.lyricsRomanizationEnabled = it
                    },
                ),
                SwitchSettingsItem(
                    title = "Use romanization as main line",
                    description = "Shows the original line underneath. Word-level highlighting remains on original text only.",
                    checked = asMain,
                    onCheckedChange = {
                        asMain = it
                        Settings.shared.lyricsRomanizeAsMain = it
                    },
                ),
                SwitchSettingsItem(
                    title = "Detect Cyrillic per line",
                    description = "Useful for songs mixing several Cyrillic languages.",
                    checked = cyrillicByLine,
                    onCheckedChange = {
                        cyrillicByLine = it
                        Settings.shared.lyricsRomanizeCyrillicByLine = it
                    },
                ),
            ),
        )

        SettingsSubScreenGroup(
            title = "Languages",
            description = "Chinese kanji-only lines need AI romanization mode for accurate pinyin.",
        ) {
            languages.forEach { (language, checked) ->
                SwitchSettingsItem(
                    title = language,
                    checked = checked,
                    onCheckedChange = { persistLanguages(languages + (language to it)) },
                ).let { SettingsSubScreenItemRow(it, isFirst = language == languages.keys.first(), isLast = language == languages.keys.last()) }
            }
        }
    }
}

private val defaultBaseUrls = linkedMapOf(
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
    "Custom" to "",
)

private val defaultModels = mapOf(
    "OpenRouter" to listOf("google/gemini-2.5-flash-lite", "openai/gpt-5-nano", "openai/gpt-4o-mini", "anthropic/claude-3.5-haiku"),
    "OpenAI" to listOf("gpt-5-nano", "gpt-4o-mini", "gpt-4o"),
    "OpenAI-compatible" to listOf("gpt-5-nano", "gpt-4o-mini", "gpt-4o"),
    "Anthropic" to listOf("claude-3-5-haiku-latest", "claude-sonnet-4-5", "claude-3-7-sonnet-latest"),
    "Anthropic-compatible" to listOf("claude-3-5-haiku-latest", "claude-sonnet-4-5", "claude-3-7-sonnet-latest"),
    "Gemini" to listOf("gemini-2.5-flash-lite", "gemini-2.5-flash", "gemini-2.0-flash"),
    "Gemini-compatible" to listOf("gemini-2.5-flash-lite", "gemini-2.5-flash", "gemini-2.0-flash"),
    "Perplexity" to listOf("sonar", "sonar-pro"),
    "Mistral" to listOf("mistral-small-latest", "mistral-large-latest"),
    "XAi" to listOf("grok-4-1-fast"),
)

private val defaultDetectorModels = mapOf(
    "OpenRouter" to "google/gemini-2.5-flash-lite",
    "OpenAI" to "gpt-5-nano",
    "OpenAI-compatible" to "gpt-5-nano",
    "Anthropic" to "claude-3-5-haiku-latest",
    "Anthropic-compatible" to "claude-3-5-haiku-latest",
    "Gemini" to "gemini-2.5-flash-lite",
    "Gemini-compatible" to "gemini-2.5-flash-lite",
    "Perplexity" to "sonar",
    "Mistral" to "mistral-small-latest",
    "XAi" to "grok-4-1-fast",
)

private fun modelOptionsFor(provider: String, currentModel: String): List<String> =
    buildList {
        addAll(defaultModels[provider].orEmpty())
        if (currentModel.isNotBlank() && currentModel !in this) add(currentModel)
        add("Custom")
    }.distinct()

private val languageNames = linkedMapOf(
    "en" to "English",
    "es" to "Spanish",
    "fr" to "French",
    "de" to "German",
    "it" to "Italian",
    "pt" to "Portuguese",
    "ru" to "Russian",
    "ja" to "Japanese",
    "ko" to "Korean",
    "zh" to "Chinese",
    "ar" to "Arabic",
    "hi" to "Hindi",
    "pa" to "Punjabi",
    "tr" to "Turkish",
    "vi" to "Vietnamese",
    "uk" to "Ukrainian",
)

private val defaultRomanizationLanguages = linkedMapOf(
    "Japanese" to true,
    "Korean" to true,
    "Chinese" to true,
    "Hindi" to true,
    "Punjabi" to true,
    "Russian" to true,
    "Ukrainian" to true,
    "Serbian" to true,
    "Bulgarian" to true,
    "Belarusian" to true,
    "Kyrgyz" to true,
    "Macedonian" to true,
)

private fun parseRomanizationLanguages(value: String): Map<String, Boolean> {
    val parsed = value.split(',').mapNotNull { part ->
        val pieces = part.split(':', limit = 2)
        val language = pieces.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        language to (pieces.getOrNull(1)?.toBooleanStrictOrNull() ?: true)
    }.toMap()
    return defaultRomanizationLanguages.mapValues { (language, defaultValue) -> parsed[language] ?: defaultValue }
}
