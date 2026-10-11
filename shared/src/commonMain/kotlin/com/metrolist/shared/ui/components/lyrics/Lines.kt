package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle
import com.metrolist.shared.ui.components.lyrics.words.WordLevelLyrics
import com.metrolist.shared.ui.components.lyrics.words.containsJoiningScript
import com.metrolist.shared.ui.components.lyrics.words.isRtlText
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private fun TextStyle.forDisplayedText(text: String): TextStyle =
    copy(
        letterSpacing = if (containsJoiningScript(text)) 0.sp else letterSpacing,
        textDirection = if (isRtlText(text)) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr,
    )

private const val BG_SLIDE_SIGN = 1f
private val BgFadeOutEasing = CubicBezierEasing(0.42f, 0f, 1f, 1f)

@Composable
private fun LyricsBgReveal(
    visible: Boolean,
    bgBeforeMain: Boolean,
    onLayoutShift: (Float) -> Unit = {},
    durationMs: () -> Long = { 400L },
    content: @Composable () -> Unit,
) {
    val contentH = remember { floatArrayOf(0f) }
    val lastLayoutH = remember { intArrayOf(-1) }
    val alpha = remember { Animatable(if (visible) 1f else 0f) }
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible) {
        val spring = LyPlusSpring(durationMs().coerceAtLeast(1L).toFloat())
        val total = spring.totalMs
        if (visible) {
            val springEasing = Easing { f -> spring.value(f * total) }
            val inMs = total.roundToInt().coerceAtLeast(1)
            launch { alpha.animateTo(1f, tween(inMs, easing = springEasing)) }
            progress.animateTo(1f, tween(inMs, easing = springEasing))
        } else {
            launch {
                alpha.animateTo(0f, tween((total * 0.4f).roundToInt().coerceAtLeast(1), easing = BgFadeOutEasing))
            }
            progress.animateTo(
                0f,
                tween((total * 0.6f).roundToInt().coerceAtLeast(1), easing = FastOutSlowInEasing),
            )
        }
    }
    val currentVisible by rememberUpdatedState(visible)
    val hidden by remember { derivedStateOf { !currentVisible && alpha.value <= 0f && progress.value <= 0f } }
    if (hidden) return
    Box(
        modifier =
            Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val reportedH =
                        if (visible) {
                            placeable.height
                        } else {
                            0
                        }
                    contentH[0] = placeable.height.toFloat()
                    if (lastLayoutH[0] >= 0 && lastLayoutH[0] != reportedH) {
                        onLayoutShift((reportedH - lastLayoutH[0]).toFloat())
                    }
                    lastLayoutH[0] = reportedH
                    layout(placeable.width, reportedH) {
                        placeable.place(0, 0)
                    }
                }.graphicsLayer {
                    this.alpha = alpha.value.coerceIn(0f, 1f)
                    val slide = contentH[0] / 3f * (if (bgBeforeMain) -1f else 1f) * BG_SLIDE_SIGN
                    translationY = slide * (1f - progress.value)
                    clip = false
                }.drawWithContent {
                    val p = progress.value
                    val pad = 16.dp.toPx()
                    val h = contentH[0]
                    val top =
                        if (bgBeforeMain) {
                            h * (1f - p) - pad * p
                        } else {
                            -pad
                        }
                    val bottom =
                        if (bgBeforeMain) {
                            h + pad
                        } else {
                            h * p + pad * p
                        }
                    clipRect(left = -pad, top = top, right = size.width + pad, bottom = bottom) {
                        this@drawWithContent.drawContent()
                    }
                },
    ) {
        content()
    }
}

internal fun LyricsEntry.hasTimedRomanization(): Boolean =
    words?.any { !it.isBackground } == true && romanizedWords?.any { !it.isBackground } == true

