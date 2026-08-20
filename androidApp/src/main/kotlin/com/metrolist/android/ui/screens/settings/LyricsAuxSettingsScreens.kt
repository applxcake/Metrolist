/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.android.playback.RomanizerDownloadManager
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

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
        if (isDirectTranslationProvider(value)) {
            mode = "Literal"
            Settings.shared.lyricsAiTranslationMode = "Literal"
        }
    }

    SettingsSubScreen(
        title = stringResource(R.string.settings_ai_lyrics_translation),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.ai_runtime),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.ai_translation_enable),
                        description = stringResource(R.string.ai_translation_enable_description),
                        checked = enabled,
                        onCheckedChange = {
                            enabled = it
                            Settings.shared.lyricsAiTranslationEnabled = it
                        },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.ai_translation_trigger),
                        description =
                            stringResource(
                                if (activationMode == "Manual") {
                                    R.string.ai_translation_trigger_manual_description
                                } else {
                                    R.string.ai_translation_trigger_automatic_description
                                },
                            ),
                        options = listOf("Automatic", "Manual"),
                        selectedOption = activationMode,
                        optionToString = {
                            stringResource(if (it == "Manual") R.string.manual else R.string.automatic)
                        },
                        onOptionSelected = {
                            activationMode = it
                            Settings.shared.lyricsAiActivationMode = it
                        },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.mode),
                        options = listOf("Literal", "Transcribed"),
                        selectedOption = mode.takeIf { it in listOf("Literal", "Transcribed") } ?: "Literal",
                        enabled = !isDirectTranslationProvider(provider),
                        optionToString = {
                            stringResource(
                                when (it) {
                                    "Transcribed" -> R.string.ai_translation_mode_transcribed
                                    else -> R.string.ai_translation_mode_literal
                                },
                            )
                        },
                        onOptionSelected = {
                            mode = it
                            Settings.shared.lyricsAiTranslationMode = it
                        },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.ai_target_language),
                        description = localizedLanguageName(language),
                        options = targetLanguageCodes,
                        selectedOption = language,
                        optionToString = { localizedLanguageName(it) },
                        onOptionSelected = {
                            language = it
                            Settings.shared.lyricsAiTargetLanguage = it
                        },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.ai_provider),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.ai_provider),
                        options = defaultBaseUrls.keys.toList(),
                        selectedOption = provider,
                        optionToString = { localizedAiProvider(it) },
                        onOptionSelected = ::setProvider,
                    ),
                    TextInputSettingsItem(
                        title = stringResource(if (provider == "DeepL") R.string.deepl_api_key else R.string.ai_api_key_label),
                        description =
                            stringResource(
                                if ((
                                        if (provider ==
                                            "DeepL"
                                        ) {
                                            deepLApiKey
                                        } else {
                                            apiKey
                                        }
                                    ).isBlank()
                                ) {
                                    R.string.required
                                } else {
                                    R.string.configured
                                },
                            ),
                        label = stringResource(R.string.api_key),
                        currentValue = if (provider == "DeepL") deepLApiKey else apiKey,
                        enabled = !isDirectTranslationProvider(provider),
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
                        title = stringResource(R.string.ai_base_url),
                        description = baseUrl,
                        label = stringResource(R.string.endpoint_url),
                        currentValue = baseUrl,
                        enabled = provider != "DeepL" && !isDirectTranslationProvider(provider),
                        placeholder = defaultBaseUrls[provider].orEmpty(),
                        onValueChange = {
                            baseUrl = it
                            Settings.shared.lyricsAiBaseUrl = it
                        },
                    ),
                    TextInputSettingsItem(
                        title = stringResource(R.string.ai_translation_model),
                        description = model.ifBlank { stringResource(R.string.ai_provider_default) },
                        label = stringResource(R.string.ai_translation_model),
                        currentValue = model,
                        enabled = provider != "DeepL" && !isDirectTranslationProvider(provider),
                        onValueChange = {
                            model = it
                            Settings.shared.lyricsAiModel = it
                        },
                    ),
                    TextInputSettingsItem(
                        title = stringResource(R.string.ai_judge_detector_model),
                        description =
                            if (activationMode == "Automatic") {
                                detectorModel.ifBlank { stringResource(R.string.ai_same_provider_default) }
                            } else {
                                stringResource(R.string.ai_detector_model_automatic_only)
                            },
                        label = stringResource(R.string.ai_judge_detector_model),
                        currentValue = detectorModel,
                        enabled = provider != "DeepL" && !isDirectTranslationProvider(provider),
                        placeholder = defaultDetectorModels[provider],
                        onValueChange = {
                            detectorModel = it
                            Settings.shared.lyricsAiDetectorModel = it
                        },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.ai_deepl_formality),
                        options = listOf("default", "prefer_more", "prefer_less"),
                        selectedOption = deepLFormality,
                        optionToString = {
                            stringResource(
                                when (it) {
                                    "prefer_more" -> R.string.ai_deepl_formality_more
                                    "prefer_less" -> R.string.ai_deepl_formality_less
                                    else -> R.string.ai_deepl_formality_default
                                },
                            )
                        },
                        enabled = provider == "DeepL",
                        onOptionSelected = {
                            deepLFormality = it
                            Settings.shared.lyricsDeepLFormality = it
                        },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.ai_prompt),
            description = stringResource(R.string.ai_prompt_line_count_description),
        ) {
            TextInputSettingsItem(
                title = stringResource(R.string.ai_system_prompt_label),
                description = systemPrompt.ifBlank { stringResource(R.string.ai_default_json_array_prompt) },
                label = stringResource(R.string.ai_prompt),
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
    val romanizerDownloadManager: RomanizerDownloadManager = koinInject()
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(Settings.shared.lyricsRomanizationEnabled) }
    var asMain by remember { mutableStateOf(Settings.shared.lyricsRomanizeAsMain) }
    var syllableRomanization by remember { mutableStateOf(Settings.shared.lyricsSyllableRomanizationEnabled) }
    var cyrillicByLine by remember { mutableStateOf(Settings.shared.lyricsRomanizeCyrillicByLine) }
    var languages by remember { mutableStateOf(parseRomanizationLanguages(Settings.shared.lyricsRomanizeLanguages)) }

    var isInstalled by remember { mutableStateOf(romanizerDownloadManager.isInstalled()) }
    var downloadStatus by remember { mutableStateOf<RomanizerDownloadManager.DownloadStatus?>(null) }

    fun persistLanguages(value: Map<String, Boolean>) {
        languages = value
        Settings.shared.lyricsRomanizeLanguages = value.entries.joinToString(",") { (language, checked) -> "$language:$checked" }
    }

    SettingsSubScreen(
        title = stringResource(R.string.lyrics_romanize_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.lyrics_romanization_display),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.lyrics_romanization_enable),
                        description = stringResource(R.string.lyrics_romanization_enable_description),
                        checked = enabled,
                        onCheckedChange = {
                            enabled = it
                            Settings.shared.lyricsRomanizationEnabled = it
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.lyrics_romanize_as_main),
                        description = stringResource(R.string.lyrics_romanization_as_main_description),
                        checked = asMain,
                        onCheckedChange = {
                            asMain = it
                            Settings.shared.lyricsRomanizeAsMain = it
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.lyrics_romanization_syllable_title),
                        description = stringResource(R.string.lyrics_romanization_syllable_description),
                        checked = syllableRomanization,
                        onCheckedChange = {
                            syllableRomanization = it
                            Settings.shared.lyricsSyllableRomanizationEnabled = it
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.lyrics_romanization_detect_cyrillic_per_line),
                        description = stringResource(R.string.lyrics_romanization_detect_cyrillic_per_line_description),
                        checked = cyrillicByLine,
                        onCheckedChange = {
                            cyrillicByLine = it
                            Settings.shared.lyricsRomanizeCyrillicByLine = it
                        },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.offline_content),
        ) {
            val statusText =
                when (val status = downloadStatus) {
                    is RomanizerDownloadManager.DownloadStatus.Downloading -> {
                        stringResource(
                            R.string.romanizer_downloading,
                            status.progress,
                        )
                    }

                    is RomanizerDownloadManager.DownloadStatus.Installed -> {
                        stringResource(R.string.romanizer_installed)
                    }

                    is RomanizerDownloadManager.DownloadStatus.Failed -> {
                        "Failed to download"
                    }

                    else -> {
                        if (isInstalled) stringResource(R.string.romanizer_installed) else stringResource(R.string.action_download)
                    }
                }

            ClickableSettingsItem(
                title = stringResource(R.string.romanizer_feature_name),
                description = stringResource(R.string.romanizer_download_description),
                enabled = !isInstalled && downloadStatus !is RomanizerDownloadManager.DownloadStatus.Downloading,
                onClick = {
                    scope.launch {
                        romanizerDownloadManager.download().collect {
                            downloadStatus = it
                            if (it is RomanizerDownloadManager.DownloadStatus.Installed) {
                                isInstalled = true
                            }
                        }
                    }
                },
                trailingContent = {
                    androidx.compose.material3.Text(
                        text = statusText,
                        style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                    )
                },
            ).let { SettingsSubScreenItemRow(it, isFirst = true, isLast = true) }
        }

        SettingsSubScreenGroup(
            title = stringResource(R.string.languages),
            description = stringResource(R.string.lyrics_romanization_languages_description),
        ) {
            languages.forEach { (language, checked) ->
                SwitchSettingsItem(
                    title = localizedRomanizationLanguage(language),
                    checked = checked,
                    onCheckedChange = { persistLanguages(languages + (language to it)) },
                ).let {
                    SettingsSubScreenItemRow(
                        it,
                        isFirst = language == languages.keys.first(),
                        isLast =
                            language == languages.keys.last(),
                    )
                }
            }
        }
    }
}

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

