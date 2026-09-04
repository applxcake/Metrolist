package com.metrolist.shared.playlistimport

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.dismiss
import com.metrolist.shared.generated.resources.import_error_empty_input
import com.metrolist.shared.generated.resources.import_error_empty_playlist
import com.metrolist.shared.generated.resources.import_error_generic
import com.metrolist.shared.generated.resources.import_error_no_library_matches
import com.metrolist.shared.generated.resources.import_error_no_tracks_recognized
import com.metrolist.shared.generated.resources.import_error_no_tracks_to_import
import com.metrolist.shared.generated.resources.import_error_youtube_dedicated_flow
import com.metrolist.shared.generated.resources.import_status_completed
import com.metrolist.shared.generated.resources.import_status_failed
import com.metrolist.shared.generated.resources.import_status_fetching_metadata
import com.metrolist.shared.generated.resources.import_status_fetching_tracks
import com.metrolist.shared.generated.resources.import_status_matching_tracks
import com.metrolist.shared.generated.resources.import_status_matching_tracks_short
import com.metrolist.shared.generated.resources.import_status_saving_tracks
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
fun PlaylistImportSidebarNotifier(
    isExpanded: Boolean,
    modifier: Modifier = Modifier,
    onExpandSidebar: (() -> Unit)? = null,
) {
    val activeImport by PlaylistImportStatusManager.activeImport.collectAsState()

    LaunchedEffect(activeImport?.id) {
        if (activeImport != null) {
            onExpandSidebar?.invoke()
        }
    }

    AnimatedVisibility(
        visible = activeImport != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        val current = activeImport ?: return@AnimatedVisibility

        if (isExpanded) {
            ExpandedSidebarNotifierCard(
                importInfo = current,
                onCancelOrDismiss = {
                    if (current.state is ImportProgressState.Completed || current.state is ImportProgressState.Failed) {
                        PlaylistImportStatusManager.dismiss()
                    } else {
                        PlaylistImportStatusManager.cancel()
                    }
                },
            )
        } else {
            CollapsedSidebarNotifierBadge(
                importInfo = current,
                onClick = { onExpandSidebar?.invoke() },
            )
        }
    }
}

