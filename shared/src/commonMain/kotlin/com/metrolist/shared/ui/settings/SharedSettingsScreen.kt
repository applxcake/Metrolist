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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.api.artwork.CanvasContentSource
import com.metrolist.shared.api.lyrics.OpenRouterAuth
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.settings.AnimatedCoverResolution
import com.metrolist.shared.settings.AppLayout
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.HiddenLibraryItemType
import com.metrolist.shared.settings.HiddenLibraryItems
import com.metrolist.shared.settings.KeepScreenOnMode
import com.metrolist.shared.settings.MiniPlayerType
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.settings.ThemeMode
import com.metrolist.shared.settings.ThemePaletteStyle
import com.metrolist.shared.settings.YouTubeCanvasMode
import com.metrolist.shared.settings.normalizeDefaultOpenTab
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.components.SwipeBackLayout
import com.metrolist.shared.ui.components.sliders.PlayerSliderTrack
import com.metrolist.shared.ui.components.sliders.SquigglySlider
import com.metrolist.shared.ui.components.sliders.WavySlider
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import com.metrolist.shared.ui.navigation.navigationEnterTransition
import com.metrolist.shared.ui.navigation.navigationExitTransition
import com.metrolist.shared.ui.theme.parseThemeSeedColor
import com.metrolist.shared.utils.formatPlaybackSpeed
import com.metrolist.shared.utils.tryOpenUrl
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

enum class SettingsPlatform {
    ANDROID,
    DESKTOP,
    IOS,
}

enum class SettingsPageId {
    APPEARANCE,
    PLAYER,
    CONTENT,
    LYRICS,
    PRIVACY,
    ANDROID_AUTO,
    FONTS,
    PLAYER_STYLE,
    PLAYER_ARTWORK,
    MINI_PLAYER_STYLE,
    LYRICS_SOURCES,
    LYRICS_AI_TRANSLATION,
    LYRICS_ROMANIZATION,
    HIDDEN_LIBRARY_ITEMS,
    BLOCKED_SONGS,
    BLOCKED_ARTISTS,
    STORAGE,
    BACKUP_RESTORE,
    UPDATES,
    ABOUT,
    DEVTOOLS,
    SUPPORTED_LINKS,
    DISCORD,
    LAST_FM,
    LISTEN_BRAINZ,
    DEVICE_CONNECT,
}

enum class SettingsChangeEffect {
    AUDIO,
    CONTENT,
    SENTRY,
    AUTO_DOWNLOAD_ON_LIKE,
    RESTART,
    PLAYBACK_SPEED,
    LOGGING,
    ARTIST_PHOTO_AUTO_CYCLE,
    ARTIST_PHOTO_CYCLE_INTERVAL,
}

enum class SettingsHostChoice {
    CONTENT_LANGUAGE,
    CONTENT_COUNTRY,
    APP_LANGUAGE,
    LYRICS_TARGET_LANGUAGE,
    APP_ICON,
    ARTIST_ICON_SOURCE,
    ARTIST_BANNER_SOURCE,
}