private fun isDirectTranslationProvider(provider: String): Boolean = provider == "DeepL (keyless)" || provider == "Google Translate"

@Composable
private fun localizedAiProvider(provider: String): String =
    when (provider) {
        "OpenRouter" -> stringResource(R.string.brand_openrouter)
        "OpenAI" -> stringResource(R.string.brand_openai)
        "OpenAI-compatible" -> stringResource(R.string.ai_provider_compatible, stringResource(R.string.brand_openai))
        "Anthropic" -> stringResource(R.string.brand_anthropic)
        "Anthropic-compatible" -> stringResource(R.string.ai_provider_compatible, stringResource(R.string.brand_anthropic))
        "Gemini" -> stringResource(R.string.brand_gemini)
        "Gemini-compatible" -> stringResource(R.string.ai_provider_compatible, stringResource(R.string.brand_gemini))
        "Perplexity" -> stringResource(R.string.brand_perplexity)
        "Mistral" -> stringResource(R.string.brand_mistral)
        "XAi" -> stringResource(R.string.brand_xai)
        "DeepL" -> stringResource(R.string.brand_deepl)
        "DeepL (keyless)" -> stringResource(R.string.ai_provider_keyless, stringResource(R.string.brand_deepl))
        "Google Translate" -> stringResource(R.string.brand_google_translate)
        "Local" -> stringResource(R.string.ai_provider_built_in_local)
        "Custom" -> stringResource(R.string.sleep_timer_custom)
        else -> provider
    }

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