@Composable
fun ActiveLyricsLineContent(
    entry: LyricsEntry,
    isActive: Boolean,
    currentPosition: Long,
    lineEndTimeMs: Long,
    isPlaying: Boolean,
    textColor: Color,
    lyricStyle: TextStyle,
    textMeasurer: TextMeasurer,
    alignment: TextAlign = LyricsUtils.textAlignment(Settings.shared.lyricsTextPosition),
    maxLines: Int = Int.MAX_VALUE,
    fillWidth: Boolean = true,
) {
    val romanizationEnabled = Settings.shared.lyricsRomanizationEnabled
    val romanized = entry.romanizedText?.takeIf { romanizationEnabled && it.isNotBlank() && it != entry.text }
    val romanizeAsMain = Settings.shared.lyricsRomanizeAsMain && romanized != null
    val mainText =
        if (romanizeAsMain) {
            romanized
        } else {
            entry.text
        }
    val originalWords = entry.words?.filterNot(WordTimestamp::isBackground)?.takeIf { it.isNotEmpty() }
    val timedRomanizedWords = entry.romanizedWords?.filterNot(WordTimestamp::isBackground)?.takeIf { it.isNotEmpty() }
    val mainWords =
        if (romanizeAsMain) {
            timedRomanizedWords
        } else {
            originalWords
        }
    val secondaryWords =
        if (romanizeAsMain) {
            originalWords
        } else {
            timedRomanizedWords
        }
    val animationStyle = LyricsAnimationStyle.fromString(Settings.shared.lyricsAnimationStyle)
    val isWordAnimationEnabled = animationStyle != LyricsAnimationStyle.NONE && mainWords != null
    val color =
        if (isActive) {
            textColor
        } else {
            textColor.copy(alpha = 0.35f)
        }
    val secondaryText =
        if (romanizeAsMain) {
            entry.text
        } else {
            romanized
        }
    val showTranslations = Settings.shared.lyricsShowTranslations
    val translation =
        entry.translatedText?.takeIf { showTranslations && it.isNotBlank() && it != entry.text && it != romanized }
    val displayText = mainText.orEmpty()
    val mainStyle = lyricStyle.forDisplayedText(displayText)
    val secondaryStyle = lyricStyle.copy(fontSize = lyricStyle.fontSize * 0.72f)
    val showSyllableRomanization =
        isWordAnimationEnabled &&
            romanized != null &&
            entry.hasTimedRomanization() &&
            Settings.shared.lyricsSyllableRomanizationEnabled &&
            !isRtlText(displayText)
    val displayedSecondary = secondaryText?.takeUnless { showSyllableRomanization }
    val density = LocalDensity.current
    val secondaryLineCount = listOfNotNull(displayedSecondary, translation).size
    val reservedHeight =
        with(density) {
            mainStyle.fontSize.toDp() * 1.2f +
                secondaryStyle.fontSize.toDp() * 1.2f * secondaryLineCount +
                4.dp * secondaryLineCount
        }
    val contentWidth =
        if (fillWidth) {
            800.dp
        } else {
            remember(
                displayText,
                displayedSecondary,
                translation,
                secondaryText,
                showSyllableRomanization,
                mainStyle,
                secondaryStyle,
                textMeasurer,
                density,
            ) {
                with(density) {
                    listOfNotNull(
                        displayText to mainStyle,
                        displayedSecondary?.let { it to secondaryStyle.forDisplayedText(it) },
                        translation?.let { it to secondaryStyle.forDisplayedText(it) },
                        secondaryText
                            ?.takeIf { showSyllableRomanization }
                            ?.let { it to secondaryStyle.forDisplayedText(it) },
                    ).maxOf { (text, style) -> textMeasurer.measure(text, style).size.width }
                        .toDp()
                }
            }
        }

    Column(
        modifier =
            Modifier
                .widthIn(max = 800.dp)
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.widthIn(max = contentWidth))
                .heightIn(min = reservedHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isWordAnimationEnabled) {
            WordLevelLyrics(
                mainText = displayText,
                words = mainWords,
                isActiveLine = isActive,
                positionProvider = { currentPosition },
                adjustedEndTimeMs = lineEndTimeMs.takeIf { it != Long.MAX_VALUE },
                lyricStyle = mainStyle,
                lineColor = { color },
                expressiveAccent = textColor,
                isBackground = false,
                focusedAlpha = { 0.35f },
                alignment = alignment,
                textMeasurer = textMeasurer,
                isPlaying = isPlaying,
                animationStyle = animationStyle,
                romanizedWords = secondaryWords,
                romanizedText = if (romanizeAsMain) entry.text else romanized,
                showSyllableRomanization = showSyllableRomanization,
            )
        } else {
            Text(
                text = displayText,
                style = mainStyle.copy(color = color),
                textAlign = alignment,
                maxLines = maxLines,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (displayedSecondary != null) {
            val displayedSecondaryStyle = secondaryStyle.forDisplayedText(displayedSecondary)
            val secondaryColor = color.copy(alpha = color.alpha * 0.8f)
            Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                if (isWordAnimationEnabled && secondaryWords != null) {
                    WordLevelLyrics(
                        mainText = displayedSecondary,
                        words = secondaryWords,
                        isActiveLine = isActive,
                        positionProvider = { currentPosition },
                        adjustedEndTimeMs = lineEndTimeMs.takeIf { it != Long.MAX_VALUE },
                        lyricStyle = displayedSecondaryStyle,
                        lineColor = { secondaryColor },
                        expressiveAccent = textColor,
                        isBackground = false,
                        focusedAlpha = { 0.35f },
                        alignment = alignment,
                        textMeasurer = textMeasurer,
                        isPlaying = isPlaying,
                        animationStyle = animationStyle,
                        showSyllableRomanization = false,
                    )
                } else {
                    Text(
                        text = displayedSecondary,
                        style = displayedSecondaryStyle.copy(color = secondaryColor),
                        textAlign = alignment,
                        maxLines = maxLines,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        translation?.let { translation ->
            Text(
                text = translation,
                style =
                    secondaryStyle
                        .forDisplayedText(translation)
                        .copy(color = textColor.copy(alpha = if (isActive) 0.7f else 0.3f)),
                textAlign = alignment,
                maxLines = maxLines,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
    }
}

@Composable
internal fun InlineLyricsLine(
    entry: LyricsEntry,
    isActive: Boolean,
    signedDistance: Int = 0,
    distance: Int,
    staggerDelayMs: Long = 0L,
    currentPosition: () -> Long,
    adjustedEndTimeMs: Long?,
    isAutoScrollEnabled: Boolean,
    isLrcSynced: Boolean,
    onSeek: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    alignment: TextAlign,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    textSizeMultiplier: Float = 1.0f,
    textColor: Color = Color.White,
    textMeasurer: TextMeasurer,
    isInteractive: Boolean = true,
    isPlaying: Boolean = true,
    flipShifter: LyricsScrollShifter? = null,
    flipIndex: Int = 0,
) {
    val animStyle =
        remember(Settings.shared.lyricsAnimationStyle) {
            LyricsAnimationStyle.fromString(Settings.shared.lyricsAnimationStyle)
        }
    val hasRealWords = !entry.words.isNullOrEmpty() || !entry.romanizedWords.isNullOrEmpty()
    val isWordAnimEnabled = isLrcSynced && animStyle != LyricsAnimationStyle.NONE && hasRealWords

    val isRomanizationEnabled = Settings.shared.lyricsRomanizationEnabled
    val hasTimedRoman = remember(entry) { entry.hasTimedRomanization() }
    val romanizeAsMain =
        isRomanizationEnabled && Settings.shared.lyricsRomanizeAsMain && !entry.romanizedText.isNullOrBlank()
    val mainText =
        if (romanizeAsMain) {
            entry.romanizedText
        } else {
            entry.text
        }
    val allWords =
        if (romanizeAsMain) {
            entry.romanizedWords
        } else {
            entry.words
        }
    val mainWords = remember(allWords) { allWords?.filter { !it.isBackground }.takeIf { !it.isNullOrEmpty() } }
    val bgWords =
        remember(allWords) {
            allWords
                ?.filter { it.isBackground }
                ?.map { it.copy(text = it.text.replace("(", "").replace(")", "")) }
                .takeIf { !it.isNullOrEmpty() }
        }
    val hasBg = bgWords != null

    val colorScheme = MaterialTheme.colorScheme
    val lyricsTextSize = Settings.shared.lyricsTextSize * textSizeMultiplier
    val lyricsLineSpacing = Settings.shared.lyricsLineSpacing

    val targetFocusedAlpha =
        if (isSelectionMode) {
            0.35f
        } else if (!isAutoScrollEnabled) {
            0.6f
        } else {
            0.15f
        }
    val targetInactiveAlpha =
        if (isSelectionMode) {
            0.4f
        } else if (!isAutoScrollEnabled) {
            0.6f
        } else if (isLrcSynced) {
            when (distance) {
                0 -> targetFocusedAlpha
                1, 2 -> 0.12f
                3 -> 0.09f
                else -> 0.06f
            }
        } else {
            0.6f
        }
    val targetAlpha =
        if (isActive) {
            1f
        } else {
            targetInactiveAlpha
        }
    val targetTranslationAlpha =
        if (isSelectionMode) {
            0.4f
        } else if (!isAutoScrollEnabled) {
            0.6f
        } else if (isLrcSynced) {
            if (isActive) {
                0.45f
            } else {
                when (distance) {
                    0 -> targetFocusedAlpha
                    1, 2 -> 0.12f
                    3 -> 0.09f
                    else -> 0.06f
                }
            }
        } else {
            0.6f
        }

    val staggerDurationMs = (750 + staggerDelayMs).toInt()
    val scaleStaggerDurationMs = (800 + staggerDelayMs * 2).toInt()
    val animatedAlpha by animateFloatAsState(
        targetAlpha,
        tween(staggerDurationMs, easing = FastOutSlowInEasing),
        label = "lyricsLineAlpha",
    )
    val animatedTranslationAlpha by animateFloatAsState(
        targetTranslationAlpha,
        tween(staggerDurationMs, easing = FastOutSlowInEasing),
        label = "lyricsTranslationAlpha",
    )
    val animatedFocusedAlpha by animateFloatAsState(
        targetFocusedAlpha,
        tween(staggerDurationMs, easing = FastOutSlowInEasing),
        label = "lyricsFocusedAlpha",
    )
    val visibilityFactor by animateFloatAsState(
        if (isActive || isSelectionMode) 1f else 0f,
        tween(250, easing = FastOutSlowInEasing),
        label = "lyricsLineVisibility",
    )

    val targetScale =
        if (isActive || !isAutoScrollEnabled || isSelectionMode) {
            1.0f
        } else if (isLrcSynced) {
            when (distance) {
                0, 1 -> 0.97f
                2, 3 -> 0.93f
                4 -> 0.90f
                else -> 0.85f
            }
        } else {
            0.92f
        }
    val animatedScaleState =
        animateFloatAsState(
            targetScale,
            tween(scaleStaggerDurationMs, easing = FastOutSlowInEasing),
            label = "lyricsLineScale",
        )
    val lineColor = ColorProducer { textColor.copy(alpha = animatedAlpha) }
    val lineColorProvider: () -> Color = { textColor.copy(alpha = animatedAlpha) }
    val textColorProvider: () -> Color = { textColor }
    val focusedAlphaProvider: () -> Float = { animatedFocusedAlpha }
    val translationColor = ColorProducer { textColor.copy(alpha = animatedTranslationAlpha) }

    val displayedMainText = mainText.orEmpty()
    val isRtlContent = remember(displayedMainText) { isRtlText(displayedMainText) }
    val hasJoiningScript = remember(displayedMainText) { containsJoiningScript(displayedMainText) }

    val bodyFontFamily = MaterialTheme.typography.bodyLarge.fontFamily
    val mainStyle =
        remember(lyricsTextSize, lyricsLineSpacing, hasJoiningScript, alignment, isRtlContent, bodyFontFamily) {
            TextStyle(
                fontSize = lyricsTextSize.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = (lyricsTextSize * lyricsLineSpacing).sp,
                letterSpacing = if (hasJoiningScript) 0.sp else (-0.5).sp,
                textAlign = alignment,
                textDirection = if (isRtlContent) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr,
                fontFamily = bodyFontFamily,
                textMotion = TextMotion.Animated,
                lineHeightStyle =
                    LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.Both,
                    ),
            )
        }

    val bgStyle =
        remember(mainStyle, lyricsTextSize, lyricsLineSpacing) {
            mainStyle.copy(
                fontSize = (lyricsTextSize * 0.7f).sp,
                lineHeight = (lyricsTextSize * 0.7f * lyricsLineSpacing).sp,
            )
        }

    val romanBgStyle =
        remember(bgStyle, lyricsTextSize, lyricsLineSpacing) {
            bgStyle.copy(
                fontSize = (lyricsTextSize * 0.7f * 0.7f).sp,
                lineHeight = (lyricsTextSize * 0.7f * 0.7f * lyricsLineSpacing).sp,
            )
        }

    val bgText =
        remember(bgWords) {
            bgWords?.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }?.trim() ?: ""
        }

    val bgDisplayStyle = remember(bgStyle, bgText) { bgStyle.forDisplayedText(bgText) }

    val hAlign =
        when (alignment) {
            TextAlign.Center -> Alignment.CenterHorizontally
            TextAlign.End -> Alignment.End
            else -> Alignment.Start
        }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val s = animatedScaleState.value
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin.Center
                }.then(
                    if (isSelected) {
                        Modifier
                            .background(
                                color = colorScheme.primary.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(12.dp),
                            ).clip(RoundedCornerShape(12.dp))
                    } else {
                        Modifier
                    },
                ).then(
                    if (isInteractive) {
                        Modifier
                            .heightIn(min = 48.dp)
                            .combinedClickable(role = Role.Button, onClick = onSeek, onLongClick = onLongClick)
                            .semantics {
                                if (isSelectionMode) selected = isSelected
                            }
                    } else {
                        Modifier
                    },
                ).padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment =
            when (alignment) {
                TextAlign.Center -> Alignment.Center
                TextAlign.End -> Alignment.CenterEnd
                else -> Alignment.CenterStart
            },
    ) {
        Column(horizontalAlignment = hAlign) {
            val bgMargin = 10.dp
            val bgBeforeMain =
                remember(mainWords, bgWords) {
                    val mainStart = mainWords?.firstOrNull()?.startTime
                    val bgStart = bgWords?.firstOrNull()?.startTime
                    mainStart != null && bgStart != null && bgStart < mainStart
                }

            val romanizeAsMainSetting = isRomanizationEnabled && Settings.shared.lyricsRomanizeAsMain
            val roman =
                remember(entry.romanizedText, entry.text, isRomanizationEnabled) {
                    if (isRomanizationEnabled) {
                        entry.romanizedText?.takeIf { it.isNotBlank() && it != entry.text }
                    } else {
                        null
                    }
                }
            val showTranslations = Settings.shared.lyricsShowTranslations
            val translated =
                remember(entry.translatedText, entry.text, roman, showTranslations) {
                    entry.translatedText?.takeIf { showTranslations && it.isNotBlank() && it != entry.text && it != roman }
                }

            val romanMainWords =
                remember(roman, entry.romanizedWords) {
                    entry.romanizedWords?.filter { !it.isBackground }?.takeIf { !it.isNullOrEmpty() }
                }
            val romanBgWords =
                remember(roman, entry.romanizedWords) {
                    entry.romanizedWords
                        ?.filter { it.isBackground }
                        ?.map { it.copy(text = it.text.replace("(", "").replace(")", "")) }
                        ?.takeIf { !it.isNullOrEmpty() }
                }
            val romanMainText =
                remember(roman, romanMainWords) {
                    if (!romanMainWords.isNullOrEmpty()) {
                        romanMainWords.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }.trim()
                    } else {
                        roman.orEmpty()
                    }
                }
            val romanBgText =
                remember(romanBgWords) {
                    romanBgWords?.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }?.trim() ?: ""
                }

            val isSyllableRomanizationActive =
                isWordAnimEnabled && !mainWords.isNullOrEmpty() && distance <= 2 && isRomanizationEnabled &&
                    hasTimedRoman &&
                    Settings.shared.lyricsSyllableRomanizationEnabled &&
                    !isRtlContent

            val mainContent: @Composable () -> Unit = {
                if (isWordAnimEnabled && !mainWords.isNullOrEmpty() && distance <= 2) {
                    WordLevelLyrics(
                        mainText = mainText,
                        words = mainWords,
                        isActiveLine = isActive,
                        positionProvider = currentPosition,
                        adjustedEndTimeMs = adjustedEndTimeMs,
                        lyricStyle = mainStyle,
                        lineColor = lineColorProvider,
                        expressiveAccent = textColor,
                        isBackground = false,
                        focusedAlpha = focusedAlphaProvider,
                        alignment = alignment,
                        textMeasurer = textMeasurer,
                        isPlaying = isPlaying,
                        animationStyle = animStyle,
                        romanizedWords = if (romanizeAsMain) entry.words else entry.romanizedWords,
                        romanizedText = if (romanizeAsMain) entry.text else entry.romanizedText,
                        showSyllableRomanization = isSyllableRomanizationActive,
                    )
                } else {
                    Text(
                        text = mainText,
                        style = mainStyle,
                        color = lineColor,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            val bgContent: @Composable () -> Unit = {
                if (hasBg && bgText.isNotBlank()) {
                    LyricsBgReveal(
                        visible = isActive || isSelectionMode,
                        bgBeforeMain = bgBeforeMain,
                        onLayoutShift = { flipShifter?.recordLayoutShift(flipIndex, it) },
                        durationMs = { flipShifter?.scrollDurationMs ?: 400L },
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .padding(
                                        top = if (bgBeforeMain) 0.dp else bgMargin,
                                        bottom = if (bgBeforeMain) bgMargin else 0.dp,
                                    ).graphicsLayer {
                                        alpha = (0.8f * visibilityFactor).coerceAtLeast(0.65f)
                                        clip = false
                                    },
                        ) {
                            if (isWordAnimEnabled && distance <= 2 && bgWords.isNotEmpty()) {
                                WordLevelLyrics(
                                    mainText = bgText,
                                    words = bgWords,
                                    isActiveLine = isActive,
                                    positionProvider = currentPosition,
                                    adjustedEndTimeMs = adjustedEndTimeMs,
                                    lyricStyle = bgDisplayStyle,
                                    lineColor = textColorProvider,
                                    expressiveAccent = textColor,
                                    isBackground = true,
                                    focusedAlpha = focusedAlphaProvider,
                                    alignment = alignment,
                                    textMeasurer = textMeasurer,
                                    isPlaying = isPlaying,
                                    animationStyle = animStyle,
                                )
                            } else if (bgText.isNotBlank()) {
                                Text(
                                    text = bgText,
                                    style = bgDisplayStyle.copy(color = textColor),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
            val romanMainContent: @Composable () -> Unit = {
                if (!isSyllableRomanizationActive) {
                    if (romanizeAsMainSetting && roman != null) {
                        val origWords =
                            remember(entry.words) {
                                entry.words?.filter { !it.isBackground }.takeIf { !it.isNullOrEmpty() }
                            }
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                        ) {
                            if (distance <= 2 && isWordAnimEnabled && !origWords.isNullOrEmpty()) {
                                WordLevelLyrics(
                                    mainText = entry.text,
                                    words = origWords,
                                    isActiveLine = isActive,
                                    positionProvider = currentPosition,
                                    adjustedEndTimeMs = adjustedEndTimeMs,
                                    lyricStyle = bgStyle.forDisplayedText(entry.text),
                                    lineColor = lineColorProvider,
                                    expressiveAccent = textColor,
                                    isBackground = false,
                                    focusedAlpha = focusedAlphaProvider,
                                    alignment = alignment,
                                    textMeasurer = textMeasurer,
                                    animationStyle = animStyle,
                                    isPlaying = isPlaying,
                                )
                            } else {
                                Text(
                                    text = entry.text,
                                    style = bgStyle.forDisplayedText(entry.text),
                                    color = lineColor,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    } else if (roman != null && romanMainText.isNotBlank()) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                        ) {
                            if (distance <= 2 && isWordAnimEnabled && !romanMainWords.isNullOrEmpty()) {
                                WordLevelLyrics(
                                    mainText = romanMainText,
                                    words = romanMainWords,
                                    isActiveLine = isActive,
                                    positionProvider = currentPosition,
                                    adjustedEndTimeMs = adjustedEndTimeMs,
                                    lyricStyle = bgStyle.forDisplayedText(romanMainText),
                                    lineColor = lineColorProvider,
                                    expressiveAccent = textColor,
                                    isBackground = false,
                                    focusedAlpha = focusedAlphaProvider,
                                    alignment = alignment,
                                    textMeasurer = textMeasurer,
                                    animationStyle = animStyle,
                                    isPlaying = isPlaying,
                                )
                            } else {
                                Text(
                                    text = romanMainText,
                                    style = bgStyle.forDisplayedText(romanMainText),
                                    color = lineColor,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            val romanBgContent: @Composable () -> Unit = {
                if (!romanizeAsMainSetting && roman != null && romanBgText.isNotBlank()) {
                    LyricsBgReveal(
                        visible = isActive || isSelectionMode,
                        bgBeforeMain = bgBeforeMain,
                        onLayoutShift = { flipShifter?.recordLayoutShift(flipIndex, it) },
                        durationMs = { flipShifter?.scrollDurationMs ?: 400L },
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .graphicsLayer {
                                        alpha = (0.8f * visibilityFactor).coerceAtLeast(0.65f)
                                        clip = false
                                    },
                        ) {
                            if (distance <= 2 && isWordAnimEnabled && !romanBgWords.isNullOrEmpty()) {
                                WordLevelLyrics(
                                    mainText = romanBgText,
                                    words = romanBgWords,
                                    isActiveLine = isActive,
                                    positionProvider = currentPosition,
                                    adjustedEndTimeMs = adjustedEndTimeMs,
                                    lyricStyle = romanBgStyle.forDisplayedText(romanBgText),
                                    lineColor = lineColorProvider,
                                    expressiveAccent = textColor,
                                    isBackground = true,
                                    focusedAlpha = focusedAlphaProvider,
                                    alignment = alignment,
                                    textMeasurer = textMeasurer,
                                    animationStyle = animStyle,
                                    isPlaying = isPlaying,
                                )
                            } else {
                                Text(
                                    text = romanBgText,
                                    style = romanBgStyle.forDisplayedText(romanBgText),
                                    color = lineColor,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            val innerFlipEnabled = !isSelectionMode
            val mainFlipModifier = Modifier.lyricsInnerFlip(flipShifter, flipIndex, innerFlipEnabled)
            val translationFlipModifier = Modifier.lyricsInnerFlip(flipShifter, flipIndex, innerFlipEnabled)

            if (bgBeforeMain) {
                bgContent()
                romanBgContent()
                Column(horizontalAlignment = hAlign, modifier = mainFlipModifier) {
                    mainContent()
                    romanMainContent()
                }
            } else {
                Column(horizontalAlignment = hAlign, modifier = mainFlipModifier) {
                    mainContent()
                    romanMainContent()
                }
                bgContent()
                romanBgContent()
            }

            if (translated != null) {
                Text(
                    text = translated,
                    style = bgStyle.forDisplayedText(translated),
                    color = translationColor,
                    textAlign = alignment,
                    modifier =
                        translationFlipModifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                )
            }
        }
    }
}