data class SettingsHostAction(
    val id: String,
    val title: String,
    val description: String? = null,
    val valueLabel: String? = null,
    val confirmationMessage: String? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

data class SharedSettingsHost(
    val platform: SettingsPlatform,
    val onClose: () -> Unit,
    val onOpenArtist: (String) -> Unit = {},
    val title: String? = null,
    val bottomContentPadding: Dp = 0.dp,
    val storageSummary: String? = null,
    val updateSummary: String? = null,
    val availablePages: Set<SettingsPageId> = emptySet(),
    val inlinePages: Set<SettingsPageId> = emptySet(),
    val initialPage: SettingsPageId? = null,
    val onOpenPage: (SettingsPageId) -> Unit = {},
    val onSettingChanged: (SettingsChangeEffect, Boolean?) -> Unit = { _, _ -> },
    val onFloatSettingChanged: (SettingsChangeEffect, Float) -> Unit = { _, _ -> },
    val hostChoices: Map<SettingsHostChoice, List<SettingsChoice>> = emptyMap(),
    val onHostChoiceSelected: (SettingsHostChoice, String) -> Unit = { _, _ -> },
    val currentSeedColor: Long? = null,
    val onSeedColorSelected: (Long) -> Unit = {},
    val paletteStyleEnabled: Boolean = true,
    val paletteStyleDescription: String? = null,
    val playbackSpeedEnabled: Boolean = true,
    val playbackSpeedOverride: Float? = null,
    val playbackSpeedDescription: String? = null,
    val homeSections: List<SettingsHomeSection> = emptyList(),
    val onHomeSectionVisibilityChanged: (String, Boolean) -> Unit = { _, _ -> },
    val fontPrimaryActions: List<SettingsHostAction> = emptyList(),
    val fontDownloadActions: List<SettingsHostAction> = emptyList(),
    val privacyDiagnosticActions: List<SettingsHostAction> = emptyList(),
    val blockAiSlopSourceAction: SettingsHostAction? = null,
    val onClearSearchHistory: (() -> Unit)? = null,
    val customPageIcons: Map<SettingsPageId, @Composable (Color) -> Unit> = emptyMap(),
    val showIconContainers: Boolean = true,
    val pageContent: @Composable (SettingsPageId) -> Unit = {},
)

enum class SettingsControl {
    SWITCH,
    CHOICE,
    SLIDER,
    TEXT,
    NAVIGATION,
    ACTION,
    CUSTOM,
}

data class SettingsChoice(
    val id: String,
    val label: String,
    val preview: (@Composable () -> Unit)? = null,
)

data class SettingsHomeSection(
    val id: String,
    val preferenceKey: String,
    val title: String,
    val description: String,
    val visible: Boolean,
)

data class SettingsItemRegistration(
    val id: String,
    val title: String,
    val description: String? = null,
    val control: SettingsControl,
    val enabled: Boolean = true,
    val checked: Boolean? = null,
    val valueLabel: String? = null,
    val choices: List<SettingsChoice> = emptyList(),
    val selectedChoiceId: String? = null,
    val sliderValue: Float? = null,
    val sliderRange: ClosedFloatingPointRange<Float>? = null,
    val sliderSteps: Int = 0,
    val sliderValueFormatter: (@Composable (Float) -> String)? = null,
    val textValue: String? = null,
    val textPlaceholder: String? = null,
    val secret: Boolean = false,
    val multiline: Boolean = false,
    val confirmationMessage: String? = null,
    val destination: SettingsPageId? = null,
    val onClick: (() -> Unit)? = null,
    val onCheckedChange: ((Boolean) -> Unit)? = null,
    val secondaryAction: SettingsHostAction? = null,
    val onChoiceSelected: ((String) -> Unit)? = null,
    val onSliderChanged: ((Float) -> Unit)? = null,
    val onTextChanged: ((String) -> Unit)? = null,
    val customContent: (@Composable () -> Unit)? = null,
)

data class SettingsGroupRegistration(
    val id: String,
    val title: String,
    val description: String? = null,
    val items: List<SettingsItemRegistration>,
)

data class SettingsPageRegistration(
    val id: SettingsPageId,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tone: SettingsTone,
    val groups: List<SettingsGroupRegistration>,
    val custom: Boolean = false,
)

data class SettingsRootGroupRegistration(
    val title: String,
    val pages: List<SettingsPageId>,
)

data class SettingsUiRegistry(
    val pages: List<SettingsPageRegistration>,
    val rootGroups: List<SettingsRootGroupRegistration>,
) {
    private val pagesById = pages.associateBy(SettingsPageRegistration::id)

    operator fun get(id: SettingsPageId): SettingsPageRegistration? = pagesById[id]
}

enum class SettingsTone {
    BLUE,
    CYAN,
    GREEN,
    GOLD,
    ORANGE,
    PURPLE,
    ROSE,
    NEUTRAL,
}

class SettingsPageRegistryBuilder internal constructor() {
    private val groups = mutableListOf<SettingsGroupRegistration>()

    @Composable
    fun group(
        id: String,
        title: String,
        description: String? = null,
        content: @Composable SettingsGroupRegistryBuilder.() -> Unit,
    ) {
        val builder = SettingsGroupRegistryBuilder(id, title, description)
        builder.content()
        groups += builder.build()
    }

    internal fun build(): List<SettingsGroupRegistration> = groups.toList()
}

class SettingsGroupRegistryBuilder internal constructor(
    private val id: String,
    private val title: String,
    private val description: String?,
) {
    private val items = mutableListOf<SettingsItemRegistration>()

    fun switch(
        id: String,
        title: String,
        description: String? = null,
        checked: Boolean,
        enabled: Boolean = true,
        secondaryAction: SettingsHostAction? = null,
        onCheckedChange: (Boolean) -> Unit,
    ) {
        items +=
            SettingsItemRegistration(
                id = id,
                title = title,
                description = description,
                control = SettingsControl.SWITCH,
                enabled = enabled,
                checked = checked,
                secondaryAction = secondaryAction,
                onCheckedChange = onCheckedChange,
            )
    }

    fun choice(
        id: String,
        title: String,
        description: String? = null,
        valueLabel: String? = null,
        choices: List<SettingsChoice>,
        selectedChoiceId: String,
        enabled: Boolean = true,
        onChoiceSelected: (String) -> Unit,
    ) {
        items +=
            SettingsItemRegistration(
                id = id,
                title = title,
                description = description,
                control = SettingsControl.CHOICE,
                enabled = enabled,
                valueLabel = valueLabel,
                choices = choices,
                selectedChoiceId = selectedChoiceId,
                onChoiceSelected = onChoiceSelected,
            )
    }

    fun slider(
        id: String,
        title: String,
        description: String? = null,
        valueLabel: String? = null,
        value: Float,
        range: ClosedFloatingPointRange<Float>,
        steps: Int,
        enabled: Boolean = true,
        valueFormatter: (@Composable (Float) -> String)? = null,
        onValueChange: (Float) -> Unit,
    ) {
        items +=
            SettingsItemRegistration(
                id = id,
                title = title,
                description = description,
                control = SettingsControl.SLIDER,
                enabled = enabled,
                valueLabel = valueLabel,
                sliderValue = value,
                sliderRange = range,
                sliderSteps = steps,
                sliderValueFormatter = valueFormatter,
                onSliderChanged = onValueChange,
            )
    }

    fun text(
        id: String,
        title: String,
        description: String? = null,
        value: String,
        placeholder: String? = null,
        enabled: Boolean = true,
        secret: Boolean = false,
        multiline: Boolean = false,
        onValueChange: (String) -> Unit,
    ) {
        items +=
            SettingsItemRegistration(
                id = id,
                title = title,
                description = description,
                control = SettingsControl.TEXT,
                enabled = enabled,
                textValue = value,
                textPlaceholder = placeholder,
                secret = secret,
                multiline = multiline,
                onTextChanged = onValueChange,
            )
    }

    fun navigation(
        id: String,
        title: String,
        destination: SettingsPageId,
        description: String? = null,
        valueLabel: String? = null,
        enabled: Boolean = true,
    ) {
        items +=
            SettingsItemRegistration(
                id = id,
                title = title,
                description = description,
                control = SettingsControl.NAVIGATION,
                enabled = enabled,
                valueLabel = valueLabel,
                destination = destination,
            )
    }

    fun action(
        id: String,
        title: String,
        description: String? = null,
        valueLabel: String? = null,
        confirmationMessage: String? = null,
        enabled: Boolean = true,
        onClick: () -> Unit,
    ) {
        items +=
            SettingsItemRegistration(
                id = id,
                title = title,
                description = description,
                control = SettingsControl.ACTION,
                enabled = enabled,
                valueLabel = valueLabel,
                confirmationMessage = confirmationMessage,
                onClick = onClick,
            )
    }

    fun custom(
        id: String,
        title: String,
        description: String? = null,
        content: @Composable () -> Unit,
    ) {
        items +=
            SettingsItemRegistration(
                id = id,
                title = title,
                description = description,
                control = SettingsControl.CUSTOM,
                customContent = content,
            )
    }

    internal fun build() = SettingsGroupRegistration(id, title, description, items.toList())
}

internal class SettingsUiRegistryBuilder {
    private val pages = mutableListOf<SettingsPageRegistration>()
    private val rootGroups = mutableListOf<SettingsRootGroupRegistration>()

    @Composable
    fun page(
        id: SettingsPageId,
        title: String,
        subtitle: String,
        icon: ImageVector,
        tone: SettingsTone,
        content: @Composable SettingsPageRegistryBuilder.() -> Unit,
    ) {
        val builder = SettingsPageRegistryBuilder()
        builder.content()
        pages += SettingsPageRegistration(id, title, subtitle, icon, tone, builder.build())
    }

    fun customPage(
        id: SettingsPageId,
        title: String,
        subtitle: String,
        icon: ImageVector,
        tone: SettingsTone,
    ) {
        pages += SettingsPageRegistration(id, title, subtitle, icon, tone, emptyList(), custom = true)
    }

    fun rootGroup(
        title: String,
        vararg pageIds: SettingsPageId,
    ) {
        rootGroups += SettingsRootGroupRegistration(title, pageIds.toList())
    }

    fun build() = SettingsUiRegistry(pages.toList(), rootGroups.toList())
}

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
fun SharedSettingsScreen(
    host: SharedSettingsHost,
    modifier: Modifier = Modifier,
) {
    SharedSettingsRegistryScreen(host, modifier) { settingsRevision ->
        rememberMetrolistSettingsRegistry(host, settingsRevision)
    }
}

@Composable
internal fun SharedSettingsRegistryScreen(
    host: SharedSettingsHost,
    modifier: Modifier = Modifier,
    registryFactory: @Composable (Int) -> SettingsUiRegistry,
) {
    var settingsRevision by remember { mutableIntStateOf(0) }
    val registry = registryFactory(settingsRevision)
    var pageStack by rememberSaveable {
        mutableStateOf(host.initialPage?.let { listOf(it.name) }.orEmpty())
    }
    var highlightedItemId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedPageName = pageStack.lastOrNull()
    val selectedPageId = selectedPageName?.let { runCatching { SettingsPageId.valueOf(it) }.getOrNull() }
    val navigationEnter = navigationEnterTransition()
    val navigationExit = navigationExitTransition()
    val compactStateHolder = rememberSaveableStateHolder()
    val backSettleAnimation = remember { Animatable(0f) }
    val backSettleScope = rememberCoroutineScope()
    var latestBackProgress by remember { mutableFloatStateOf(0f) }
    var isBackSettling by remember { mutableStateOf(false) }
    var suppressNextTransition by remember { mutableStateOf(false) }

    fun openPage(
        pageId: SettingsPageId,
        push: Boolean = false,
    ) {
        val page = registry[pageId] ?: return
        if (page.custom && pageId !in host.inlinePages) {
            host.onOpenPage(pageId)
        } else {
            highlightedItemId = null
            pageStack = if (push && pageStack.isNotEmpty()) pageStack + pageId.name else listOf(pageId.name)
        }
    }

    fun closePage() {
        highlightedItemId = null
        pageStack = pageStack.dropLast(1)
    }

    fun settleBack(
        target: Float,
        onFinished: () -> Unit = {},
    ) {
        val start = latestBackProgress.coerceIn(0f, 1f)
        isBackSettling = true
        backSettleScope.launch {
            backSettleAnimation.snapTo(start)
            backSettleAnimation.animateTo(
                targetValue = target,
                animationSpec =
                    tween(
                        durationMillis =
                            (200 * (target - start).absoluteValue)
                                .roundToInt()
                                .coerceAtLeast(1),
                    ),
            )
            onFinished()
            isBackSettling = false
            backSettleAnimation.snapTo(0f)
        }
    }

    var containerWidth by remember { mutableIntStateOf(0) }
    val expanded =
        host.platform == SettingsPlatform.DESKTOP &&
            with(LocalDensity.current) { containerWidth.toDp() >= 840.dp }
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .onSizeChanged { containerWidth = it.width },
    ) {
        val gestureBackProgress =
            NavigationBackHandler(
                enabled = !expanded && selectedPageName != null && !isBackSettling,
                onBackCancelled = {
                    if (latestBackProgress > 0f) settleBack(0f)
                },
            ) {
                if (latestBackProgress > 0f) {
                    settleBack(1f) {
                        suppressNextTransition = true
                        closePage()
                    }
                } else {
                    closePage()
                }
            }
        SideEffect { latestBackProgress = gestureBackProgress }
        val backProgress = if (isBackSettling) backSettleAnimation.value else gestureBackProgress
        LaunchedEffect(selectedPageId) {
            if (suppressNextTransition) suppressNextTransition = false
        }
        if (expanded) {
            val detailPageId = selectedPageId ?: registry.pages.firstOrNull { !it.custom }?.id
            Row(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                SettingsNavigationPane(
                    registry = registry,
                    selectedPageId = detailPageId,
                    onPageSelected = ::openPage,
                    onSearchResultSelected = { pageId, itemId ->
                        if (registry[pageId]?.custom == true && pageId !in host.inlinePages) {
                            host.onOpenPage(pageId)
                        } else {
                            pageStack = listOf(pageId.name)
                            highlightedItemId = itemId
                        }
                    },
                    modifier = Modifier.width(360.dp).fillMaxHeight(),
                )
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 12.dp, bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(80.dp).padding(start = 32.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnimatedContent(
                            targetState = detailPageId,
                            transitionSpec = { navigationEnter togetherWith navigationExit },
                            contentAlignment = Alignment.CenterStart,
                            label = "desktopSettingsTitle",
                            modifier = Modifier.weight(1f),
                        ) { pageId ->
                            Text(
                                text = pageId?.let(registry::get)?.title.orEmpty(),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = host.onClose) {
                            Icon(MetrolistIcons.Default.Close, stringResource(Res.string.close))
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        AnimatedContent(
                            targetState = detailPageId,
                            transitionSpec = { navigationEnter togetherWith navigationExit },
                            label = "desktopSettingsPage",
                            modifier = Modifier.fillMaxSize(),
                        ) { pageId ->
                            pageId?.let(registry::get)?.let { page ->
                                SettingsDetailPane(
                                    page = page,
                                    host = host,
                                    highlightedItemId = highlightedItemId,
                                    onNavigate = ::openPage,
                                    onSettingValueChanged = { settingsRevision++ },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val compactContent: @Composable (SettingsPageId?, String?) -> Unit = { pageId, itemId ->
                if (pageId == null) {
                    CompactSettingsHome(
                        registry = registry,
                        host = host,
                        onPageSelected = ::openPage,
                        onSearchResultSelected = { resultPageId, resultItemId ->
                            if (registry[resultPageId]?.custom == true && resultPageId !in host.inlinePages) {
                                host.onOpenPage(resultPageId)
                            } else {
                                pageStack = listOf(resultPageId.name)
                                highlightedItemId = resultItemId
                            }
                        },
                    )
                } else {
                    registry[pageId]?.let { page ->
                        CompactSettingsDetail(
                            page = page,
                            host = host,
                            highlightedItemId = itemId,
                            onBack = ::closePage,
                            onNavigate = { openPage(it, push = true) },
                            onSettingValueChanged = { settingsRevision++ },
                        )
                    }
                }
            }
            val previousPageId =
                if (pageStack.size > 1) {
                    runCatching { SettingsPageId.valueOf(pageStack[pageStack.size - 2]) }.getOrNull()
                } else {
                    null
                }
            val previousContent: @Composable () -> Unit = {
                compactStateHolder.SaveableStateProvider(previousPageId?.name ?: "settingsRoot") {
                    compactContent(previousPageId, null)
                }
            }
            Box(Modifier.fillMaxSize()) {
                if (backProgress > 0f && selectedPageId != null) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = backProgress
                                    val scale = 0.9f + (0.1f * backProgress)
                                    scaleX = scale
                                    scaleY = scale
                                },
                    ) {
                        previousContent()
                    }
                }
                AnimatedContent(
                    targetState = selectedPageId,
                    transitionSpec = {
                        if (suppressNextTransition) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            navigationEnter togetherWith navigationExit
                        }
                    },
                    label = "settingsPage",
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (backProgress > 0f) {
                                    alpha = 1f - backProgress
                                    val scale = 1f - (0.1f * backProgress)
                                    scaleX = scale
                                    scaleY = scale
                                }
                            },
                ) { pageId ->
                    compactStateHolder.SaveableStateProvider(pageId?.name ?: "settingsRoot") {
                        if (pageId == null) {
                            compactContent(null, highlightedItemId)
                        } else {
                            SwipeBackLayout(
                                enabled = host.platform == SettingsPlatform.IOS,
                                onBack = ::closePage,
                                previousContent = previousContent,
                            ) {
                                compactContent(pageId, highlightedItemId)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun rememberMetrolistSettingsRegistry(
    host: SharedSettingsHost,
    @Suppress("UNUSED_PARAMETER") settingsRevision: Int,
): SettingsUiRegistry {
    val scope = rememberCoroutineScope()
    val settings = Settings.shared
    val builder = SettingsUiRegistryBuilder()
    val hiddenItemsVersion by HiddenLibraryItems.version.collectAsState()
    val blockedContentVersion by BlockedContent.version.collectAsState()

    val themeChoices =
        listOf(
            SettingsChoice(
                ThemeMode.AUTO.name,
                stringResource(Res.string.audio_quality_auto),
                preview = { ThemeModePreview(ThemeMode.AUTO) },
            ),
            SettingsChoice(
                ThemeMode.LIGHT.name,
                stringResource(Res.string.theme_mode_light),
                preview = { ThemeModePreview(ThemeMode.LIGHT) },
            ),
            SettingsChoice(
                ThemeMode.DARK.name,
                stringResource(Res.string.theme_mode_dark),
                preview = { ThemeModePreview(ThemeMode.DARK) },
            ),
            SettingsChoice(
                ThemeMode.PURE_BLACK.name,
                stringResource(Res.string.pure_black),
                preview = { ThemeModePreview(ThemeMode.PURE_BLACK) },
            ),
        )
    val selectedThemeMode = settings.themeMode
    val paletteChoices =
        listOf(
            SettingsChoice(ThemePaletteStyle.TONAL_SPOT.name, stringResource(Res.string.theme_palette_tonal_spot)),
            SettingsChoice(ThemePaletteStyle.VIBRANT.name, stringResource(Res.string.theme_palette_vibrant)),
            SettingsChoice(ThemePaletteStyle.EXPRESSIVE.name, stringResource(Res.string.expressive_style)),
            SettingsChoice(ThemePaletteStyle.RAINBOW.name, stringResource(Res.string.theme_palette_rainbow)),
            SettingsChoice(ThemePaletteStyle.FRUIT_SALAD.name, stringResource(Res.string.theme_palette_fruit_salad)),
            SettingsChoice(ThemePaletteStyle.MONOCHROME.name, stringResource(Res.string.theme_palette_monochrome)),
            SettingsChoice(ThemePaletteStyle.NEUTRAL.name, stringResource(Res.string.theme_palette_neutral)),
        )
    val selectedPalette = paletteChoices.first { it.id == settings.themePaletteStyle.name }.label
    builder.page(
        id = SettingsPageId.APPEARANCE,
        title = stringResource(Res.string.appearance_title),
        subtitle = stringResource(Res.string.settings_appearance_description),
        icon = MetrolistIcons.Outlined.Palette,
        tone = SettingsTone.ORANGE,
    ) {
        group("theme", stringResource(Res.string.appearance_theme)) {
            choice(
                id = "themeMode",
                title = stringResource(Res.string.theme_mode),
                valueLabel = themeChoices.first { it.id == selectedThemeMode.name }.label,
                choices = themeChoices,
                selectedChoiceId = selectedThemeMode.name,
            ) { id ->
                settings.themeMode = ThemeMode.valueOf(id)
            }
            val appIconChoices = host.hostChoices[SettingsHostChoice.APP_ICON].orEmpty()
            if (appIconChoices.isNotEmpty()) {
                val selectedIconLabel = appIconChoices.firstOrNull { it.id == settings.appIcon }?.label
                choice(
                    id = "appIcon",
                    title = stringResource(Res.string.appearance_app_icon),
                    description =
                        selectedIconLabel?.let {
                            stringResource(
                                Res.string.appearance_app_icon_description,
                                it,
                                stringResource(Res.string.appearance_app_icon_credit),
                            )
                        },
                    valueLabel = selectedIconLabel,
                    choices = appIconChoices,
                    selectedChoiceId = settings.appIcon,
                ) { host.onHostChoiceSelected(SettingsHostChoice.APP_ICON, it) }
            }
            switch(
                id = "materialYou",
                title = stringResource(Res.string.material_you),
                description = stringResource(Res.string.material_you_description),
                checked = settings.materialYouEnabled,
            ) { settings.materialYouEnabled = it }
            switch(
                id = "dynamicTheme",
                title = stringResource(Res.string.song_artwork_colors),
                description = stringResource(Res.string.song_artwork_colors_description),
                checked = settings.dynamicTheme,
                enabled = settings.materialYouEnabled,
            ) { dynamic ->
                settings.dynamicTheme = dynamic
                if (!dynamic && settings.selectedThemeColor == 0L) {
                    host.currentSeedColor?.let { seed ->
                        settings.selectedThemeColor = seed
                        host.onSeedColorSelected(seed)
                    }
                }
            }
            val selectedSeedColor = settings.selectedThemeColor.takeIf { it != 0L } ?: host.currentSeedColor
            if (!settings.dynamicTheme && selectedSeedColor != null) {
                custom(
                    id = "themeColor",
                    title = stringResource(Res.string.settings_theme_color),
                    description = stringResource(Res.string.settings_theme_color_description),
                ) {
                    ThemeSeedColorSetting(
                        title = stringResource(Res.string.settings_theme_color),
                        description = stringResource(Res.string.settings_theme_color_description),
                        selectedValue = selectedSeedColor,
                        onColorSelected = { color ->
                            settings.selectedThemeColor = color
                            host.onSeedColorSelected(color)
                        },
                    )
                }
            }
            choice(
                id = "paletteStyle",
                title = stringResource(Res.string.theme_palette_style),
                description = host.paletteStyleDescription,
                valueLabel = selectedPalette,
                choices = paletteChoices,
                selectedChoiceId = settings.themePaletteStyle.name,
                enabled = host.paletteStyleEnabled,
            ) { settings.themePaletteStyle = ThemePaletteStyle.valueOf(it) }
            if (SettingsPageId.FONTS in host.availablePages) {
                navigation(
                    id = "fonts",
                    title = stringResource(Res.string.fonts),
                    destination = SettingsPageId.FONTS,
                )
            }
        }
        if (host.platform == SettingsPlatform.DESKTOP) {
            val appLayoutChoices =
                listOf(
                    SettingsChoice(AppLayout.EXPRESS.name, stringResource(Res.string.settings_layout_canvas)),
                    SettingsChoice(AppLayout.FOCUSED.name, stringResource(Res.string.settings_layout_stage)),
                )
            val selectedAppLayout =
                when (settings.appLayout) {
                    AppLayout.COMFORTABLE -> AppLayout.EXPRESS
                    AppLayout.DYNAMIC -> AppLayout.FOCUSED
                    else -> settings.appLayout
                }
            group("desktopLayouts", stringResource(Res.string.settings_layouts)) {
                choice(
                    id = "appLayout",
                    title = stringResource(Res.string.settings_app_layout),
                    valueLabel = appLayoutChoices.first { it.id == selectedAppLayout.name }.label,
                    choices = appLayoutChoices,
                    selectedChoiceId = selectedAppLayout.name,
                ) { settings.appLayout = AppLayout.valueOf(it) }
                switch(
                    id = "floatingSearch",
                    title = stringResource(Res.string.settings_floating_search),
                    description = stringResource(Res.string.settings_floating_search_description),
                    checked = settings.floatingSearch,
                ) { settings.floatingSearch = it }
                switch(
                    id = "systemWindowFrame",
                    title = stringResource(Res.string.settings_system_window_frame),
                    description = stringResource(Res.string.settings_system_window_frame_description),
                    checked = settings.enableSystemWindowFrame,
                ) {
                    settings.enableSystemWindowFrame = it
                    host.onSettingChanged(SettingsChangeEffect.RESTART, null)
                }
                switch(
                    id = "disableWaylandScaleFix",
                    title = stringResource(Res.string.settings_disable_wayland_fix),
                    description = stringResource(Res.string.settings_disable_wayland_fix_description),
                    checked = settings.disableWaylandScaleFix,
                ) {
                    settings.disableWaylandScaleFix = it
                    host.onSettingChanged(SettingsChangeEffect.RESTART, null)
                }
            }
        }
        if (host.platform != SettingsPlatform.DESKTOP) {
            group("tabs", stringResource(Res.string.appearance_navigation_tabs)) {
                switch(
                    id = "showHomeTab",
                    title = stringResource(Res.string.appearance_show_home_tab),
                    checked = settings.showBottomNavHome,
                ) {
                    settings.showBottomNavHome = it
                    settings.defaultOpenTab =
                        normalizeDefaultOpenTab(settings.defaultOpenTab, it, settings.showBottomNavSearch, settings.showBottomNavLibrary)
                }
                switch(
                    id = "showSearchTab",
                    title = stringResource(Res.string.appearance_show_search_tab),
                    checked = settings.showBottomNavSearch,
                ) {
                    settings.showBottomNavSearch = it
                    settings.defaultOpenTab =
                        normalizeDefaultOpenTab(settings.defaultOpenTab, settings.showBottomNavHome, it, settings.showBottomNavLibrary)
                }
                switch(
                    id = "showLibraryTab",
                    title = stringResource(Res.string.appearance_show_library_tab),
                    checked = settings.showBottomNavLibrary,
                ) {
                    settings.showBottomNavLibrary = it
                    settings.defaultOpenTab =
                        normalizeDefaultOpenTab(settings.defaultOpenTab, settings.showBottomNavHome, settings.showBottomNavSearch, it)
                }
                val tabChoices =
                    buildList {
                        if (settings.showBottomNavHome) add(SettingsChoice("HOME", stringResource(Res.string.home)))
                        if (settings.showBottomNavSearch) add(SettingsChoice("SEARCH", stringResource(Res.string.search)))
                        if (settings.showBottomNavLibrary) {
                            add(SettingsChoice("SONGS", stringResource(Res.string.songs)))
                            add(SettingsChoice("ARTISTS", stringResource(Res.string.artists)))
                            add(SettingsChoice("ALBUMS", stringResource(Res.string.albums)))
                            add(SettingsChoice("PLAYLISTS", stringResource(Res.string.playlists)))
                        }
                        if (isEmpty()) add(SettingsChoice("MYSTERIOUS", stringResource(Res.string.mysterious_fourth_tab)))
                    }
                val normalized =
                    normalizeDefaultOpenTab(
                        settings.defaultOpenTab,
                        settings.showBottomNavHome,
                        settings.showBottomNavSearch,
                        settings.showBottomNavLibrary,
                    )
                choice(
                    id = "defaultOpenTab",
                    title = stringResource(Res.string.appearance_default_open_tab),
                    valueLabel = tabChoices.firstOrNull { it.id == normalized }?.label,
                    choices = tabChoices,
                    selectedChoiceId = normalized,
                ) { settings.defaultOpenTab = it }
                switch(
                    id = "slimNavigation",
                    title = stringResource(Res.string.appearance_slim_bottom_nav),
                    description = stringResource(Res.string.appearance_slim_bottom_nav_description),
                    checked = settings.slimNavBar,
                ) { settings.slimNavBar = it }
                if (host.platform == SettingsPlatform.ANDROID) {
                    switch(
                        id = "voiceSearch",
                        title = stringResource(Res.string.voice_search),
                        description = stringResource(Res.string.voice_search_setting_desc),
                        checked = settings.voiceSearchEnabled,
                    ) { settings.voiceSearchEnabled = it }
                }
            }
        }
        if (host.platform != SettingsPlatform.DESKTOP) {
            group("playerAppearance", stringResource(Res.string.appearance_player)) {
                if (SettingsPageId.PLAYER_STYLE in host.availablePages) {
                    navigation(
                        id = "playerStyle",
                        title = stringResource(Res.string.appearance_player_style),
                        destination = SettingsPageId.PLAYER_STYLE,
                        description = stringResource(Res.string.appearance_player_style_description),
                    )
                }
                if (SettingsPageId.PLAYER_ARTWORK in host.availablePages) {
                    navigation(
                        id = "playerArtwork",
                        title = stringResource(Res.string.artwork),
                        destination = SettingsPageId.PLAYER_ARTWORK,
                        description = stringResource(Res.string.enable_animated_covers_desc),
                    )
                }
                if (SettingsPageId.MINI_PLAYER_STYLE in host.availablePages) {
                    navigation(
                        id = "miniPlayerStyle",
                        title = stringResource(Res.string.appearance_mini_player),
                        destination = SettingsPageId.MINI_PLAYER_STYLE,
                        description = stringResource(Res.string.miniplayer_style_description),
                    )
                }
                switch(
                    id = "swipeThumbnail",
                    title = stringResource(Res.string.appearance_enable_swipe_to_change_track),
                    checked = settings.swipeThumbnail,
                ) { settings.swipeThumbnail = it }
                switch(
                    id = "playVideosInMiniPlayer",
                    title = stringResource(Res.string.appearance_play_videos_in_mini_player),
                    description = stringResource(Res.string.appearance_play_videos_in_mini_player_desc),
                    checked = settings.playVideosInMiniPlayer,
                ) { settings.playVideosInMiniPlayer = it }
                slider(
                    id = "swipeSensitivity",
                    title = stringResource(Res.string.appearance_mini_player_swipe_sensitivity),
                    valueLabel = "${settings.swipeSensitivity.roundToInt()}${stringResource(Res.string.percent_symbol)}",
                    value = settings.swipeSensitivity,
                    range = 0f..100f,
                    steps = 99,
                    valueFormatter = { "${it.roundToInt()}${stringResource(Res.string.percent_symbol)}" },
                ) { settings.swipeSensitivity = it }
            }
        }
        if (host.platform == SettingsPlatform.DESKTOP) {
            val selectedSliderStyle =
                when (settings.sliderStyle) {
                    SliderStyle.LINEAR -> SliderStyle.SLIM
                    SliderStyle.LINEAR_WAVY -> SliderStyle.WAVY
                    else -> settings.sliderStyle
                }
            val sliderChoices = sliderStyleChoices()
            val backgroundChoices =
                listOf(
                    SettingsChoice(PlayerBackgroundStyle.BLURRED_ARTWORK.name, stringResource(Res.string.blurred_artwork)),
                    SettingsChoice(PlayerBackgroundStyle.SOLID.name, stringResource(Res.string.settings_solid)),
                    SettingsChoice(PlayerBackgroundStyle.GRADIENT.name, stringResource(Res.string.gradient)),
                    SettingsChoice(PlayerBackgroundStyle.ANIMATED_GRADIENT.name, stringResource(Res.string.animated_gradient)),
                    SettingsChoice(PlayerBackgroundStyle.LIQUID.name, stringResource(Res.string.liquid)),
                )
            group("desktopPlayerAppearance", stringResource(Res.string.appearance_player)) {
                if (SettingsPageId.PLAYER_ARTWORK in host.availablePages) {
                    navigation(
                        id = "playerArtwork",
                        title = stringResource(Res.string.artwork),
                        destination = SettingsPageId.PLAYER_ARTWORK,
                        description = stringResource(Res.string.enable_animated_covers_desc),
                    )
                }
                switch(
                    id = "cropAlbumArt",
                    title = stringResource(Res.string.settings_crop_album_art),
                    description = stringResource(Res.string.settings_crop_album_art_description),
                    checked = settings.cropAlbumArt,
                ) { settings.cropAlbumArt = it }
                choice(
                    id = "sliderStyle",
                    title = stringResource(Res.string.slider_style),
                    valueLabel = sliderChoices.first { it.id == selectedSliderStyle.name }.label,
                    choices = sliderChoices,
                    selectedChoiceId = selectedSliderStyle.name,
                ) { selected ->
                    val newStyle =
                        when (SliderStyle.valueOf(selected)) {
                            SliderStyle.WAVY -> SliderStyle.LINEAR_WAVY
                            SliderStyle.SLIM -> SliderStyle.LINEAR
                            else -> SliderStyle.valueOf(selected)
                        }
                    settings.sliderStyle = newStyle
                    settings.sliderTrackThicknessDp = if (newStyle == SliderStyle.LINEAR) 10f else 5f
                }
                slider(
                    id = "sliderThickness",
                    title = stringResource(Res.string.slider_track_thickness),
                    valueLabel = "${settings.sliderTrackThicknessDp.roundToInt()} dp",
                    value = settings.sliderTrackThicknessDp.coerceIn(2f, 10f),
                    range = 2f..10f,
                    steps = 7,
                    valueFormatter = { "${it.roundToInt()} dp" },
                ) { settings.sliderTrackThicknessDp = it }
                choice(
                    id = "playerBackground",
                    title = stringResource(Res.string.player_background_style),
                    valueLabel = backgroundChoices.first { it.id == settings.playerBackgroundStyle.name }.label,
                    choices = backgroundChoices,
                    selectedChoiceId = settings.playerBackgroundStyle.name,
                ) { settings.playerBackgroundStyle = PlayerBackgroundStyle.valueOf(it) }
                switch(
                    id = "swapPlayerControls",
                    title = stringResource(Res.string.settings_swap_player_controls),
                    description = stringResource(Res.string.settings_swap_player_controls_description),
                    checked = settings.swapPlayerControls,
                ) { settings.swapPlayerControls = it }
            }
        }
        if (host.platform == SettingsPlatform.ANDROID) {
            group("gestures", stringResource(Res.string.song_gestures)) {
                switch(
                    id = "swipeToSong",
                    title = stringResource(Res.string.appearance_swipe_song_gesture),
                    description = stringResource(Res.string.appearance_swipe_song_gesture_description),
                    checked = settings.swipeToSong,
                ) { settings.swipeToSong = it }
                switch(
                    id = "swipeToRemoveSong",
                    title = stringResource(Res.string.appearance_swipe_song_gesture_playlists),
                    description = stringResource(Res.string.appearance_swipe_song_gesture_playlists_description),
                    checked = settings.swipeToRemoveSong,
                ) { settings.swipeToRemoveSong = it }
            }
        }
        group("autoPlaylists", stringResource(Res.string.appearance_auto_playlists)) {
            switch("showLiked", stringResource(Res.string.appearance_show_liked_playlist), checked = settings.showLikedPlaylist) {
                settings.showLikedPlaylist = it
            }
            switch(
                "showDownloaded",
                stringResource(Res.string.appearance_show_downloaded_playlist),
                checked = settings.showDownloadedPlaylist,
            ) {
                settings.showDownloadedPlaylist = it
            }
            switch("showTop", stringResource(Res.string.appearance_show_top_playlist), checked = settings.showTopPlaylist) {
                settings.showTopPlaylist = it
            }
            switch("showUploaded", stringResource(Res.string.appearance_show_uploaded_playlist), checked = settings.showUploadedPlaylist) {
                settings.showUploadedPlaylist = it
            }
            switch("showCached", stringResource(Res.string.appearance_show_cached_playlist), checked = settings.showCachedPlaylist) {
                settings.showCachedPlaylist = it
            }
        }
        if (host.platform != SettingsPlatform.DESKTOP) {
            group("misc", stringResource(Res.string.appearance_misc)) {
                switch(
                    id = "haptics",
                    title = stringResource(Res.string.appearance_enable_haptic_feedback),
                    description = stringResource(Res.string.appearance_enable_haptic_feedback_description),
                    checked = settings.enableHapticFeedback,
                ) { settings.enableHapticFeedback = it }
            }
        }
    }

    if (SettingsPageId.FONTS in host.availablePages && (host.fontPrimaryActions.isNotEmpty() || host.fontDownloadActions.isNotEmpty())) {
        builder.page(
            id = SettingsPageId.FONTS,
            title = stringResource(Res.string.fonts),
            subtitle = stringResource(Res.string.fonts),
            icon = MetrolistIcons.Outlined.Tune,
            tone = SettingsTone.ORANGE,
        ) {
            if (host.fontPrimaryActions.isNotEmpty()) {
                group("fonts", stringResource(Res.string.fonts)) {
                    host.fontPrimaryActions.forEach { item ->
                        action(item.id, item.title, item.description, enabled = item.enabled, onClick = item.onClick)
                    }
                }
            }
            if (host.fontDownloadActions.isNotEmpty()) {
                group("downloads", stringResource(Res.string.app_font_downloads)) {
                    host.fontDownloadActions.forEach { item ->
                        action(item.id, item.title, item.description, enabled = item.enabled, onClick = item.onClick)
                    }
                }
            }
        }
    }

    if (SettingsPageId.PLAYER_STYLE in host.availablePages) {
        val thumbnailChoices =
            buildList {
                add(SettingsChoice(PlayerThumbnailStyle.COMPACT.name, stringResource(Res.string.compact_rounded)))
                add(SettingsChoice(PlayerThumbnailStyle.FULLSCREEN.name, stringResource(Res.string.full_screen)))
                if (host.platform == SettingsPlatform.ANDROID) {
                    add(SettingsChoice(PlayerThumbnailStyle.CANVAS.name, stringResource(Res.string.canvas)))
                }
            }
        val selectedThumbnailStyle =
            settings.playerThumbnailStyle.takeIf { style -> thumbnailChoices.any { it.id == style.name } }
                ?: PlayerThumbnailStyle.COMPACT
        val playerTypeChoices =
            listOf(
                SettingsChoice(PlayerType.MODERN.name, stringResource(Res.string.player_type_modern)),
                SettingsChoice(PlayerType.VINTAGE.name, stringResource(Res.string.player_type_vintage)),
            )
        val usesFullscreenThumbnail = selectedThumbnailStyle == PlayerThumbnailStyle.FULLSCREEN
        val playerBackgroundChoices =
            buildList {
                add(SettingsChoice(PlayerBackgroundStyle.BLURRED_ARTWORK.name, stringResource(Res.string.blurred_artwork)))
                add(SettingsChoice(PlayerBackgroundStyle.SOLID.name, stringResource(Res.string.settings_solid)))
                add(SettingsChoice(PlayerBackgroundStyle.GRADIENT.name, stringResource(Res.string.gradient)))
                if (!usesFullscreenThumbnail) {
                    add(SettingsChoice(PlayerBackgroundStyle.ANIMATED_GRADIENT.name, stringResource(Res.string.animated_gradient)))
                }
                add(SettingsChoice(PlayerBackgroundStyle.LIQUID.name, stringResource(Res.string.liquid)))
            }
        val selectedBackground =
            settings.playerBackgroundStyle.takeUnless {
                usesFullscreenThumbnail && it == PlayerBackgroundStyle.ANIMATED_GRADIENT
            } ?: PlayerBackgroundStyle.GRADIENT
        val selectedSliderStyle =
            when (settings.sliderStyle) {
                SliderStyle.LINEAR -> SliderStyle.SLIM
                SliderStyle.LINEAR_WAVY -> SliderStyle.WAVY
                else -> settings.sliderStyle
            }
        val sliderChoices = sliderStyleChoices()
        builder.page(
            id = SettingsPageId.PLAYER_STYLE,
            title = stringResource(Res.string.appearance_player_style),
            subtitle = stringResource(Res.string.appearance_player_style_description),
            icon = MetrolistIcons.Outlined.Tune,
            tone = SettingsTone.ROSE,
        ) {
            group("layout", stringResource(Res.string.layout)) {
                choice(
                    id = "playerThumbnailStyle",
                    title = stringResource(Res.string.player_thumbnail_style),
                    valueLabel = thumbnailChoices.first { it.id == selectedThumbnailStyle.name }.label,
                    choices = thumbnailChoices,
                    selectedChoiceId = selectedThumbnailStyle.name,
                ) { selected ->
                    val style = PlayerThumbnailStyle.valueOf(selected)
                    settings.playerThumbnailStyle = style
                    if (style == PlayerThumbnailStyle.FULLSCREEN &&
                        settings.playerBackgroundStyle == PlayerBackgroundStyle.ANIMATED_GRADIENT
                    ) {
                        settings.playerBackgroundStyle = PlayerBackgroundStyle.GRADIENT
                    }
                }
                choice(
                    id = "playerType",
                    title = stringResource(Res.string.player_type),
                    valueLabel = playerTypeChoices.first { it.id == settings.playerType.name }.label,
                    choices = playerTypeChoices,
                    selectedChoiceId = settings.playerType.name,
                ) { settings.playerType = PlayerType.valueOf(it) }
                switch(
                    id = "immersivePlayer",
                    title = stringResource(Res.string.immersive_player),
                    description = stringResource(Res.string.immersive_player_description),
                    checked = settings.immersivePlayer,
                ) { settings.immersivePlayer = it }
                switch(
                    id = "roundedPlayButton",
                    title = stringResource(Res.string.use_rounded_rect_play_button),
                    description = stringResource(Res.string.settings_rounded_play_button_description),
                    checked = settings.useRoundedRectPlayButton,
                ) { settings.useRoundedRectPlayButton = it }
            }
            group("background", stringResource(Res.string.background)) {
                choice(
                    id = "playerBackground",
                    title = stringResource(Res.string.player_background_style),
                    valueLabel = playerBackgroundChoices.first { it.id == selectedBackground.name }.label,
                    choices = playerBackgroundChoices,
                    selectedChoiceId = selectedBackground.name,
                ) { settings.playerBackgroundStyle = PlayerBackgroundStyle.valueOf(it) }
            }
            group("progress", stringResource(Res.string.progress_bar)) {
                choice(
                    id = "sliderStyle",
                    title = stringResource(Res.string.slider_style),
                    valueLabel = sliderChoices.first { it.id == selectedSliderStyle.name }.label,
                    choices = sliderChoices,
                    selectedChoiceId = selectedSliderStyle.name,
                ) { selected ->
                    val newStyle =
                        when (SliderStyle.valueOf(selected)) {
                            SliderStyle.WAVY -> SliderStyle.LINEAR_WAVY
                            SliderStyle.SLIM -> SliderStyle.LINEAR
                            else -> SliderStyle.valueOf(selected)
                        }
                    settings.sliderStyle = newStyle
                    settings.sliderTrackThicknessDp = if (newStyle == SliderStyle.LINEAR) 32f else 5f
                }
                slider(
                    id = "sliderThickness",
                    title = stringResource(Res.string.slider_track_thickness),
                    valueLabel = "${settings.sliderTrackThicknessDp.roundToInt()} dp",
                    value = settings.sliderTrackThicknessDp.coerceIn(2f, 10f),
                    range = 2f..10f,
                    steps = 7,
                    valueFormatter = { "${it.roundToInt()} dp" },
                ) { settings.sliderTrackThicknessDp = it }
            }
        }
    }

    if (SettingsPageId.PLAYER_ARTWORK in host.availablePages) {
        val resolutionChoices =
            AnimatedCoverResolution.entries.map { resolution ->
                SettingsChoice(
                    resolution.name,
                    stringResource(
                        when (resolution) {
                            AnimatedCoverResolution.LOW_360 -> Res.string.animated_cover_resolution_low
                            AnimatedCoverResolution.MEDIUM_720 -> Res.string.animated_cover_resolution_medium
                            AnimatedCoverResolution.HIGH_1080 -> Res.string.animated_cover_resolution_high
                            AnimatedCoverResolution.ORIGINAL -> Res.string.animated_cover_resolution_original
                        },
                    ),
                )
            }
        builder.page(
            id = SettingsPageId.PLAYER_ARTWORK,
            title = stringResource(Res.string.artwork),
            subtitle = stringResource(Res.string.enable_animated_covers_desc),
            icon = MetrolistIcons.Outlined.Palette,
            tone = SettingsTone.ROSE,
        ) {
            group("sources", stringResource(Res.string.artwork_sources)) {
                switch(
                    id = "animatedCovers",
                    title = stringResource(Res.string.enable_animated_covers),
                    description = stringResource(Res.string.enable_animated_covers_desc),
                    checked = settings.enableAnimatedCovers,
                ) { settings.enableAnimatedCovers = it }
                if (host.platform != SettingsPlatform.IOS) {
                    choice(
                        id = "animatedCoverResolution",
                        title = stringResource(Res.string.animated_cover_resolution),
                        description = stringResource(Res.string.animated_cover_resolution_desc),
                        valueLabel = resolutionChoices.first { it.id == settings.animatedCoverResolution.name }.label,
                        choices = resolutionChoices,
                        selectedChoiceId = settings.animatedCoverResolution.name,
                    ) { settings.animatedCoverResolution = AnimatedCoverResolution.valueOf(it) }
                    switch(
                        id = "appleMusicArtistImages",
                        title = stringResource(Res.string.apple_music_artist_images_title),
                        description = stringResource(Res.string.apple_music_artist_images_description),
                        checked = settings.enableAppleMusicArtistImages,
                    ) { settings.enableAppleMusicArtistImages = it }
                    switch(
                        id = "appleMusicArtistVideos",
                        title = stringResource(Res.string.apple_music_artist_videos_title),
                        description = stringResource(Res.string.apple_music_artist_videos_description),
                        checked = settings.enableAppleMusicArtistVideos,
                    ) { settings.enableAppleMusicArtistVideos = it }
                    choice(
                        id = "appleMusicArtistVideoResolution",
                        title = stringResource(Res.string.apple_music_artist_video_quality_title),
                        description = stringResource(Res.string.apple_music_artist_video_quality_description),
                        valueLabel = resolutionChoices.first { it.id == settings.appleMusicArtistVideoResolution.name }.label,
                        choices = resolutionChoices,
                        selectedChoiceId = settings.appleMusicArtistVideoResolution.name,
                    ) { settings.appleMusicArtistVideoResolution = AnimatedCoverResolution.valueOf(it) }
                }
                if (host.platform == SettingsPlatform.ANDROID) {
                    val canvasQualityChoices =
                        MusicVideoQuality.entries.map { quality ->
                            SettingsChoice(
                                quality.name,
                                if (quality == MusicVideoQuality.AUTO) {
                                    stringResource(Res.string.music_video_quality_auto)
                                } else {
                                    stringResource(Res.string.music_video_quality_resolution, quality.name.drop(1))
                                },
                            )
                        }
                    val canvasModeChoices =
                        listOf(
                            SettingsChoice(YouTubeCanvasMode.SHORT_CLIPS.name, stringResource(Res.string.youtube_canvas_mode_short_clips)),
                            SettingsChoice(YouTubeCanvasMode.FULL_VIDEO.name, stringResource(Res.string.youtube_canvas_mode_full_video)),
                        )
                    choice(
                        id = "youtubeCanvasQuality",
                        title = stringResource(Res.string.youtube_canvas_quality),
                        description = stringResource(Res.string.youtube_canvas_quality_desc),
                        valueLabel = canvasQualityChoices.first { it.id == settings.youtubeCanvasQuality.name }.label,
                        choices = canvasQualityChoices,
                        selectedChoiceId = settings.youtubeCanvasQuality.name,
                    ) { settings.youtubeCanvasQuality = MusicVideoQuality.valueOf(it) }
                    choice(
                        id = "youtubeCanvasMode",
                        title = stringResource(Res.string.youtube_canvas_mode),
                        valueLabel = canvasModeChoices.first { it.id == settings.youtubeCanvasMode.name }.label,
                        choices = canvasModeChoices,
                        selectedChoiceId = settings.youtubeCanvasMode.name,
                    ) { settings.youtubeCanvasMode = YouTubeCanvasMode.valueOf(it) }
                    custom(
                        id = "canvasContentOrder",
                        title = stringResource(Res.string.canvas_content_order),
                        description = stringResource(Res.string.canvas_content_order_desc),
                    ) { CanvasContentOrderSetting() }
                }
            }
        }
    }

    if (SettingsPageId.MINI_PLAYER_STYLE in host.availablePages) {
        val miniPlayerTypeChoices =
            listOf(
                SettingsChoice(MiniPlayerType.MODERN.name, stringResource(Res.string.player_type_modern)),
                SettingsChoice(MiniPlayerType.VINTAGE.name, stringResource(Res.string.player_type_vintage)),
            )
        val miniPlayerBackgroundChoices =
            listOf(
                SettingsChoice("DEFAULT", stringResource(Res.string.themed)),
                SettingsChoice("BLURRED_ARTWORK", stringResource(Res.string.blurred_artwork)),
                SettingsChoice("GRADIENT", stringResource(Res.string.gradient)),
                SettingsChoice("SOLID_BLACK", stringResource(Res.string.solid_black)),
            )
        val selectedMiniPlayerBackground =
            settings.miniPlayerBackgroundStyle.takeIf { selected -> miniPlayerBackgroundChoices.any { it.id == selected } } ?: "DEFAULT"
        builder.page(
            id = SettingsPageId.MINI_PLAYER_STYLE,
            title = stringResource(Res.string.appearance_mini_player),
            subtitle = stringResource(Res.string.miniplayer_style_description),
            icon = MetrolistIcons.Outlined.PlayArrow,
            tone = SettingsTone.ROSE,
        ) {
            group("style", stringResource(Res.string.appearance_style)) {
                choice(
                    id = "miniPlayerType",
                    title = stringResource(Res.string.appearance_mini_player_type),
                    valueLabel = miniPlayerTypeChoices.first { it.id == settings.miniPlayerType.name }.label,
                    choices = miniPlayerTypeChoices,
                    selectedChoiceId = settings.miniPlayerType.name,
                ) { settings.miniPlayerType = MiniPlayerType.valueOf(it) }
                choice(
                    id = "miniPlayerBackground",
                    title = stringResource(Res.string.player_background_style),
                    valueLabel = miniPlayerBackgroundChoices.first { it.id == selectedMiniPlayerBackground }.label,
                    choices = miniPlayerBackgroundChoices,
                    selectedChoiceId = selectedMiniPlayerBackground,
                ) { settings.miniPlayerBackgroundStyle = it }
            }
        }
    }

    val audioQualityChoices =
        listOf(
            SettingsChoice("LOW", stringResource(Res.string.audio_quality_low)),
            SettingsChoice("AUTO", stringResource(Res.string.audio_quality_auto)),
            SettingsChoice("HIGH", stringResource(Res.string.audio_quality_high)),
        )
    val musicVideoQualityChoices =
        listOf(
            SettingsChoice(MusicVideoQuality.AUTO.name, stringResource(Res.string.audio_quality_auto)),
            SettingsChoice(MusicVideoQuality.P2160.name, "4K (2160p)"),
            SettingsChoice(MusicVideoQuality.P1080.name, "1080p"),
            SettingsChoice(MusicVideoQuality.P720.name, "720p"),
            SettingsChoice(MusicVideoQuality.P480.name, "480p"),
        )
    builder.page(
        id = SettingsPageId.PLAYER,
        title = stringResource(Res.string.player_settings_title),
        subtitle = stringResource(Res.string.settings_player_audio_description),
        icon = MetrolistIcons.Outlined.PlayArrow,
        tone = SettingsTone.ROSE,
    ) {
        group("audio", stringResource(Res.string.general)) {
            choice(
                id = "audioQuality",
                title = stringResource(Res.string.audio_quality),
                valueLabel = audioQualityChoices.firstOrNull { it.id == settings.audioQuality }?.label,
                choices = audioQualityChoices,
                selectedChoiceId = settings.audioQuality,
            ) {
                settings.audioQuality = it
                host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            }
            if (host.platform != SettingsPlatform.IOS) {
                choice(
                    id = "musicVideoQuality",
                    title = stringResource(Res.string.music_video_quality),
                    description = stringResource(Res.string.music_video_quality_desc),
                    valueLabel = musicVideoQualityChoices.firstOrNull { it.id == settings.musicVideoQuality.name }?.label,
                    choices = musicVideoQualityChoices,
                    selectedChoiceId = settings.musicVideoQuality.name,
                ) { choiceId ->
                    runCatching { MusicVideoQuality.valueOf(choiceId) }.getOrNull()?.let {
                        settings.musicVideoQuality = it
                    }
                }
            }
            switch("audioNormalization", stringResource(Res.string.audio_normalization), checked = settings.audioNormalization) {
                settings.audioNormalization = it
                host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            }
            switch(
                id = "skipSilence",
                title = stringResource(Res.string.skip_silence),
                description = stringResource(Res.string.skip_silence_desc),
                checked = settings.skipSilence,
            ) {
                settings.skipSilence = it
                host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            }
            switch(
                id = "autoSkipOnError",
                title = stringResource(Res.string.auto_skip_next_on_error),
                description = stringResource(Res.string.auto_skip_next_on_error_desc),
                checked = settings.autoSkipNextOnError,
            ) { settings.autoSkipNextOnError = it }
            slider(
                id = "seekDuration",
                title = stringResource(Res.string.seek_duration),
                description =
                    stringResource(
                        when (host.platform) {
                            SettingsPlatform.DESKTOP -> Res.string.seek_duration_description
                            SettingsPlatform.ANDROID -> Res.string.seek_duration_description_android
                            SettingsPlatform.IOS -> Res.string.seek_duration_description_skip_controls
                        },
                    ),
                valueLabel = stringResource(Res.string.settings_seconds_value, settings.seekDurationSeconds),
                value = settings.seekDurationSeconds.toFloat(),
                range = 5f..30f,
                steps = 4,
                valueFormatter = { stringResource(Res.string.settings_seconds_value, it.roundToInt()) },
            ) { settings.seekDurationSeconds = it.roundToInt() }
        }
        if (host.platform != SettingsPlatform.IOS) {
            group("crossfade", stringResource(Res.string.crossfade)) {
                if (host.platform == SettingsPlatform.DESKTOP) {
                    val playbackSpeed = host.playbackSpeedOverride ?: settings.playbackSpeed
                    slider(
                        id = "playbackSpeed",
                        title = stringResource(Res.string.playback_speed),
                        description = host.playbackSpeedDescription,
                        valueLabel = stringResource(Res.string.playback_speed_value, formatPlaybackSpeed(playbackSpeed)),
                        value = playbackSpeed.coerceIn(0.5f, 2f),
                        range = 0.5f..2f,
                        steps = 29,
                        enabled = host.playbackSpeedEnabled,
                        valueFormatter = { stringResource(Res.string.playback_speed_value, formatPlaybackSpeed(it)) },
                    ) { value ->
                        val rounded = (value * 20).roundToInt() / 20f
                        settings.playbackSpeed = rounded
                        host.onFloatSettingChanged(SettingsChangeEffect.PLAYBACK_SPEED, rounded)
                    }
                }
                switch(
                    id = "crossfadeEnabled",
                    title = stringResource(Res.string.crossfade),
                    description = stringResource(Res.string.track_transition_fade_desc),
                    checked = settings.crossfadeEnabled,
                ) {
                    settings.crossfadeEnabled = it
                    host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
                }
                if (settings.crossfadeEnabled) {
                    slider(
                        id = "crossfadeDuration",
                        title = stringResource(Res.string.crossfade_duration),
                        valueLabel =
                            stringResource(Res.string.settings_seconds_value, settings.crossfadeDuration.roundToInt()),
                        value = settings.crossfadeDuration,
                        range = 1f..15f,
                        steps = 13,
                        valueFormatter = { stringResource(Res.string.settings_seconds_value, it.roundToInt()) },
                    ) {
                        settings.crossfadeDuration = it.roundToInt().toFloat()
                        host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
                    }
                }
                switch(
                    id = "crossfadeGapless",
                    title = stringResource(Res.string.crossfade_gapless),
                    description = stringResource(Res.string.crossfade_gapless_desc),
                    checked = settings.crossfadeGapless,
                ) {
                    settings.crossfadeGapless = it
                    host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
                }
            }
        }
        group("queue", stringResource(Res.string.queue)) {
            switch(
                id = "persistentQueue",
                title = stringResource(Res.string.persistent_queue),
                description = stringResource(Res.string.persistent_queue_desc),
                checked = settings.persistentQueue,
            ) { settings.persistentQueue = it }
            if (settings.persistentQueue) {
                switch(
                    id = "promptContinuePlayback",
                    title = stringResource(Res.string.prompt_continue_playback),
                    description = stringResource(Res.string.prompt_continue_playback_desc),
                    checked = settings.promptContinuePlayback,
                ) { settings.promptContinuePlayback = it }
            }
            switch(
                id = "persistentShuffle",
                title = stringResource(Res.string.persistent_shuffle_title),
                description = stringResource(Res.string.persistent_shuffle_desc),
                checked = settings.persistentShuffleAcrossQueues,
            ) { settings.persistentShuffleAcrossQueues = it }
            switch(
                id = "preventDuplicates",
                title = stringResource(Res.string.prevent_duplicate_tracks_in_queue),
                description = stringResource(Res.string.prevent_duplicate_tracks_in_queue_desc),
                checked = settings.preventDuplicateTracksInQueue,
            ) { settings.preventDuplicateTracksInQueue = it }
            switch(
                id = "autoLoadMore",
                title = stringResource(Res.string.auto_load_more),
                description = stringResource(Res.string.auto_load_more_desc),
                checked = settings.autoLoadMore,
            ) { settings.autoLoadMore = it }
            switch(
                id = "disableLoadMoreOnRepeatAll",
                title = stringResource(Res.string.disable_load_more_when_repeat_all),
                description = stringResource(Res.string.disable_load_more_when_repeat_all_desc),
                checked = settings.disableLoadMoreWhenRepeatAll,
            ) { settings.disableLoadMoreWhenRepeatAll = it }
            switch(
                id = "rememberShuffleRepeat",
                title = stringResource(Res.string.remember_shuffle_and_repeat),
                description = stringResource(Res.string.remember_shuffle_and_repeat_desc),
                checked = settings.rememberShuffleAndRepeat,
            ) { settings.rememberShuffleAndRepeat = it }
            switch(
                id = "autoDownloadOnLike",
                title = stringResource(Res.string.auto_download_on_like),
                checked = settings.autoDownloadOnLike,
            ) { enabled ->
                if (host.platform == SettingsPlatform.ANDROID) {
                    host.onSettingChanged(SettingsChangeEffect.AUTO_DOWNLOAD_ON_LIKE, enabled)
                } else {
                    settings.autoDownloadOnLike = enabled
                }
            }
        }
        if (host.platform == SettingsPlatform.DESKTOP) {
            group("playerInterface", stringResource(Res.string.settings_player_interface)) {
                switch(
                    id = "roundedPlayButton",
                    title = stringResource(Res.string.use_rounded_rect_play_button),
                    description = stringResource(Res.string.settings_rounded_play_button_description),
                    checked = settings.useRoundedRectPlayButton,
                ) { settings.useRoundedRectPlayButton = it }
            }
        } else {
            group("device", stringResource(Res.string.appearance_misc)) {
                if (host.platform == SettingsPlatform.ANDROID) {
                    switch(
                        "stopOnTaskClear",
                        stringResource(Res.string.stop_music_on_task_clear),
                        checked = settings.stopMusicOnTaskClear,
                    ) {
                        settings.stopMusicOnTaskClear = it
                    }
                }
                val choices =
                    listOf(
                        SettingsChoice(KeepScreenOnMode.NEVER.name, stringResource(Res.string.none)),
                        SettingsChoice(KeepScreenOnMode.PLAYER.name, stringResource(Res.string.appearance_player)),
                        SettingsChoice(KeepScreenOnMode.LYRICS.name, stringResource(Res.string.lyrics)),
                        SettingsChoice(
                            KeepScreenOnMode.PLAYER_AND_LYRICS.name,
                            stringResource(
                                Res.string.keep_screen_on_both,
                                stringResource(Res.string.lyrics),
                                stringResource(Res.string.appearance_player),
                            ),
                        ),
                    )
                choice(
                    id = "keepScreenOnMode",
                    title = stringResource(Res.string.keep_screen_on),
                    valueLabel = choices.first { it.id == settings.keepScreenOnMode.name }.label,
                    choices = choices,
                    selectedChoiceId = settings.keepScreenOnMode.name,
                ) { settings.keepScreenOnMode = KeepScreenOnMode.valueOf(it) }
            }
        }
    }

    builder.page(
        id = SettingsPageId.CONTENT,
        title = stringResource(Res.string.settings_content_title),
        subtitle = stringResource(Res.string.settings_content_description),
        icon = MetrolistIcons.Outlined.Language,
        tone = SettingsTone.ROSE,
    ) {
        val contentLanguageChoices = host.hostChoices[SettingsHostChoice.CONTENT_LANGUAGE].orEmpty()
        val contentCountryChoices = host.hostChoices[SettingsHostChoice.CONTENT_COUNTRY].orEmpty()
        val appLanguageChoices = host.hostChoices[SettingsHostChoice.APP_LANGUAGE].orEmpty()
        if (contentLanguageChoices.isNotEmpty() || contentCountryChoices.isNotEmpty() || appLanguageChoices.isNotEmpty()) {
            group("localization", stringResource(Res.string.settings_localization)) {
                if (contentLanguageChoices.isNotEmpty()) {
                    choice(
                        id = "contentLanguage",
                        title = stringResource(Res.string.settings_content_language),
                        valueLabel =
                            contentLanguageChoices.firstOrNull { it.id == settings.contentLanguage }?.label ?: settings.contentLanguage,
                        choices = contentLanguageChoices,
                        selectedChoiceId = settings.contentLanguage,
                    ) { host.onHostChoiceSelected(SettingsHostChoice.CONTENT_LANGUAGE, it) }
                }
                if (contentCountryChoices.isNotEmpty()) {
                    choice(
                        id = "contentCountry",
                        title = stringResource(Res.string.settings_content_country),
                        valueLabel =
                            contentCountryChoices.firstOrNull { it.id == settings.contentCountry }?.label ?: settings.contentCountry,
                        choices = contentCountryChoices,
                        selectedChoiceId = settings.contentCountry,
                    ) { host.onHostChoiceSelected(SettingsHostChoice.CONTENT_COUNTRY, it) }
                }
                if (appLanguageChoices.isNotEmpty()) {
                    choice(
                        id = "appLanguage",
                        title = stringResource(Res.string.app_language),
                        valueLabel = appLanguageChoices.firstOrNull { it.id == settings.appLanguage }?.label ?: settings.appLanguage,
                        choices = appLanguageChoices,
                        selectedChoiceId = settings.appLanguage,
                    ) { host.onHostChoiceSelected(SettingsHostChoice.APP_LANGUAGE, it) }
                }
            }
        }
        group("filtering", stringResource(Res.string.content_filters_filtering)) {
            switch(
                id = "hideExplicit",
                title = stringResource(Res.string.hide_explicit),
                description = stringResource(Res.string.hide_explicit_desc),
                checked = settings.hideExplicit,
            ) {
                settings.hideExplicit = it
                if (it) settings.explicitOnly = false
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            switch(
                id = "explicitOnly",
                title = stringResource(Res.string.explicit_only),
                description = stringResource(Res.string.explicit_only_desc),
                checked = settings.explicitOnly,
            ) {
                settings.explicitOnly = it
                if (it) settings.hideExplicit = false
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            switch(
                id = "blockAiArtists",
                title = stringResource(Res.string.block_ai_slop_artists),
                description = stringResource(Res.string.block_ai_slop_artists_desc),
                checked = settings.blockAiSlopArtists,
                secondaryAction = host.blockAiSlopSourceAction,
            ) {
                settings.blockAiSlopArtists = it
                BlockedContent.contentFiltersChanged()
                if (it) scope.launch { BlockedContent.refreshAiSlopBlocklist(force = true) }
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            switch(
                id = "hideVideoSongs",
                title = stringResource(Res.string.hide_video_songs),
                description = stringResource(Res.string.hide_video_songs_desc),
                checked = settings.hideVideoSongs,
            ) {
                settings.hideVideoSongs = it
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            switch(
                id = "hideNonMusicalVideos",
                title = stringResource(Res.string.hide_non_musical_videos),
                description = stringResource(Res.string.hide_non_musical_videos_desc),
                checked = settings.hideNonMusicalVideos,
            ) {
                settings.hideNonMusicalVideos = it
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            switch(
                id = "hideShortSongs",
                title = stringResource(Res.string.hide_short_songs),
                description = stringResource(Res.string.hide_short_songs_desc),
                checked = settings.hideShortSongs,
            ) {
                settings.hideShortSongs = it
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            if (settings.hideShortSongs) {
                slider(
                    id = "minimumDuration",
                    title = stringResource(Res.string.minimum_song_duration),
                    description = stringResource(Res.string.minimum_song_duration_desc, settings.minimumSongDurationSeconds),
                    valueLabel = "${settings.minimumSongDurationSeconds} s",
                    value = settings.minimumSongDurationSeconds.toFloat(),
                    range = 15f..180f,
                    steps = 10,
                    valueFormatter = { "${it.roundToInt()} s" },
                ) {
                    settings.minimumSongDurationSeconds = it.roundToInt()
                    BlockedContent.contentFiltersChanged()
                    host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
                }
            }
            switch(
                id = "hidePodcasts",
                title = stringResource(Res.string.hide_podcasts),
                description = stringResource(Res.string.hide_podcasts_desc),
                checked = settings.hidePodcasts,
            ) {
                settings.hidePodcasts = it
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
        }
        group("artistDisplay", stringResource(Res.string.content_filters_artist_display)) {
            switch(
                id = "artistPhotos",
                title = stringResource(Res.string.settings_show_artist_photos),
                description = stringResource(Res.string.settings_show_artist_photos_description),
                checked = settings.showArtistPhotos,
            ) { settings.showArtistPhotos = it }
            switch(
                id = "subscriberCount",
                title = stringResource(Res.string.show_subscriber_count),
                description = stringResource(Res.string.show_subscriber_count_desc),
                checked = settings.showArtistSubscriberCount,
            ) { settings.showArtistSubscriberCount = it }
            switch(
                id = "monthlyListeners",
                title = stringResource(Res.string.show_monthly_listeners),
                description = stringResource(Res.string.show_monthly_listeners_desc),
                checked = settings.showMonthlyListeners,
            ) { settings.showMonthlyListeners = it }
        }
        val artistIconSourceChoices = host.hostChoices[SettingsHostChoice.ARTIST_ICON_SOURCE].orEmpty()
        val artistBannerSourceChoices = host.hostChoices[SettingsHostChoice.ARTIST_BANNER_SOURCE].orEmpty()
        if (artistIconSourceChoices.isNotEmpty() || artistBannerSourceChoices.isNotEmpty()) {
            group("artistSources", stringResource(Res.string.settings_artist_sources)) {
                if (artistIconSourceChoices.isNotEmpty()) {
                    choice(
                        id = "artistIconSource",
                        title = stringResource(Res.string.settings_artist_icon_source),
                        description = stringResource(Res.string.settings_artist_icon_source_description),
                        valueLabel = artistIconSourceChoices.firstOrNull { it.id == settings.artistIconSource }?.label,
                        choices = artistIconSourceChoices,
                        selectedChoiceId = settings.artistIconSource,
                    ) { host.onHostChoiceSelected(SettingsHostChoice.ARTIST_ICON_SOURCE, it) }
                }
                if (artistBannerSourceChoices.isNotEmpty()) {
                    choice(
                        id = "artistBannerSource",
                        title = stringResource(Res.string.settings_artist_banner_source),
                        description = stringResource(Res.string.settings_artist_banner_source_description),
                        valueLabel = artistBannerSourceChoices.firstOrNull { it.id == settings.artistBannerSource }?.label,
                        choices = artistBannerSourceChoices,
                        selectedChoiceId = settings.artistBannerSource,
                    ) { host.onHostChoiceSelected(SettingsHostChoice.ARTIST_BANNER_SOURCE, it) }
                }
                switch(
                    id = "lastFmPhotoAutoCycle",
                    title = stringResource(Res.string.settings_lastfm_photo_auto_cycle),
                    description = stringResource(Res.string.settings_lastfm_photo_auto_cycle_description),
                    checked = settings.lastFmPhotoAutoCycle,
                ) { host.onSettingChanged(SettingsChangeEffect.ARTIST_PHOTO_AUTO_CYCLE, it) }
                slider(
                    id = "lastFmPhotoCycleInterval",
                    title = stringResource(Res.string.settings_lastfm_photo_cycle_interval),
                    valueLabel = stringResource(Res.string.settings_seconds_value, settings.lastFmPhotoCycleInterval.roundToInt()),
                    value = settings.lastFmPhotoCycleInterval.coerceIn(3f, 30f),
                    range = 3f..30f,
                    steps = 26,
                    enabled = settings.lastFmPhotoAutoCycle,
                    valueFormatter = { stringResource(Res.string.settings_seconds_value, it.roundToInt()) },
                ) { host.onFloatSettingChanged(SettingsChangeEffect.ARTIST_PHOTO_CYCLE_INTERVAL, it.roundToInt().toFloat()) }
            }
        }
        if (host.homeSections.isNotEmpty()) {
            group(
                id = "homeSections",
                title = stringResource(Res.string.settings_home_sections),
                description = stringResource(Res.string.settings_home_sections_description),
            ) {
                host.homeSections.forEach { section ->
                    switch(
                        id = "homeSection:${section.id}",
                        title = section.title,
                        description = section.description,
                        checked = section.visible,
                    ) { visible -> host.onHomeSectionVisibilityChanged(section.preferenceKey, visible) }
                }
            }
        }
    }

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
    builder.page(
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
        builder.page(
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
        builder.page(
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
        builder.page(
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

    val historyChoices =
        listOf(5f, 10f, 15f, 30f, 60f).map { seconds ->
            SettingsChoice(seconds.toInt().toString(), "${seconds.toInt()} s")
        }
    builder.page(
        id = SettingsPageId.PRIVACY,
        title = stringResource(Res.string.privacy_settings_title),
        subtitle = stringResource(Res.string.settings_privacy_description),
        icon = MetrolistIcons.Outlined.Security,
        tone = SettingsTone.CYAN,
    ) {
        group("history", stringResource(Res.string.history)) {
            switch("pauseListenHistory", stringResource(Res.string.pause_listen_history), checked = settings.pauseListenHistory) {
                settings.pauseListenHistory = it
            }
            switch(
                id = "queueOfflineHistory",
                title = stringResource(Res.string.queue_youtube_history_when_offline),
                description = stringResource(Res.string.queue_youtube_history_when_offline_desc),
                checked = settings.queueYouTubeHistoryWhenOffline,
            ) { settings.queueYouTubeHistoryWhenOffline = it }
            if (!settings.pauseListenHistory) {
                choice(
                    id = "historyDuration",
                    title = stringResource(Res.string.history_duration),
                    description = stringResource(Res.string.history_duration_desc),
                    valueLabel = "${settings.historyDuration.roundToInt()} s",
                    choices = historyChoices,
                    selectedChoiceId = settings.historyDuration.roundToInt().toString(),
                ) { settings.historyDuration = it.toFloat() }
            }
            switch("pauseSearchHistory", stringResource(Res.string.pause_search_history), checked = settings.pauseSearchHistory) {
                settings.pauseSearchHistory = it
            }
            host.onClearSearchHistory?.let { clearSearchHistory ->
                action(
                    id = "clearSearchHistory",
                    title = stringResource(Res.string.clear_search_history),
                    description = stringResource(Res.string.settings_clear_search_history_description),
                    confirmationMessage = stringResource(Res.string.settings_clear_search_history_confirm_message),
                    onClick = clearSearchHistory,
                )
            }
            if (host.platform == SettingsPlatform.ANDROID) {
                switch(
                    id = "blockScreenshots",
                    title = stringResource(Res.string.block_screenshots),
                    description = stringResource(Res.string.block_screenshots_desc),
                    checked = settings.blockScreenshots,
                ) { settings.blockScreenshots = it }
            }
            if (SettingsPageId.HIDDEN_LIBRARY_ITEMS in host.availablePages) {
                navigation(
                    id = "hiddenItems",
                    title = stringResource(Res.string.hidden_playlists),
                    destination = SettingsPageId.HIDDEN_LIBRARY_ITEMS,
                    description = stringResource(Res.string.hidden_playlists_desc),
                )
            }
        }
        group("diagnostics", stringResource(Res.string.privacy_diagnostics)) {
            switch(
                id = "sentry",
                title = stringResource(Res.string.sentry_error_reporting),
                description = stringResource(Res.string.sentry_error_reporting_desc),
                checked = settings.sentryEnabled,
            ) {
                host.onSettingChanged(SettingsChangeEffect.SENTRY, it)
            }
            if (host.platform != SettingsPlatform.ANDROID) {
                switch(
                    id = "diagnosticLogging",
                    title = stringResource(Res.string.settings_diagnostic_logging),
                    description = stringResource(Res.string.settings_diagnostic_logging_description),
                    checked = settings.enableLogging,
                ) {
                    settings.enableLogging = it
                    host.onSettingChanged(SettingsChangeEffect.LOGGING, it)
                }
            }
            host.privacyDiagnosticActions.forEach { item ->
                action(item.id, item.title, item.description, enabled = item.enabled, onClick = item.onClick)
            }
        }
        group("blocklists", stringResource(Res.string.privacy_blocklists)) {
            if (SettingsPageId.BLOCKED_SONGS in host.availablePages) {
                navigation(
                    id = "blockedSongs",
                    title = stringResource(Res.string.blocked_songs),
                    destination = SettingsPageId.BLOCKED_SONGS,
                    description = stringResource(Res.string.blocked_songs_desc),
                )
            }
            if (SettingsPageId.BLOCKED_ARTISTS in host.availablePages) {
                navigation(
                    id = "blockedArtists",
                    title = stringResource(Res.string.blocked_artists),
                    destination = SettingsPageId.BLOCKED_ARTISTS,
                    description = stringResource(Res.string.blocked_artists_desc),
                )
            }
        }
    }

    if (SettingsPageId.HIDDEN_LIBRARY_ITEMS in host.availablePages) {
        val hiddenItems = remember(hiddenItemsVersion) { HiddenLibraryItems.all() }
        builder.page(
            id = SettingsPageId.HIDDEN_LIBRARY_ITEMS,
            title = stringResource(Res.string.hidden_playlists),
            subtitle = stringResource(Res.string.hidden_playlists_desc),
            icon = MetrolistIcons.Filled.Visibility,
            tone = SettingsTone.CYAN,
        ) {
            group("hiddenItems", stringResource(Res.string.hidden_playlists)) {
                if (hiddenItems.isEmpty()) {
                    action(
                        id = "empty",
                        title = stringResource(Res.string.hidden_playlists_empty),
                        description = stringResource(Res.string.hidden_playlists_empty_desc),
                        enabled = false,
                        onClick = {},
                    )
                } else {
                    hiddenItems.forEach { item ->
                        val typeLabel =
                            when (item.type) {
                                HiddenLibraryItemType.AUTO -> stringResource(Res.string.hidden_item_type_auto)
                                HiddenLibraryItemType.PLAYLIST -> stringResource(Res.string.playlist)
                                HiddenLibraryItemType.ALBUM -> stringResource(Res.string.album)
                                HiddenLibraryItemType.ARTIST -> stringResource(Res.string.artist)
                                HiddenLibraryItemType.PODCAST -> stringResource(Res.string.podcast)
                                HiddenLibraryItemType.OTHER -> stringResource(Res.string.hidden_item_type_other)
                            }
                        action(
                            id = "hidden:${item.type}:${item.id}",
                            title = item.title,
                            description =
                                item.author ?: item.subtitle ?: stringResource(
                                    Res.string.hidden_item_fallback,
                                    typeLabel,
                                    item.id,
                                ),
                        ) { HiddenLibraryItems.restore(item.key) }
                    }
                }
            }
        }
    }

    if (SettingsPageId.BLOCKED_SONGS in host.availablePages) {
        val blockedSongs = remember(blockedContentVersion) { BlockedContent.songs() }
        builder.page(
            id = SettingsPageId.BLOCKED_SONGS,
            title = stringResource(Res.string.blocked_songs),
            subtitle = stringResource(Res.string.blocked_songs_desc),
            icon = MetrolistIcons.Outlined.Block,
            tone = SettingsTone.CYAN,
        ) {
            group("blockedSongs", stringResource(Res.string.blocked_songs)) {
                if (blockedSongs.isEmpty()) {
                    action(
                        id = "empty",
                        title = stringResource(Res.string.blocked_songs_empty),
                        description = stringResource(Res.string.blocked_songs_empty_desc),
                        enabled = false,
                        onClick = {},
                    )
                } else {
                    blockedSongs.forEach { song ->
                        action(
                            id = "blockedSong:${song.id}",
                            title = song.title,
                            description = song.artistNames.joinToString(", ").ifBlank { song.id },
                        ) {
                            if (!SongLikeState.removeDislike(song.id)) BlockedContent.unblockSong(song.id)
                        }
                    }
                }
            }
        }
    }

    if (SettingsPageId.BLOCKED_ARTISTS in host.availablePages) {
        val blockedArtists = remember(blockedContentVersion) { BlockedContent.artists() }
        builder.page(
            id = SettingsPageId.BLOCKED_ARTISTS,
            title = stringResource(Res.string.blocked_artists),
            subtitle = stringResource(Res.string.blocked_artists_desc),
            icon = MetrolistIcons.Outlined.Block,
            tone = SettingsTone.CYAN,
        ) {
            group("blockedArtists", stringResource(Res.string.blocked_artists)) {
                if (blockedArtists.isEmpty()) {
                    action(
                        id = "empty",
                        title = stringResource(Res.string.blocked_artists_empty),
                        description = stringResource(Res.string.blocked_artists_empty_desc),
                        enabled = false,
                        onClick = {},
                    )
                } else {
                    blockedArtists.forEach { artist ->
                        custom(id = "blockedArtist:${artist.id}", title = artist.name) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = artist.name,
                                    modifier = Modifier.weight(1f).clickable { host.onOpenArtist(artist.id) },
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                IconButton(onClick = { BlockedContent.unblockArtist(artist.id) }) {
                                    Icon(MetrolistIcons.Filled.Remove, stringResource(Res.string.unblock))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun customPage(
        id: SettingsPageId,
        title: String,
        subtitle: String,
        icon: ImageVector,
        tone: SettingsTone,
    ) {
        if (id in host.availablePages) builder.customPage(id, title, subtitle, icon, tone)
    }

    customPage(
        SettingsPageId.ANDROID_AUTO,
        stringResource(Res.string.android_auto_title),
        stringResource(Res.string.settings_android_auto_description),
        MetrolistIcons.Outlined.Settings,
        SettingsTone.ORANGE,
    )
    customPage(
        SettingsPageId.STORAGE,
        stringResource(Res.string.storage),
        host.storageSummary ?: stringResource(Res.string.settings_storage_description),
        MetrolistIcons.Outlined.Storage,
        SettingsTone.GOLD,
    )
    customPage(
        SettingsPageId.BACKUP_RESTORE,
        stringResource(Res.string.backup_restore_title),
        stringResource(Res.string.settings_backup_restore_description),
        MetrolistIcons.Outlined.SettingsBackupRestore,
        SettingsTone.GOLD,
    )
    customPage(
        SettingsPageId.UPDATES,
        stringResource(Res.string.settings_updates_title),
        host.updateSummary ?: stringResource(Res.string.updates_no_updates),
        MetrolistIcons.Outlined.Update,
        SettingsTone.NEUTRAL,
    )
    customPage(
        SettingsPageId.DEVTOOLS,
        stringResource(Res.string.devtools_title),
        stringResource(Res.string.devtools_description),
        MetrolistIcons.Outlined.Settings,
        SettingsTone.NEUTRAL,
    )
    customPage(
        SettingsPageId.ABOUT,
        stringResource(Res.string.settings_about_title),
        stringResource(Res.string.about),
        MetrolistIcons.Outlined.Info,
        SettingsTone.NEUTRAL,
    )
    customPage(
        SettingsPageId.SUPPORTED_LINKS,
        stringResource(Res.string.settings_open_supported_links_title),
        stringResource(Res.string.settings_open_supported_links_description),
        MetrolistIcons.Outlined.AddLink,
        SettingsTone.BLUE,
    )

    builder.rootGroup(
        stringResource(Res.string.settings_interface),
        *listOfNotNull(
            SettingsPageId.APPEARANCE,
            SettingsPageId.ANDROID_AUTO.takeIf { it in host.availablePages },
        ).toTypedArray(),
    )
    builder.rootGroup(
        stringResource(Res.string.settings_playback),
        SettingsPageId.PLAYER,
        SettingsPageId.CONTENT,
        SettingsPageId.LYRICS,
    )
    builder.rootGroup(stringResource(Res.string.settings_privacy_security), SettingsPageId.PRIVACY)
    builder.rootGroup(
        stringResource(Res.string.settings_storage_data),
        *listOf(SettingsPageId.STORAGE, SettingsPageId.BACKUP_RESTORE)
            .filter {
                it in host.availablePages
            }.toTypedArray(),
    )
    builder.rootGroup(
        stringResource(Res.string.settings_application_about),
        *listOf(SettingsPageId.SUPPORTED_LINKS, SettingsPageId.UPDATES, SettingsPageId.DEVTOOLS, SettingsPageId.ABOUT)
            .filter { it in host.availablePages }
            .toTypedArray(),
    )
    return builder.build()
}

@Composable
private fun CompactSettingsHome(
    registry: SettingsUiRegistry,
    host: SharedSettingsHost,
    onPageSelected: (SettingsPageId) -> Unit,
    onSearchResultSelected: (SettingsPageId, String?) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeTopAppBar(
                title = {
                    when {
                        host.title != null -> Text(host.title)
                        host.platform != SettingsPlatform.DESKTOP -> Text(stringResource(Res.string.settings))
                        else -> Unit
                    }
                },
                navigationIcon = {
                    if (host.platform != SettingsPlatform.DESKTOP) {
                        IconButton(onClick = host.onClose) {
                            Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                        }
                    }
                },
                actions = {
                    if (host.platform == SettingsPlatform.DESKTOP) {
                        IconButton(onClick = host.onClose) {
                            Icon(MetrolistIcons.Default.Close, stringResource(Res.string.close))
                        }
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        SettingsHomeList(
            registry = registry,
            customPageIcons = host.customPageIcons,
            showIconContainers = host.showIconContainers,
            onPageSelected = onPageSelected,
            onSearchResultSelected = onSearchResultSelected,
            contentPadding =
                PaddingValues(
                    top = padding.calculateTopPadding() + 12.dp,
                    bottom = 24.dp + host.bottomContentPadding,
                ),
        )
    }
}

@Composable
private fun CompactSettingsDetail(
    page: SettingsPageRegistration,
    host: SharedSettingsHost,
    highlightedItemId: String?,
    onBack: () -> Unit,
    onNavigate: (SettingsPageId) -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeTopAppBar(
                title = { Text(page.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        if (page.custom) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(top = padding.calculateTopPadding(), bottom = host.bottomContentPadding),
            ) {
                host.pageContent(page.id)
            }
        } else {
            SettingsPageList(
                page = page,
                highlightedItemId = highlightedItemId,
                onNavigate = onNavigate,
                onSettingValueChanged = onSettingValueChanged,
                contentPadding =
                    PaddingValues(
                        top = padding.calculateTopPadding() + 12.dp,
                        bottom = 24.dp + host.bottomContentPadding,
                    ),
            )
        }
    }
}

@Composable
private fun SettingsNavigationPane(
    registry: SettingsUiRegistry,
    selectedPageId: SettingsPageId?,
    onPageSelected: (SettingsPageId) -> Unit,
    onSearchResultSelected: (SettingsPageId, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
        var query by rememberSaveable { mutableStateOf("") }
        SettingsSearchField(query = query, onQueryChange = { query = it })
        Spacer(Modifier.height(16.dp))
        if (query.isBlank()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                registry.rootGroups.filter { it.pages.isNotEmpty() }.forEach { group ->
                    item(group.title) {
                        Text(
                            text = group.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                        )
                    }
                    items(group.pages.size, key = { group.pages[it].name }) { index ->
                        val pageId = group.pages[index]
                        registry[pageId]?.let { page ->
                            NavigationPaneItem(
                                page = page,
                                selected = pageId == selectedPageId,
                                first = index == 0,
                                last = index == group.pages.lastIndex,
                                onClick = { onPageSelected(pageId) },
                            )
                        }
                    }
                }
            }
        } else {
            SettingsSearchResults(
                registry = registry,
                query = query,
                onResultSelected = onSearchResultSelected,
                compact = true,
            )
        }
    }
}

@Composable
private fun SettingsHomeList(
    registry: SettingsUiRegistry,
    customPageIcons: Map<SettingsPageId, @Composable (Color) -> Unit>,
    showIconContainers: Boolean,
    onPageSelected: (SettingsPageId) -> Unit,
    onSearchResultSelected: (SettingsPageId, String?) -> Unit,
    contentPadding: PaddingValues,
) {
    var query by rememberSaveable { mutableStateOf("") }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item("search") {
            SettingsSearchField(
                query = query,
                onQueryChange = { query = it },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (query.isBlank()) {
            registry.rootGroups.filter { it.pages.isNotEmpty() }.forEach { group ->
                item(group.title) {
                    SettingsRootGroup(group, registry, customPageIcons, showIconContainers, onPageSelected)
                }
            }
        } else {
            item("results") {
                SettingsSearchResults(
                    registry = registry,
                    query = query,
                    onResultSelected = onSearchResultSelected,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsDetailPane(
    page: SettingsPageRegistration,
    host: SharedSettingsHost,
    highlightedItemId: String?,
    onNavigate: (SettingsPageId) -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    if (page.custom) {
        host.pageContent(page.id)
    } else {
        SettingsPageList(
            page = page,
            highlightedItemId = highlightedItemId,
            onNavigate = onNavigate,
            onSettingValueChanged = onSettingValueChanged,
            contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp + host.bottomContentPadding),
        )
    }
}

@Composable
private fun SettingsPageList(
    page: SettingsPageRegistration,
    highlightedItemId: String?,
    onNavigate: (SettingsPageId) -> Unit,
    onSettingValueChanged: () -> Unit,
    contentPadding: PaddingValues,
) {
    var dialogItem by remember { mutableStateOf<SettingsItemRegistration?>(null) }
    val groups = page.groups.filter { it.items.isNotEmpty() }
    val listState = rememberLazyListState()
    val highlightedGroupIndex = groups.indexOfFirst { group -> group.items.any { it.id == highlightedItemId } }
    LaunchedEffect(page.id, highlightedItemId, highlightedGroupIndex) {
        if (highlightedGroupIndex >= 0) listState.scrollToItem(highlightedGroupIndex)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        groups.forEach { group ->
            item(group.id) {
                SettingsItemGroup(
                    group = group,
                    highlightedItemId = highlightedItemId,
                    onSettingValueChanged = onSettingValueChanged,
                    onItemClick = { item ->
                        when (item.control) {
                            SettingsControl.SWITCH -> {
                                item.onCheckedChange?.invoke(item.checked != true)
                                onSettingValueChanged()
                            }

                            SettingsControl.SLIDER, SettingsControl.TEXT -> {
                                dialogItem = item
                            }

                            SettingsControl.CHOICE -> {
                            }

                            SettingsControl.NAVIGATION -> {
                                item.destination?.let(onNavigate)
                            }

                            SettingsControl.ACTION -> {
                                if (item.confirmationMessage == null) {
                                    item.onClick?.invoke()
                                    onSettingValueChanged()
                                } else {
                                    dialogItem = item
                                }
                            }

                            SettingsControl.CUSTOM -> {
                            }
                        }
                    },
                )
            }
        }
    }
    dialogItem?.let { item ->
        when (item.control) {
            SettingsControl.SLIDER -> {
                SettingsSliderDialog(
                    item,
                    onDismiss = { dialogItem = null },
                    onSettingValueChanged = onSettingValueChanged,
                )
            }

            SettingsControl.TEXT -> {
                SettingsTextDialog(
                    item,
                    onDismiss = { dialogItem = null },
                    onSettingValueChanged = onSettingValueChanged,
                )
            }

            SettingsControl.ACTION -> {
                SettingsConfirmationDialog(
                    item,
                    onDismiss = { dialogItem = null },
                    onSettingValueChanged = onSettingValueChanged,
                )
            }

            else -> {
            }
        }
    }
}

@Composable
private fun SettingsRootGroup(
    group: SettingsRootGroupRegistration,
    registry: SettingsUiRegistry,
    customPageIcons: Map<SettingsPageId, @Composable (Color) -> Unit>,
    showIconContainers: Boolean,
    onPageSelected: (SettingsPageId) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = group.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 16.dp, end = 32.dp, top = 8.dp, bottom = 12.dp),
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            group.pages.forEachIndexed { index, pageId ->
                registry[pageId]?.let { page ->
                    SettingsRootRow(
                        page = page,
                        customIcon = customPageIcons[pageId],
                        showIconContainer = showIconContainers,
                        first = index == 0,
                        last = index == group.pages.lastIndex,
                        onClick = { onPageSelected(pageId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRootRow(
    page: SettingsPageRegistration,
    customIcon: (@Composable (Color) -> Unit)?,
    showIconContainer: Boolean,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
) {
    val shape = connectedShape(first, last, outer = 20.dp, inner = 5.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val containerColor by animateColorAsState(
        if (pressed) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
        label = "settingsRootRow",
    )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clip(shape)
                .background(containerColor)
                .border(
                    width = if (focused) 3.dp else 0.dp,
                    color = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = shape,
                ).clickable(interactionSource = interactionSource, indication = LocalIndication.current, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tone = colors()
        val iconContainerColor = if (showIconContainer) tone.first else Color.Transparent
        val iconTint = if (showIconContainer) tone.second else MaterialTheme.colorScheme.onSurfaceVariant
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(iconContainerColor),
            contentAlignment = Alignment.Center,
        ) {
            if (customIcon != null) {
                customIcon(iconTint)
            } else {
                Icon(page.icon, null, tint = iconTint, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(page.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                page.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Icon(MetrolistIcons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsItemGroup(
    group: SettingsGroupRegistration,
    highlightedItemId: String?,
    onSettingValueChanged: () -> Unit,
    onItemClick: (SettingsItemRegistration) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 32.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = group.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.semantics { heading() },
            )
            group.description?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            group.items.forEachIndexed { index, item ->
                SettingsItemRow(
                    item = item,
                    first = index == 0,
                    last = index == group.items.lastIndex,
                    highlighted = item.id == highlightedItemId,
                    onSettingValueChanged = onSettingValueChanged,
                    onClick = { onItemClick(item) },
                )
            }
        }
    }
}

@Composable
private fun SettingsItemRow(
    item: SettingsItemRegistration,
    first: Boolean,
    last: Boolean,
    highlighted: Boolean,
    onSettingValueChanged: () -> Unit,
    onClick: () -> Unit,
) {
    if (item.control == SettingsControl.CUSTOM) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = connectedShape(first, last, outer = 20.dp, inner = 5.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            item.customContent?.invoke()
        }
        return
    }
    val shape = connectedShape(first, last, outer = 20.dp, inner = 5.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue =
            when {
                highlighted -> MaterialTheme.colorScheme.primaryContainer
                pressed -> MaterialTheme.colorScheme.surfaceContainerHighest
                else -> MaterialTheme.colorScheme.surfaceContainer
            },
        label = "settingsItemRow",
    )
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            delay(50.milliseconds)
            bringIntoViewRequester.bringIntoView()
        }
    }
    val interactive = item.enabled && item.control != SettingsControl.CUSTOM
    var choiceMenuExpanded by remember(item.id) { mutableStateOf(false) }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val choiceTextStyle = MaterialTheme.typography.labelLarge
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val choiceMenuWidth =
            remember(item.choices, maxWidth, density, choiceTextStyle) {
                if (item.control != SettingsControl.CHOICE || item.choices.isEmpty()) {
                    minOf(maxWidth, 240.dp)
                } else {
                    val maxTextWidthPx =
                        item.choices.maxOfOrNull { choice ->
                            textMeasurer.measure(choice.label, style = choiceTextStyle).size.width
                        } ?: 0
                    val maxTextWidthDp = with(density) { maxTextWidthPx.toDp() }
                    val maxBound = minOf(maxWidth, 280.dp)
                    val minBound = minOf(132.dp, maxBound)
                    (maxTextWidthDp + 80.dp).coerceIn(minBound, maxBound)
                }
            }
        Row(
            modifier =
                Modifier
                    .bringIntoViewRequester(bringIntoViewRequester)
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .clip(shape)
                    .background(background)
                    .border(
                        width = if (focused) 3.dp else 0.dp,
                        color = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = shape,
                    ).then(
                        if (item.control == SettingsControl.SWITCH && item.checked != null) {
                            Modifier.toggleable(
                                value = item.checked,
                                enabled = interactive,
                                role = Role.Switch,
                                interactionSource = interactionSource,
                                indication = LocalIndication.current,
                                onValueChange = {
                                    item.onCheckedChange?.invoke(it)
                                    onSettingValueChanged()
                                },
                            )
                        } else {
                            Modifier.clickable(
                                enabled = interactive,
                                interactionSource = interactionSource,
                                indication = LocalIndication.current,
                                onClick =
                                    if (item.control == SettingsControl.CHOICE) {
                                        { choiceMenuExpanded = true }
                                    } else {
                                        onClick
                                    },
                            )
                        },
                    ).padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color =
                            if (item.enabled) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            },
                        modifier = Modifier.weight(1f),
                    )
                    item.secondaryAction?.let { action ->
                        TextButton(
                            onClick = action.onClick,
                            enabled = action.enabled,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(action.title)
                        }
                    }
                }
                item.description?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (item.enabled) 1f else 0.38f),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            when (item.control) {
                SettingsControl.SWITCH -> {
                    ExpressiveSwitch(checked = item.checked == true, onCheckedChange = null, enabled = item.enabled)
                }

                SettingsControl.CHOICE, SettingsControl.SLIDER, SettingsControl.TEXT -> {
                    item.valueLabel?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.widthIn(max = 128.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Icon(
                        imageVector =
                            if (item.control == SettingsControl.CHOICE) {
                                if (choiceMenuExpanded) {
                                    MetrolistIcons.Outlined.KeyboardArrowUp
                                } else {
                                    MetrolistIcons.Outlined.KeyboardArrowDown
                                }
                            } else {
                                MetrolistIcons.Outlined.ChevronRight
                            },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SettingsControl.NAVIGATION -> {
                    item.valueLabel?.let {
                        Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                    }
                    Icon(MetrolistIcons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                SettingsControl.ACTION -> {
                    item.valueLabel?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                SettingsControl.CUSTOM -> {}
            }
        }
        if (item.control == SettingsControl.CHOICE && choiceMenuExpanded) {
            SettingsChoiceDialog(
                item = item,
                width = choiceMenuWidth,
                onDismiss = { choiceMenuExpanded = false },
                onSelected = { choice ->
                    item.onChoiceSelected?.invoke(choice.id)
                    onSettingValueChanged()
                    choiceMenuExpanded = false
                },
            )
        }
    }
}

@Composable
private fun SettingsChoiceDialog(
    item: SettingsItemRegistration,
    width: Dp,
    onDismiss: () -> Unit,
    onSelected: (SettingsChoice) -> Unit,
) {
    SettingsDialogSurface(onDismiss, width = width) {
        Column(modifier = Modifier.padding(vertical = 24.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(16.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                itemsIndexed(item.choices, key = { _, choice -> choice.id }) { _, choice ->
                    val selected = choice.id == item.selectedChoiceId
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { onSelected(choice) },
                                ).padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        choice.preview?.invoke()
                        Text(
                            text = choice.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Icon(
                                imageVector = MetrolistIcons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(Res.string.cancel))
                }
            }
        }
    }
}

@Composable
private fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val searchLabel = stringResource(Res.string.settings_search_placeholder)
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .border(
                    width = if (isFocused) 3.dp else 0.dp,
                    color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = CircleShape,
                ),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(MetrolistIcons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        searchLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    interactionSource = interactionSource,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (event.key) {
                                    Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                                    Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
                                    else -> false
                                }
                            }.semantics { contentDescription = searchLabel },
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(36.dp)) {
                    Icon(MetrolistIcons.Default.Close, stringResource(Res.string.close), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

private data class SettingsSearchResult(
    val page: SettingsPageRegistration,
    val item: SettingsItemRegistration?,
    val context: String? = null,
)

@Composable
private fun SettingsSearchResults(
    registry: SettingsUiRegistry,
    query: String,
    onResultSelected: (SettingsPageId, String?) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val normalized = query.trim().lowercase()
    val results =
        remember(registry, normalized) {
            if (normalized.isBlank()) {
                emptyList()
            } else {
                registry.pages
                    .flatMap { page ->
                        buildList {
                            if (page.title.lowercase().contains(normalized) || page.subtitle.lowercase().contains(normalized)) {
                                add(SettingsSearchResult(page, null))
                            }
                            if (!page.custom) {
                                page.groups.forEach { group ->
                                    group.items.forEach { item ->
                                        if (
                                            page.id == SettingsPageId.HIDDEN_LIBRARY_ITEMS ||
                                            page.id == SettingsPageId.BLOCKED_SONGS ||
                                            page.id == SettingsPageId.BLOCKED_ARTISTS
                                        ) {
                                            return@forEach
                                        }
                                        val titleMatches = item.title.lowercase().contains(normalized)
                                        val descriptionMatches =
                                            item.description
                                                .orEmpty()
                                                .lowercase()
                                                .contains(normalized)
                                        val groupMatches = group.title.lowercase().contains(normalized)
                                        if (titleMatches || descriptionMatches || groupMatches) {
                                            val context =
                                                when {
                                                    descriptionMatches -> item.description
                                                    groupMatches -> group.title
                                                    else -> item.description
                                                }
                                            add(SettingsSearchResult(page, item, context))
                                        }
                                    }
                                }
                            }
                        }
                    }.distinctBy { it.page.id to it.item?.id }
            }
        }
    if (results.isEmpty()) {
        Column(
            modifier = modifier.fillMaxWidth().padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(MetrolistIcons.Outlined.Search, null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(Res.string.settings_search_no_results), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Res.string.settings_search_no_results_desc, query),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    if (compact) {
        LazyColumn(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(results, key = { _, result -> "${result.page.id}:${result.item?.id}" }) { index, result ->
                SearchResultRow(
                    result = result,
                    query = query,
                    first = index == 0,
                    last = index == results.lastIndex,
                    onResultSelected = onResultSelected,
                )
            }
        }
    } else {
        Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            results.forEachIndexed { index, result ->
                SearchResultRow(
                    result = result,
                    query = query,
                    first = index == 0,
                    last = index == results.lastIndex,
                    onResultSelected = onResultSelected,
                )
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    result: SettingsSearchResult,
    query: String,
    first: Boolean,
    last: Boolean,
    onResultSelected: (SettingsPageId, String?) -> Unit,
) {
    val title = result.item?.title ?: result.page.title
    val supportingText = result.item?.let { result.context ?: result.page.title } ?: result.page.subtitle
    Surface(
        onClick = { onResultSelected(result.page.id, result.item?.id) },
        modifier = Modifier.fillMaxWidth(),
        shape = connectedShape(first, last, outer = 20.dp, inner = 5.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = result.page.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(highlightSearchMatches(title, query), style = MaterialTheme.typography.bodyLarge)
                Text(
                    highlightSearchMatches(supportingText, query),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (result.item != null && supportingText != result.page.title) {
                    Text(
                        highlightSearchMatches(result.page.title, query),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(MetrolistIcons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun highlightSearchMatches(
    text: String,
    query: String,
): AnnotatedString {
    val match = query.trim()
    if (match.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        var currentIndex = 0
        while (currentIndex < text.length) {
            val matchIndex = text.indexOf(match, startIndex = currentIndex, ignoreCase = true)
            if (matchIndex < 0) {
                append(text.substring(currentIndex))
                break
            }
            append(text.substring(currentIndex, matchIndex))
            withStyle(
                SpanStyle(
                    color = Color(0xFF211A00),
                    background = Color(0xFFFFD54F),
                    fontWeight = FontWeight.SemiBold,
                ),
            ) {
                append(text.substring(matchIndex, matchIndex + match.length))
            }
            currentIndex = matchIndex + match.length
        }
    }
}

@Composable
private fun CanvasContentOrderSetting() {
    val settings = Settings.shared
    val contentOrder = CanvasContentSource.parseOrder(settings.canvasContentOrder)

    Column(modifier = Modifier.fillMaxWidth()) {
        contentOrder.forEachIndexed { index, source ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(canvasContentSourceLabel(source), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                IconButton(
                    onClick = {
                        val updated = contentOrder.toMutableList().apply { add(index - 1, removeAt(index)) }
                        settings.canvasContentOrder = CanvasContentSource.serialize(updated)
                    },
                    enabled = index > 0,
                ) {
                    Icon(MetrolistIcons.Outlined.KeyboardArrowUp, stringResource(Res.string.move_up))
                }
                IconButton(
                    onClick = {
                        val updated = contentOrder.toMutableList().apply { add(index + 1, removeAt(index)) }
                        settings.canvasContentOrder = CanvasContentSource.serialize(updated)
                    },
                    enabled = index < contentOrder.lastIndex,
                ) {
                    Icon(MetrolistIcons.Outlined.KeyboardArrowDown, stringResource(Res.string.move_down))
                }
            }
            if (index < contentOrder.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun canvasContentSourceLabel(source: CanvasContentSource): String =
    when (source) {
        CanvasContentSource.SPOTIFY_CANVAS -> stringResource(Res.string.canvas_source_spotify)
        CanvasContentSource.YOUTUBE_MUSIC_VIDEO -> stringResource(Res.string.canvas_source_youtube_music_video)
        CanvasContentSource.APPLE_MUSIC -> stringResource(Res.string.canvas_source_apple_music)
    }

@Composable
private fun LyricsProviderOrderSetting() {
    val settings = Settings.shared
    val providerOrder = LyricsProvider.parseUserOrderFromStoredCsv(settings.lyricsProviderOrder)
    val enabledProviders = LyricsProvider.parseEnabledFromStoredCsv(settings.lyricsEnabledProviders)

    Column(modifier = Modifier.fillMaxWidth()) {
        providerOrder.forEachIndexed { index, provider ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(lyricsProviderLabel(provider), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        lyricsProviderDescription(provider),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        val updated = providerOrder.toMutableList().apply { add(index - 1, removeAt(index)) }
                        settings.lyricsProviderOrder = updated.joinToString(",") { it.name }
                    },
                    enabled = index > 0,
                ) {
                    Icon(MetrolistIcons.Outlined.KeyboardArrowUp, stringResource(Res.string.move_up))
                }
                IconButton(
                    onClick = {
                        val updated = providerOrder.toMutableList().apply { add(index + 1, removeAt(index)) }
                        settings.lyricsProviderOrder = updated.joinToString(",") { it.name }
                    },
                    enabled = index < providerOrder.lastIndex,
                ) {
                    Icon(MetrolistIcons.Outlined.KeyboardArrowDown, stringResource(Res.string.move_down))
                }
                ExpressiveSwitch(
                    checked = provider in enabledProviders,
                    onCheckedChange = { enabled ->
                        val updated = if (enabled) enabledProviders + provider else enabledProviders - provider
                        settings.lyricsEnabledProviders =
                            if (updated.isEmpty()) {
                                "NONE"
                            } else {
                                providerOrder.filter { it in updated }.joinToString(",") { it.name }
                            }
                    },
                )
            }
            if (index < providerOrder.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun lyricsProviderLabel(provider: LyricsProvider): String =
    when (provider) {
        LyricsProvider.LYPRIO -> stringResource(Res.string.brand_lyprio)
        LyricsProvider.BETTERLYRICS -> stringResource(Res.string.brand_better_lyrics)
        LyricsProvider.UNISON -> stringResource(Res.string.brand_unison)
        LyricsProvider.LRCLIB -> stringResource(Res.string.brand_lrclib)
        LyricsProvider.KUGOU -> stringResource(Res.string.brand_kugou)
        LyricsProvider.PAXSENIX -> stringResource(Res.string.brand_paxsenix)
        LyricsProvider.LYRICSPLUS -> stringResource(Res.string.brand_lyrics_plus)
        LyricsProvider.ZEMER -> stringResource(Res.string.brand_zemer)
        else -> provider.name
    }

@Composable
private fun lyricsProviderDescription(provider: LyricsProvider): String =
    stringResource(
        when (provider) {
            LyricsProvider.LYPRIO -> Res.string.lyrics_provider_lyrics_plus_description
            LyricsProvider.BETTERLYRICS -> Res.string.lyrics_provider_better_lyrics_description
            LyricsProvider.UNISON -> Res.string.lyrics_provider_unison_description
            LyricsProvider.LRCLIB -> Res.string.lyrics_provider_lrclib_description
            LyricsProvider.KUGOU -> Res.string.lyrics_provider_kugou_description
            LyricsProvider.PAXSENIX -> Res.string.lyrics_provider_paxsenix_description
            LyricsProvider.LYRICSPLUS -> Res.string.lyrics_provider_lyrics_plus_description
            LyricsProvider.ZEMER -> Res.string.lyrics_provider_zemer_description
            else -> Res.string.lyrics_provider_unknown_description
        },
    )

@Composable
private fun lyricsAiProviderLabel(provider: String): String =
    when (provider) {
        "OpenRouter" -> stringResource(Res.string.brand_openrouter)
        "OpenAI" -> stringResource(Res.string.brand_openai)
        "OpenAI-compatible" -> stringResource(Res.string.ai_provider_compatible, stringResource(Res.string.brand_openai))
        "Anthropic" -> stringResource(Res.string.brand_anthropic)
        "Anthropic-compatible" -> stringResource(Res.string.ai_provider_compatible, stringResource(Res.string.brand_anthropic))
        "Gemini" -> stringResource(Res.string.brand_gemini)
        "Gemini-compatible" -> stringResource(Res.string.ai_provider_compatible, stringResource(Res.string.brand_gemini))
        "Perplexity" -> stringResource(Res.string.brand_perplexity)
        "Mistral" -> stringResource(Res.string.brand_mistral)
        "XAi" -> stringResource(Res.string.brand_xai)
        "DeepL" -> stringResource(Res.string.brand_deepl)
        "DeepL (keyless)" -> stringResource(Res.string.ai_provider_keyless, stringResource(Res.string.brand_deepl))
        "Google Translate" -> stringResource(Res.string.brand_google_translate)
        "Custom" -> stringResource(Res.string.sleep_timer_custom)
        else -> provider
    }

@Composable
private fun OpenRouterAuthSetting() {
    val settings = Settings.shared
    val client =
        remember {
            HttpClient {
                followRedirects = false
                install(HttpTimeout) { requestTimeoutMillis = 15_000 }
            }
        }
    val auth = remember(client) { OpenRouterAuth(client) }
    val exchangeScope = remember(auth) { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    var awaitingCode by remember(auth) {
        mutableStateOf(settings.lyricsOpenRouterOAuthSession.takeIf(String::isNotBlank)?.let(auth::restore) == true)
    }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val connected = settings.lyricsOpenRouterOAuthKey.isNotBlank()
    var disposed by remember { mutableStateOf(false) }
    LaunchedEffect(auth) {
        if (!awaitingCode && settings.lyricsOpenRouterOAuthSession.isNotBlank()) settings.lyricsOpenRouterOAuthSession = ""
    }
    DisposableEffect(auth) {
        onDispose {
            disposed = true
            if (!busy) {
                auth.cancel()
                exchangeScope.cancel()
                client.close()
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(if (connected) Res.string.configured else Res.string.discord_disconnected))
        if (failed) Text(stringResource(Res.string.scrobble_connection_failed), color = MaterialTheme.colorScheme.error)
        if (busy) Text(stringResource(Res.string.discord_authorizing))
        if (awaitingCode) {
            Text(stringResource(Res.string.openrouter_auth_instruction))
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text(stringResource(Res.string.openrouter_auth_code)) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
            Row {
                TextButton(onClick = {
                    busy = true
                    failed = false
                    exchangeScope.launch {
                        try {
                            settings.lyricsOpenRouterOAuthSession = "" // Consume before sending the code.
                            val key = auth.exchange(code.trim())
                            settings.lyricsOpenRouterOAuthKey = key
                            if (!disposed) {
                                awaitingCode = false
                                code = ""
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            if (!disposed) {
                                awaitingCode = false
                                code = ""
                                failed = true
                            }
                        } finally {
                            busy = false
                            if (disposed) {
                                auth.cancel()
                                exchangeScope.cancel()
                                client.close()
                            }
                        }
                    }
                }, enabled = !busy && code.isNotBlank()) { Text(stringResource(Res.string.complete_sign_in)) }
                TextButton(onClick = {
                    auth.cancel()
                    settings.lyricsOpenRouterOAuthSession = ""
                    code = ""
                    awaitingCode = false
                    failed = false
                }, enabled = !busy) { Text(stringResource(Res.string.cancel)) }
            }
        } else {
            TextButton(onClick = {
                if (connected) {
                    auth.cancel()
                    settings.lyricsOpenRouterOAuthSession = ""
                    settings.lyricsOpenRouterOAuthKey = ""
                    failed = false
                } else {
                    try {
                        val url = auth.start()
                        settings.lyricsOpenRouterOAuthSession = checkNotNull(auth.pendingSession())
                        if (tryOpenUrl(url)) {
                            awaitingCode = true
                            failed = false
                        } else {
                            auth.cancel()
                            settings.lyricsOpenRouterOAuthSession = ""
                            failed = true
                        }
                    } catch (_: Exception) {
                        auth.cancel()
                        settings.lyricsOpenRouterOAuthSession = ""
                        failed = true
                    }
                }
            }) { Text(stringResource(if (connected) Res.string.disconnect_cast else Res.string.sign_in)) }
        }
    }
}

private fun parseRomanizationLanguages(value: String): Map<String, Boolean> =
    value
        .split(',')
        .mapNotNull { part ->
            val pieces = part.split(':', limit = 2)
            val language = pieces.firstOrNull()?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            language to (pieces.getOrNull(1)?.toBooleanStrictOrNull() ?: true)
        }.toMap(LinkedHashMap())

@Composable
private fun romanizationLanguageLabel(language: String): String =
    when (language) {
        "Japanese" -> stringResource(Res.string.language_japanese)
        "Korean" -> stringResource(Res.string.language_korean)
        "Chinese" -> stringResource(Res.string.language_chinese)
        "Arabic" -> stringResource(Res.string.language_arabic)
        "Hindi" -> stringResource(Res.string.language_hindi)
        "Punjabi" -> stringResource(Res.string.language_punjabi)
        "Thai" -> stringResource(Res.string.language_thai)
        "Russian" -> stringResource(Res.string.language_russian)
        "Ukrainian" -> stringResource(Res.string.language_ukrainian)
        "Serbian" -> stringResource(Res.string.language_serbian)
        "Bulgarian" -> stringResource(Res.string.language_bulgarian)
        "Belarusian" -> stringResource(Res.string.language_belarusian)
        "Kyrgyz" -> stringResource(Res.string.language_kyrgyz)
        "Macedonian" -> stringResource(Res.string.language_macedonian)
        else -> language
    }

@Composable
private fun NavigationPaneItem(
    page: SettingsPageRegistration,
    selected: Boolean,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        label = "settingsNavigationItem",
    )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clip(connectedShape(first, last, outer = 20.dp, inner = 5.dp))
                .background(background)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = page.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                page.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                page.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ThemeModePreview(
    mode: ThemeMode,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    val light = Color(0xFFF4F1EC)
    val dark = Color(0xFF292725)
    Row(modifier.width(72.dp).height(32.dp).clip(shape)) {
        when (mode) {
            ThemeMode.AUTO -> {
                Box(Modifier.weight(1f).fillMaxHeight().background(light))
                Box(Modifier.weight(1f).fillMaxHeight().background(dark))
            }

            ThemeMode.LIGHT -> {
                Box(Modifier.fillMaxSize().background(light))
            }

            ThemeMode.DARK -> {
                Box(Modifier.fillMaxSize().background(dark))
            }

            ThemeMode.PURE_BLACK -> {
                Box(Modifier.fillMaxSize().background(Color.Black))
            }
        }
    }
}

@Composable
private fun sliderStyleChoices(): List<SettingsChoice> =
    listOf(
        SettingsChoice(
            SliderStyle.DEFAULT.name,
            stringResource(Res.string.settings_default),
            preview = { SliderStylePreview(SliderStyle.DEFAULT) },
        ),
        SettingsChoice(
            SliderStyle.WAVY.name,
            stringResource(Res.string.wavy),
            preview = { SliderStylePreview(SliderStyle.WAVY) },
        ),
        SettingsChoice(
            SliderStyle.SLIM.name,
            stringResource(Res.string.slim),
            preview = { SliderStylePreview(SliderStyle.SLIM) },
        ),
        SettingsChoice(
            SliderStyle.SQUIGGLY.name,
            stringResource(Res.string.squiggly),
            preview = { SliderStylePreview(SliderStyle.SQUIGGLY) },
        ),
    )

@Composable
private fun SliderStylePreview(
    style: SliderStyle,
    modifier: Modifier = Modifier,
) {
    val defaultColors = SliderDefaults.colors()
    val colors =
        SliderDefaults.colors(
            disabledThumbColor = defaultColors.thumbColor,
            disabledActiveTrackColor = defaultColors.activeTrackColor,
            disabledActiveTickColor = defaultColors.activeTickColor,
            disabledInactiveTrackColor = defaultColors.inactiveTrackColor,
            disabledInactiveTickColor = defaultColors.inactiveTickColor,
        )
    val thickness =
        Settings.shared.sliderTrackThicknessDp
            .coerceIn(2f, 10f)
            .dp
    val previewModifier = modifier.width(72.dp).height(36.dp).padding(horizontal = 4.dp, vertical = 4.dp)
    when (style) {
        SliderStyle.WAVY, SliderStyle.LINEAR_WAVY -> {
            WavySlider(
                value = 0.6f,
                onValueChange = {},
                modifier = previewModifier,
                colors = colors,
                isPlaying = true,
                enabled = false,
                strokeWidth = thickness,
            )
        }

        SliderStyle.SQUIGGLY -> {
            SquigglySlider(
                value = 0.6f,
                onValueChange = {},
                modifier = previewModifier,
                colors = colors,
                isPlaying = true,
                enabled = false,
                strokeWidth = thickness,
            )
        }

        SliderStyle.LINEAR, SliderStyle.SLIM -> {
            Slider(
                value = 0.6f,
                onValueChange = {},
                modifier = previewModifier,
                colors = colors,
                enabled = false,
                thumb = {},
                track = { state ->
                    PlayerSliderTrack(
                        sliderState = state,
                        colors = colors,
                        trackHeight = thickness,
                        enabled = false,
                    )
                },
            )
        }

        SliderStyle.DEFAULT -> {
            Slider(
                value = 0.6f,
                onValueChange = {},
                modifier = previewModifier,
                colors = colors,
                enabled = false,
                track = { state ->
                    PlayerSliderTrack(
                        sliderState = state,
                        colors = colors,
                        trackHeight = thickness,
                        enabled = false,
                    )
                },
            )
        }
    }
}

@Composable
private fun SettingsDialogSurface(
    onDismiss: () -> Unit,
    width: Dp? = null,
    content: @Composable () -> Unit,
) {
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(
            modifier =
                if (width == null) {
                    Modifier.widthIn(min = 280.dp, max = 560.dp)
                } else {
                    Modifier.width(width)
                },
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsSliderDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    val initial = item.sliderValue ?: return
    val range = item.sliderRange ?: return
    var value by remember(item.id, initial) { mutableStateOf(initial) }
    SettingsDialogSurface(onDismiss) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(item.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                item.sliderValueFormatter?.invoke(value) ?: value.roundToInt().toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Slider(
                value = value,
                onValueChange = { value = it },
                valueRange = range,
                steps = item.sliderSteps,
                modifier = Modifier.fillMaxWidth(),
                track = { state ->
                    SliderDefaults.Track(
                        sliderState = state,
                        drawTick = { _, _ -> },
                        drawStopIndicator = null,
                    )
                },
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
                TextButton(
                    onClick = {
                        item.onSliderChanged?.invoke(value)
                        onSettingValueChanged()
                        onDismiss()
                    },
                ) { Text(stringResource(Res.string.done)) }
            }
        }
    }
}

@Composable
private fun SettingsTextDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    var value by remember(item.id, item.textValue) { mutableStateOf(item.textValue.orEmpty()) }
    var secretVisible by remember(item.id) { mutableStateOf(false) }
    SettingsDialogSurface(onDismiss) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(item.title, style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = item.textPlaceholder?.let { placeholder -> ({ Text(placeholder) }) },
                visualTransformation = if (item.secret && !secretVisible) PasswordVisualTransformation() else VisualTransformation.None,
                trailingIcon =
                    if (item.secret) {
                        {
                            IconButton(onClick = { secretVisible = !secretVisible }) {
                                Icon(
                                    imageVector =
                                        if (secretVisible) {
                                            MetrolistIcons.Filled.VisibilityOff
                                        } else {
                                            MetrolistIcons.Filled.Visibility
                                        },
                                    contentDescription =
                                        stringResource(
                                            if (secretVisible) Res.string.settings_hide_secret else Res.string.settings_show_secret,
                                        ),
                                )
                            }
                        }
                    } else {
                        null
                    },
                singleLine = !item.multiline,
                minLines = if (item.multiline) 4 else 1,
                maxLines = if (item.multiline) 12 else 1,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
                TextButton(
                    onClick = {
                        item.onTextChanged?.invoke(value)
                        onSettingValueChanged()
                        onDismiss()
                    },
                ) { Text(stringResource(Res.string.done)) }
            }
        }
    }
}

@Composable
private fun SettingsConfirmationDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    SettingsDialogSurface(onDismiss) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(item.title, style = MaterialTheme.typography.headlineSmall)
            item.confirmationMessage?.let { Text(it) }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
                TextButton(
                    onClick = {
                        item.onClick?.invoke()
                        onSettingValueChanged()
                        onDismiss()
                    },
                ) { Text(stringResource(Res.string.clear)) }
            }
        }
    }
}

@Composable
private fun ThemeSeedColorSetting(
    title: String,
    description: String,
    selectedValue: Long,
    onColorSelected: (Long) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val selectedColor = parseThemeSeedColor(selectedValue)
    var hex by remember(selectedValue) { mutableStateOf(selectedColor.toHexRgb()) }
    val presets =
        remember {
            listOf(
                Color(0xFF6750A4),
                Color(0xFF006A6A),
                Color(0xFF386A20),
                Color(0xFF8C4A60),
                Color(0xFF9C4146),
                Color(0xFF765A00),
            )
        }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            presets.forEach { color ->
                val selected = color.toHexRgb() == selectedColor.toHexRgb()
                Surface(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape,
                            ),
                    shape = CircleShape,
                    color = color,
                    onClick = {
                        hex = color.toHexRgb()
                        onColorSelected(color.value.toLong())
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    },
                ) {}
            }
        }
        val isFullValidHex = hex.length == 6 && hex.toLongOrNull(16) != null

        OutlinedTextField(
            value = hex,
            onValueChange = { input ->
                val normalized =
                    input
                        .filter { character -> character in '0'..'9' || character.lowercaseChar() in 'a'..'f' }
                        .take(6)
                        .uppercase()
                hex = normalized
                normalized.toLongOrNull(16)?.takeIf { normalized.length == 6 }?.let { rgb ->
                    val color = Color(color = 0xFF000000L or rgb)
                    onColorSelected(color.value.toLong())
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(Res.string.settings_color_hex)) },
            prefix = { Text("#") },
            trailingIcon = {
                if (isFullValidHex) {
                    IconButton(
                        onClick = {
                            hex.toLongOrNull(16)?.let { rgb ->
                                val color = Color(color = 0xFF000000L or rgb)
                                onColorSelected(color.value.toLong())
                            }
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Filled.Check,
                            contentDescription = stringResource(Res.string.done),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions =
                KeyboardActions(
                    onDone = {
                        hex.toLongOrNull(16)?.takeIf { hex.length == 6 }?.let { rgb ->
                            val color = Color(color = 0xFF000000L or rgb)
                            onColorSelected(color.value.toLong())
                        }
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    },
                ),
        )
    }
}

private fun Color.toHexRgb(): String {
    if (red.isNaN() || green.isNaN() || blue.isNaN()) return "000000"
    val redComponent = (red.coerceIn(0f, 1f) * 255).roundToInt().toString(16).padStart(2, '0')
    val greenComponent = (green.coerceIn(0f, 1f) * 255).roundToInt().toString(16).padStart(2, '0')
    val blueComponent = (blue.coerceIn(0f, 1f) * 255).roundToInt().toString(16).padStart(2, '0')
    return "$redComponent$greenComponent$blueComponent".uppercase()
}

private fun connectedShape(
    first: Boolean,
    last: Boolean,
    outer: Dp,
    inner: Dp,
) = RoundedCornerShape(
    topStart = if (first) outer else inner,
    topEnd = if (first) outer else inner,
    bottomStart = if (last) outer else inner,
    bottomEnd = if (last) outer else inner,
)

@Composable
private fun colors(selected: Boolean = false): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    if (selected) return scheme.primary to scheme.onPrimary
    return scheme.primaryContainer to scheme.onPrimaryContainer
}
