/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlin.math.roundToInt

private val lyricsAiBaseUrls =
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

private val lyricsAiDefaultModels =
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

private fun isDirectLyricsTranslationProvider(provider: String): Boolean = provider == "DeepL (keyless)" || provider == "Google Translate"

@Composable
internal fun SettingsUiRegistryBuilder.registerLyricsSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val lyricsPositionChoices =
        listOf(
            SettingsChoice("LEFT", stringResource(Res.string.lyrics_text_position_left)),
            SettingsChoice("CENTER", stringResource(Res.string.lyrics_text_position_center)),
            SettingsChoice("RIGHT", stringResource(Res.string.lyrics_text_position_right)),
        )
    val lyricsAnimationChoices =
        listOf(
            SettingsChoice("Apple", stringResource(Res.string.apple_music_style)),
            SettingsChoice("Expressive", stringResource(Res.string.expressive_style)),
            SettingsChoice("Simple", stringResource(Res.string.simple_style)),
            SettingsChoice("None", stringResource(Res.string.none)),
        )
    page(
        id = SettingsPageId.LYRICS,
        title = stringResource(Res.string.lyrics_settings_title),
        subtitle = stringResource(Res.string.settings_lyrics_description),
        icon = MetrolistIcons.Outlined.Lyrics,
        tone = SettingsTone.ROSE,
    ) {
        group("alignment", stringResource(Res.string.lyrics_alignment)) {
            choice(
                id = "lyricsPosition",
                title = stringResource(Res.string.lyrics_alignment),
                valueLabel = lyricsPositionChoices.firstOrNull { it.id == settings.lyricsTextPosition.uppercase() }?.label,
                choices = lyricsPositionChoices,
                selectedChoiceId = settings.lyricsTextPosition.uppercase(),
            ) { settings.lyricsTextPosition = it }
            switch(
                id = "respectAgentPositioning",
                title = stringResource(Res.string.lyrics_respect_agent_positioning),
                description = stringResource(Res.string.lyrics_respect_agent_positioning_desc),
                checked = settings.respectAgentPositioning,
            ) { settings.respectAgentPositioning = it }
        }
        group("behavior", stringResource(Res.string.lyrics_behavior)) {
            switch(
                id = "lyricsClickToSeek",
                title = stringResource(Res.string.lyrics_change_on_tap),
                description = stringResource(Res.string.lyrics_change_on_tap_desc),
                checked = settings.lyricsClickToSeek,
            ) { settings.lyricsClickToSeek = it }
            switch(
                id = "lyricsAutoScroll",
                title = stringResource(Res.string.lyrics_auto_scroll),
                description = stringResource(Res.string.lyrics_auto_scroll_desc),
                checked = settings.lyricsAutoScroll,
            ) { settings.lyricsAutoScroll = it }
            switch(
                id = "showLyricsOnPlayer",
                title = stringResource(Res.string.lyrics_show_on_player),
                description = stringResource(Res.string.lyrics_show_on_player_desc),
                checked = settings.showLyricsOnPlayer,
            ) { settings.showLyricsOnPlayer = it }
            switch(
                id = "hideStatusBar",
                title = stringResource(Res.string.lyrics_hide_status_bar_fullscreen),
                description = stringResource(Res.string.lyrics_hide_status_bar_fullscreen_desc),
                checked = settings.lyricsHideStatusBarInFullscreen,
            ) { settings.lyricsHideStatusBarInFullscreen = it }
        }
        group("display", stringResource(Res.string.lyrics_display)) {
            choice(
                id = "lyricsAnimation",
                title = stringResource(Res.string.lyrics_animation_style),
                valueLabel = lyricsAnimationChoices.firstOrNull { it.id == settings.lyricsAnimationStyle }?.label,
                choices = lyricsAnimationChoices,
                selectedChoiceId = settings.lyricsAnimationStyle,
            ) { settings.lyricsAnimationStyle = it }
            slider(
                id = "lyricsTextSize",
                title = stringResource(Res.string.lyrics_text_size),
                valueLabel = settings.lyricsTextSize.roundToInt().toString(),
                value = settings.lyricsTextSize,
                range = 10f..40f,
                steps = 29,
                valueFormatter = { it.roundToInt().toString() },
            ) { settings.lyricsTextSize = it.roundToInt().toFloat() }
            slider(
                id = "lyricsLineSpacing",
                title = stringResource(Res.string.lyrics_line_spacing),
                valueLabel = "${(settings.lyricsLineSpacing * 10).roundToInt() / 10f}x",
                value = settings.lyricsLineSpacing,
                range = 1f..2.5f,
                steps = 14,
                valueFormatter = { "${(it * 10).roundToInt() / 10f}x" },
            ) { settings.lyricsLineSpacing = ((it * 10).roundToInt() / 10f) }
            slider(
                id = "subtitleTextSize",
                title = stringResource(Res.string.subtitle_text_size),
                valueLabel = settings.subtitleTextSize.roundToInt().toString(),
                value = settings.subtitleTextSize,
                range = 10f..40f,
                steps = 29,
                valueFormatter = { it.roundToInt().toString() },
            ) { settings.subtitleTextSize = it.roundToInt().toFloat() }
        }
        group("lyricsAdvanced", stringResource(Res.string.lyrics_settings_title)) {
            if (SettingsPageId.LYRICS_SOURCES in host.availablePages) {
                navigation(
                    "sources",
                    stringResource(Res.string.lyrics_source_preference),
                    SettingsPageId.LYRICS_SOURCES,
                )
            }
            if (SettingsPageId.LYRICS_AI_TRANSLATION in host.availablePages) {
                navigation(
                    "aiTranslation",
                    stringResource(Res.string.settings_ai_lyrics_translation),
                    SettingsPageId.LYRICS_AI_TRANSLATION,
                )
            }
            if (SettingsPageId.LYRICS_ROMANIZATION in host.availablePages) {
                navigation("romanization", stringResource(Res.string.lyrics_romanize_title), SettingsPageId.LYRICS_ROMANIZATION)
            }
        }
    }

    if (SettingsPageId.LYRICS_SOURCES in host.availablePages) {
        page(
            id = SettingsPageId.LYRICS_SOURCES,
            title = stringResource(Res.string.lyrics_source_preference),
            subtitle = stringResource(Res.string.lyrics_upstream_providers_desc),
            icon = MetrolistIcons.Outlined.Lyrics,
            tone = SettingsTone.ROSE,
        ) {
            group(
                id = "providers",
                title = stringResource(Res.string.lyrics_source_preference),
                description = stringResource(Res.string.lyrics_upstream_providers_desc),
            ) {
                custom(
                    id = "providerOrder",
                    title = stringResource(Res.string.lyrics_source_preference),
                ) {
                    LyricsProviderOrderSetting()
                }
            }
        }
    }

    if (SettingsPageId.LYRICS_AI_TRANSLATION in host.availablePages) {
        val provider = settings.lyricsAiProvider.takeIf(lyricsAiBaseUrls::containsKey) ?: lyricsAiBaseUrls.keys.first()
        val directProvider = isDirectLyricsTranslationProvider(provider)
        val oauthConnected = settings.lyricsOpenRouterOAuthKey.isNotBlank()
        val activationChoices =
            listOf(
                SettingsChoice("Automatic", stringResource(Res.string.automatic)),
                SettingsChoice("Manual", stringResource(Res.string.manual)),
            )
        val translationModeChoices =
            listOf(
                SettingsChoice("Literal", stringResource(Res.string.ai_translation_mode_literal)),
                SettingsChoice("Transcribed", stringResource(Res.string.ai_translation_mode_transcribed)),
            )
        val providerChoices = lyricsAiBaseUrls.keys.map { SettingsChoice(it, lyricsAiProviderLabel(it)) }
        val targetLanguageChoices = host.hostChoices[SettingsHostChoice.LYRICS_TARGET_LANGUAGE].orEmpty()
        val formalityChoices =
            listOf(
                SettingsChoice("default", stringResource(Res.string.ai_deepl_formality_default)),
                SettingsChoice("prefer_more", stringResource(Res.string.ai_deepl_formality_more)),
                SettingsChoice("prefer_less", stringResource(Res.string.ai_deepl_formality_less)),
            )
        page(
            id = SettingsPageId.LYRICS_AI_TRANSLATION,
            title = stringResource(Res.string.settings_ai_lyrics_translation),
            subtitle = stringResource(Res.string.settings_lyrics_description),
            icon = MetrolistIcons.Outlined.Translate,
            tone = SettingsTone.ROSE,
        ) {
            group("runtime", stringResource(Res.string.ai_runtime)) {
                switch(
                    id = "translationEnabled",
                    title = stringResource(Res.string.ai_translation_enable),
                    description = stringResource(Res.string.ai_translation_enable_description),
                    checked = settings.lyricsAiTranslationEnabled,
                ) { settings.lyricsAiTranslationEnabled = it }
                choice(
                    id = "activationMode",
                    title = stringResource(Res.string.ai_translation_trigger),
                    description =
                        stringResource(
                            if (settings.lyricsAiActivationMode == "Manual") {
                                Res.string.ai_translation_trigger_manual_description
                            } else {
                                Res.string.ai_translation_trigger_automatic_description
                            },
                        ),
                    valueLabel = activationChoices.firstOrNull { it.id == settings.lyricsAiActivationMode }?.label,
                    choices = activationChoices,
                    selectedChoiceId = settings.lyricsAiActivationMode,
                ) { settings.lyricsAiActivationMode = it }
                choice(
                    id = "translationMode",
                    title = stringResource(Res.string.mode),
                    valueLabel = translationModeChoices.firstOrNull { it.id == settings.lyricsAiTranslationMode }?.label,
                    choices = translationModeChoices,
                    selectedChoiceId = settings.lyricsAiTranslationMode,
                    enabled = !directProvider,
                ) { settings.lyricsAiTranslationMode = it }
                if (targetLanguageChoices.isNotEmpty()) {
                    choice(
                        id = "targetLanguage",
                        title = stringResource(Res.string.ai_target_language),
                        valueLabel = targetLanguageChoices.firstOrNull { it.id == settings.lyricsAiTargetLanguage }?.label,
                        choices = targetLanguageChoices,
                        selectedChoiceId = settings.lyricsAiTargetLanguage,
                    ) { settings.lyricsAiTargetLanguage = it }
                }
            }
            group("provider", stringResource(Res.string.ai_provider)) {
                choice(
                    id = "provider",
                    title = stringResource(Res.string.ai_provider),
                    valueLabel = providerChoices.first { it.id == provider }.label,
                    choices = providerChoices,
                    selectedChoiceId = provider,
                ) { selected ->
                    settings.lyricsAiProvider = selected
                    if (selected != "OpenRouter") settings.lyricsOpenRouterOAuthSession = ""
                    lyricsAiBaseUrls[selected]?.takeIf(String::isNotBlank)?.let { settings.lyricsAiBaseUrl = it }
                    lyricsAiDefaultModels[selected]?.let {
                        settings.lyricsAiModel = it
                        settings.lyricsAiDetectorModel = it
                    }
                    if (isDirectLyricsTranslationProvider(selected)) settings.lyricsAiTranslationMode = "Literal"
                }
                val apiKey = if (provider == "DeepL") settings.lyricsDeepLApiKey else settings.lyricsAiApiKey
                text(
                    id = "apiKey",
                    title = stringResource(if (provider == "DeepL") Res.string.deepl_api_key else Res.string.ai_api_key_label),
                    description =
                        stringResource(
                            if (apiKey.isBlank() &&
                                !(provider == "OpenRouter" && oauthConnected)
                            ) {
                                Res.string.required
                            } else {
                                Res.string.configured
                            },
                        ),
                    value = apiKey,
                    enabled = !directProvider && !(provider == "OpenRouter" && oauthConnected),
                    secret = true,
                ) {
                    if (provider == "DeepL") settings.lyricsDeepLApiKey = it else settings.lyricsAiApiKey = it
                }
                text(
                    id = "baseUrl",
                    title = stringResource(Res.string.ai_base_url),
                    description = settings.lyricsAiCredentials(provider).second,
                    value = settings.lyricsAiCredentials(provider).second,
                    placeholder = lyricsAiBaseUrls[provider],
                    enabled =
                        provider != "DeepL" && !directProvider &&
                            !(provider == "OpenRouter" && oauthConnected),
                ) { settings.lyricsAiBaseUrl = it }
                text(
                    id = "translationModel",
                    title = stringResource(Res.string.ai_translation_model),
                    description = settings.lyricsAiModel.ifBlank { stringResource(Res.string.ai_provider_default) },
                    value = settings.lyricsAiModel,
                    placeholder = lyricsAiDefaultModels[provider],
                    enabled = provider != "DeepL" && !directProvider,
                ) { settings.lyricsAiModel = it }
                text(
                    id = "detectorModel",
                    title = stringResource(Res.string.ai_judge_detector_model),
                    description =
                        if (settings.lyricsAiActivationMode == "Automatic") {
                            settings.lyricsAiDetectorModel.ifBlank { stringResource(Res.string.ai_same_provider_default) }
                        } else {
                            stringResource(Res.string.ai_detector_model_automatic_only)
                        },
                    value = settings.lyricsAiDetectorModel,
                    placeholder = lyricsAiDefaultModels[provider],
                    enabled = provider != "DeepL" && !directProvider,
                ) { settings.lyricsAiDetectorModel = it }
                if (provider == "OpenRouter") {
                    custom(id = "openRouterAuth", title = stringResource(Res.string.brand_openrouter)) {
                        OpenRouterAuthSetting()
                    }
                }
                choice(
                    id = "deepLFormality",
                    title = stringResource(Res.string.ai_deepl_formality),
                    valueLabel = formalityChoices.firstOrNull { it.id == settings.lyricsDeepLFormality }?.label,
                    choices = formalityChoices,
                    selectedChoiceId = settings.lyricsDeepLFormality,
                    enabled = provider == "DeepL",
                ) { settings.lyricsDeepLFormality = it }
            }
            group(
                id = "prompt",
                title = stringResource(Res.string.ai_prompt),
                description = stringResource(Res.string.ai_prompt_line_count_description),
            ) {
                text(
                    id = "systemPrompt",
                    title = stringResource(Res.string.ai_system_prompt_label),
                    description =
                        stringResource(
                            if (settings.lyricsAiSystemPrompt.isBlank()) Res.string.ai_default_json_array_prompt else Res.string.configured,
                        ),
                    value = settings.lyricsAiSystemPrompt,
                    enabled = provider != "DeepL" && !directProvider,
                    multiline = true,
                ) { settings.lyricsAiSystemPrompt = it }
            }
        }
    }

    if (SettingsPageId.LYRICS_ROMANIZATION in host.availablePages) {
        val romanizationLanguages = parseRomanizationLanguages(settings.lyricsRomanizeLanguages)
        page(
            id = SettingsPageId.LYRICS_ROMANIZATION,
            title = stringResource(Res.string.lyrics_romanize_title),
            subtitle = stringResource(Res.string.settings_lyrics_description),
            icon = MetrolistIcons.Outlined.Translate,
            tone = SettingsTone.ROSE,
        ) {
            group("display", stringResource(Res.string.lyrics_romanization_display)) {
                switch(
                    id = "romanizationEnabled",
                    title = stringResource(Res.string.lyrics_romanization_enable),
                    description = stringResource(Res.string.lyrics_romanization_enable_description),
                    checked = settings.lyricsRomanizationEnabled,
                ) { settings.lyricsRomanizationEnabled = it }
                switch(
                    id = "romanizeAsMain",
                    title = stringResource(Res.string.lyrics_romanize_as_main),
                    description = stringResource(Res.string.lyrics_romanization_as_main_description),
                    checked = settings.lyricsRomanizeAsMain,
                ) { settings.lyricsRomanizeAsMain = it }
                switch(
                    id = "syllableRomanization",
                    title = stringResource(Res.string.lyrics_romanization_syllable_title),
                    description = stringResource(Res.string.lyrics_romanization_syllable_description),
                    checked = settings.lyricsSyllableRomanizationEnabled,
                ) { settings.lyricsSyllableRomanizationEnabled = it }
                switch(
                    id = "cyrillicPerLine",
                    title = stringResource(Res.string.lyrics_romanization_detect_cyrillic_per_line),
                    description = stringResource(Res.string.lyrics_romanization_detect_cyrillic_per_line_description),
                    checked = settings.lyricsRomanizeCyrillicByLine,
                ) { settings.lyricsRomanizeCyrillicByLine = it }
            }
            group(
                id = "languages",
                title = stringResource(Res.string.languages),
                description = stringResource(Res.string.lyrics_romanization_languages_description),
            ) {
                romanizationLanguages.forEach { (language, checked) ->
                    switch(
                        id = "romanize:$language",
                        title = romanizationLanguageLabel(language),
                        checked = checked,
                    ) { enabled ->
                        settings.lyricsRomanizeLanguages =
                            romanizationLanguages
                                .toMutableMap()
                                .apply { this[language] = enabled }
                                .entries
                                .joinToString(",") { (name, selected) -> "$name:$selected" }
                    }
                }
            }
        }
    }
}