private val targetLanguageCodes: List<String> =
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

private val languageNames: LinkedHashMap<String, Int> =
    linkedMapOf(
        "en" to R.string.language_english,
        "es" to R.string.language_spanish,
        "fr" to R.string.language_french,
        "de" to R.string.language_german,
        "it" to R.string.language_italian,
        "pt" to R.string.language_portuguese,
        "ru" to R.string.language_russian,
        "ja" to R.string.language_japanese,
        "ko" to R.string.language_korean,
        "zh" to R.string.language_chinese,
        "ar" to R.string.language_arabic,
        "hi" to R.string.language_hindi,
        "pa" to R.string.language_punjabi,
        "tr" to R.string.language_turkish,
        "vi" to R.string.language_vietnamese,
        "uk" to R.string.language_ukrainian,
    )

@Composable
private fun localizedLanguageName(code: String): String =
    if (code == "device") {
        stringResource(R.string.device_language)
    } else {
        languageNames[code]?.let { stringResource(it) }
            ?: runCatching {
                java.util.Locale.forLanguageTag(code).getDisplayName(java.util.Locale.getDefault()).replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(java.util.Locale.getDefault()) else it.toString()
                }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: code
    }

@Composable
private fun localizedRomanizationLanguage(language: String): String =
    stringResource(
        when (language) {
            "Japanese" -> R.string.language_japanese
            "Korean" -> R.string.language_korean
            "Chinese" -> R.string.language_chinese
            "Arabic" -> R.string.language_arabic
            "Hindi" -> R.string.language_hindi
            "Punjabi" -> R.string.language_punjabi
            "Thai" -> R.string.language_thai
            "Russian" -> R.string.language_russian
            "Ukrainian" -> R.string.language_ukrainian
            "Serbian" -> R.string.language_serbian
            "Bulgarian" -> R.string.language_bulgarian
            "Belarusian" -> R.string.language_belarusian
            "Kyrgyz" -> R.string.language_kyrgyz
            else -> R.string.language_macedonian
        },
    )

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
