@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.scroll_carousel
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.isDesktop
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun CarouselControls(
    state: ScrollableState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onScrollFinished: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val showControls = isDesktop && (state.canScrollBackward || state.canScrollForward)
    Column {
        Box {
            Box(Modifier.padding(horizontal = if (showControls) 48.dp else 0.dp)) { content() }
            if (showControls) {
                Row(
                    Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    FilledTonalIconButton(
                        onClick = onPrevious,
                        enabled = state.canScrollBackward,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(Res.string.previous))
                    }
                    FilledTonalIconButton(
                        onClick = onNext,
                        enabled = state.canScrollForward,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(Res.string.next))
                    }
                }
            }
        }
        if (showControls) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                val density = LocalDensity.current
                val metrics = scrollbarMetrics(state, with(density) { maxWidth.toPx() }, with(density) { 32.dp.toPx() })
                if (metrics != null) {
                    val trackLength = metrics.trackLength - metrics.thumbLength
                    val description = stringResource(Res.string.scroll_carousel)
                    val fraction = if (trackLength > 0f) metrics.thumbOffset / trackLength else 0f
                    val sliderState = rememberSliderState(value = fraction)
                    sliderState.value = fraction
                    val interactionSource = remember { MutableInteractionSource() }
                    val focused by interactionSource.collectIsFocusedAsState()
                    Slider(
                        state = sliderState,
                        interactionSource = interactionSource,
                        onValueChange = { position ->
                            val target = position * metrics.maxScroll
                            scope.launch {
                                state.scroll {
                                    val offset = state.scrollIndicatorState?.scrollOffset ?: return@scroll
                                    scrollBy(target - offset)
                                }
                            }
                        },
                        onValueChangeFinished = onScrollFinished,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = description }
                                .then(
                                    if (focused) {
                                        Modifier.border(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(4.dp),
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        thumb = {
                            Box(
                                Modifier
                                    .width(with(density) { metrics.thumbLength.toDp() })
                                    .height(8.dp)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(4.dp)),
                            )
                        },
                        track = {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(2.dp)),
                            )
                        },
                    )
                }
            }
        }
    }
}