@Composable
fun PlaylistImportProgressCard(
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    val activeImport by PlaylistImportStatusManager.activeImport.collectAsState()
    val current = activeImport ?: return
    ExpandedSidebarNotifierCard(
        importInfo = current,
        onCancelOrDismiss = {
            onDismiss?.invoke()
            if (current.state is ImportProgressState.Completed || current.state is ImportProgressState.Failed) {
                PlaylistImportStatusManager.dismiss()
            } else {
                PlaylistImportStatusManager.cancel()
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun ExpandedSidebarNotifierCard(
    importInfo: ActivePlaylistImport,
    onCancelOrDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isCompleted = importInfo.state is ImportProgressState.Completed
    val isFailed = importInfo.state is ImportProgressState.Failed
    val isInProgress = !isCompleted && !isFailed

    LaunchedEffect(importInfo.id, isCompleted) {
        if (isCompleted) {
            delay(6000)
            PlaylistImportStatusManager.dismiss()
        }
    }

    val rotation =
        if (isInProgress) {
            val infiniteTransition = rememberInfiniteTransition(label = "importRotation")
            infiniteTransition
                .animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec =
                        infiniteRepeatable(
                            animation = tween(2000, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart,
                        ),
                    label = "rotationAngle",
                ).value
        } else {
            0f
        }

    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = colorScheme.surfaceContainerHigh,
            ),
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color =
                        when {
                            isFailed -> colorScheme.errorContainer
                            isCompleted -> colorScheme.primaryContainer
                            else -> colorScheme.secondaryContainer
                        },
                    modifier = Modifier.size(24.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector =
                                when {
                                    isFailed -> MetrolistIcons.Filled.Error
                                    isCompleted -> MetrolistIcons.Filled.Check
                                    else -> MetrolistIcons.Filled.Sync
                                },
                            contentDescription = null,
                            tint =
                                when {
                                    isFailed -> colorScheme.error
                                    isCompleted -> colorScheme.primary
                                    else -> colorScheme.onSecondaryContainer
                                },
                            modifier =
                                Modifier
                                    .size(14.dp)
                                    .rotate(rotation),
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    text = importInfo.playlistTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                IconButton(
                    onClick = onCancelOrDismiss,
                    modifier = Modifier.size(20.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Close,
                        contentDescription =
                            stringResource(
                                if (isCompleted || isFailed) Res.string.dismiss else Res.string.cancel,
                            ),
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            when (val state = importInfo.state) {
                is ImportProgressState.FetchingMetadata -> {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = colorScheme.primary,
                        trackColor = colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                    )
                    Text(
                        text = stringResource(Res.string.import_status_fetching_metadata),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                is ImportProgressState.LoadingTracks -> {
                    val progressFraction =
                        if (state.total != null && state.total > 0) {
                            state.loaded.toFloat() / state.total.toFloat()
                        } else {
                            null
                        }
                    if (progressFraction != null) {
                        LinearProgressIndicator(
                            progress = { progressFraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = colorScheme.primary,
                            trackColor = colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = colorScheme.primary,
                            trackColor = colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                        )
                    }
                    Text(
                        text =
                            stringResource(
                                Res.string.import_status_fetching_tracks,
                                state.loaded,
                                state.total?.toString() ?: "…",
                            ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                is ImportProgressState.ResolvingTracks -> {
                    val progressFraction =
                        (state.resolved.toFloat() / state.total.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    val percent = (progressFraction * 100).toInt()

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = colorScheme.primary,
                        trackColor = colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text =
                                stringResource(
                                    Res.string.import_status_matching_tracks_short,
                                    state.resolved,
                                    state.total,
                                ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary,
                        )
                    }
                    if (state.currentTrackTitle.isNotBlank()) {
                        val trackLabel =
                            if (state.currentTrackArtist.isNotBlank()) {
                                "${state.currentTrackTitle} • ${state.currentTrackArtist}"
                            } else {
                                state.currentTrackTitle
                            }
                        Text(
                            text = trackLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                is ImportProgressState.SavingToLibrary -> {
                    val progressFraction =
                        (state.saved.toFloat() / state.total.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    val percent = (progressFraction * 100).toInt()

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = colorScheme.primary,
                        trackColor = colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(Res.string.import_status_saving_tracks, state.saved, state.total),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary,
                        )
                    }
                }

                is ImportProgressState.Completed -> {
                    LinearProgressIndicator(
                        progress = { 1f },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = colorScheme.primary,
                        trackColor = colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                    )
                    Text(
                        text = stringResource(Res.string.import_status_completed),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.primary,
                    )
                }

                is ImportProgressState.Failed -> {
                    LinearProgressIndicator(
                        progress = { 1f },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = colorScheme.error,
                        trackColor = colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                    )
                    Text(
                        text =
                            state.message.ifBlank {
                                when (state.errorKey) {
                                    ImportErrorKey.EmptyInput -> stringResource(Res.string.import_error_empty_input)
                                    ImportErrorKey.YouTubeDedicatedFlow -> stringResource(Res.string.import_error_youtube_dedicated_flow)
                                    ImportErrorKey.InvalidYouTubeUrl -> stringResource(Res.string.import_error_empty_playlist)
                                    ImportErrorKey.NoTracksRecognized -> stringResource(Res.string.import_error_no_tracks_recognized)
                                    ImportErrorKey.NoTracksToImport -> stringResource(Res.string.import_error_no_tracks_to_import)
                                    ImportErrorKey.NoLibraryMatches -> stringResource(Res.string.import_error_no_library_matches)
                                    ImportErrorKey.Generic -> stringResource(Res.string.import_error_generic)
                                    null -> stringResource(Res.string.import_status_failed)
                                }
                            },
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                is ImportProgressState.DuplicateDetected -> {}

                is ImportProgressState.Idle -> {}
            }
        }
    }
}

@Composable
private fun CollapsedSidebarNotifierBadge(
    importInfo: ActivePlaylistImport,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isCompleted = importInfo.state is ImportProgressState.Completed
    val isFailed = importInfo.state is ImportProgressState.Failed

    val progressFraction: Float? =
        when (val state = importInfo.state) {
            is ImportProgressState.ResolvingTracks -> {
                (state.resolved.toFloat() / state.total.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            }

            is ImportProgressState.SavingToLibrary -> {
                (state.saved.toFloat() / state.total.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            }

            is ImportProgressState.LoadingTracks -> {
                if (state.total != null &&
                    state.total > 0
                ) {
                    (state.loaded.toFloat() / state.total.toFloat()).coerceIn(0f, 1f)
                } else {
                    null
                }
            }

            is ImportProgressState.Completed -> {
                1f
            }

            is ImportProgressState.Failed -> {
                1f
            }

            else -> {
                null
            }
        }

    Box(
        modifier =
            modifier
                .padding(vertical = 8.dp)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (progressFraction != null) {
            CircularProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier.size(38.dp),
                strokeWidth = 3.dp,
                color = if (isFailed) colorScheme.error else colorScheme.primary,
                trackColor = colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.size(38.dp),
                strokeWidth = 3.dp,
                color = colorScheme.primary,
                trackColor = colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
            )
        }

        Icon(
            imageVector =
                when {
                    isFailed -> MetrolistIcons.Filled.Error
                    isCompleted -> MetrolistIcons.Filled.Check
                    else -> MetrolistIcons.Filled.Download
                },
            contentDescription = importInfo.playlistTitle,
            tint =
                when {
                    isFailed -> colorScheme.error
                    isCompleted -> colorScheme.primary
                    else -> colorScheme.primary
                },
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun PlaylistImportFloatingNotifier(modifier: Modifier = Modifier) {
    val activeImport by PlaylistImportStatusManager.activeImport.collectAsState()

    AnimatedVisibility(
        visible = activeImport != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        val current = activeImport ?: return@AnimatedVisibility
        ExpandedSidebarNotifierCard(
            importInfo = current,
            onCancelOrDismiss = {
                if (current.state is ImportProgressState.Completed || current.state is ImportProgressState.Failed) {
                    PlaylistImportStatusManager.dismiss()
                } else {
                    PlaylistImportStatusManager.cancel()
                }
            },
        )
    }
}
