/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.ListenTogetherState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.utils.DownloadManager
import com.metrolist.desktop.utils.DownloadState
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.add_to_bottom_of_queue
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.add_to_top_of_queue
import com.metrolist.shared.generated.resources.change_playlist_name
import com.metrolist.shared.generated.resources.delete_downloaded_audio
import com.metrolist.shared.generated.resources.delete_playlist
import com.metrolist.shared.generated.resources.dislike_song
import com.metrolist.shared.generated.resources.download_album
import com.metrolist.shared.generated.resources.download_all
import com.metrolist.shared.generated.resources.download_episodes
import com.metrolist.shared.generated.resources.download_playlist
import com.metrolist.shared.generated.resources.downloading_percent
import com.metrolist.shared.generated.resources.make_available_offline
import com.metrolist.shared.generated.resources.move_down
import com.metrolist.shared.generated.resources.move_up
import com.metrolist.shared.generated.resources.pin_to_speed_dial
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.play_next
import com.metrolist.shared.generated.resources.remove_dislike
import com.metrolist.shared.generated.resources.remove_download
import com.metrolist.shared.generated.resources.remove_from_library
import com.metrolist.shared.generated.resources.remove_from_playlist
import com.metrolist.shared.generated.resources.remove_from_saved_episodes
import com.metrolist.shared.generated.resources.remove_from_saved_podcasts
import com.metrolist.shared.generated.resources.rename
import com.metrolist.shared.generated.resources.save_episode
import com.metrolist.shared.generated.resources.save_podcast
import com.metrolist.shared.generated.resources.select_songs
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.start_radio
import com.metrolist.shared.generated.resources.subscribe
import com.metrolist.shared.generated.resources.suggest_to_host
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.generated.resources.unpin_from_speed_dial
import com.metrolist.shared.generated.resources.unsubscribe
import com.metrolist.shared.generated.resources.view_album
import com.metrolist.shared.generated.resources.view_artist
import com.metrolist.shared.generated.resources.view_podcast
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.ComponentShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

@Stable
class CursorContextMenuState {
    var expanded by mutableStateOf(false)
        private set
    var offset by mutableStateOf(DpOffset.Zero)
        private set

    fun open() {
        expanded = true
    }

    fun openAnchored() {
        offset = DpOffset.Zero
        expanded = true
    }

    fun dismiss() {
        expanded = false
    }

    internal fun updateCursor(
        position: Offset,
        density: androidx.compose.ui.unit.Density,
    ) {
        with(density) { offset = DpOffset(position.x.toDp(), position.y.toDp()) }
    }
}

@Composable
fun rememberCursorContextMenuState(): CursorContextMenuState = remember { CursorContextMenuState() }

fun Modifier.cursorContextMenu(
    state: CursorContextMenuState,
    openOnSecondaryClick: Boolean = true,
): Modifier =
    composed {
        val density = LocalDensity.current
        var windowOrigin by remember(state) { mutableStateOf(Offset.Zero) }
        onGloballyPositioned { coordinates -> windowOrigin = coordinates.localToWindow(Offset.Zero) }
            .onPreviewKeyEvent { event ->
                val opensMenu = event.key == Key.Menu || (event.key == Key.F10 && event.isShiftPressed)
                if (event.type == KeyEventType.KeyDown && opensMenu) {
                    state.openAnchored()
                    true
                } else {
                    false
                }
            }.pointerInput(state, density, windowOrigin) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Press) {
                            event.changes.firstOrNull()?.let { state.updateCursor(windowOrigin + it.position, density) }
                            if (openOnSecondaryClick && event.buttons.isSecondaryPressed) state.open()
                        }
                    }
                }
            }
    }

@Composable
fun CursorDropdownMenu(
    expanded: Boolean,
    offset: DpOffset,
    onDismissRequest: () -> Unit,
    anchorOffset: DpOffset = DpOffset.Zero,
    animated: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (offset == DpOffset.Zero && animated) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            offset = anchorOffset,
            modifier = modifier.then(Modifier.heightIn(max = 720.dp)),
            shape = ComponentShapes.MenuExteriorShape,
            content = content,
        )
        return
    }
    val transition = updateTransition(targetState = expanded, label = "MenuTransition")
    if (!transition.currentState && !transition.targetState) return

    val density = LocalDensity.current
    val cursor = with(density) { IntOffset(offset.x.roundToPx(), offset.y.roundToPx()) }
    val anchorDelta = with(density) { IntOffset(anchorOffset.x.roundToPx(), anchorOffset.y.roundToPx()) }
    val positionProvider =
        remember(cursor, anchorDelta, offset) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: androidx.compose.ui.unit.IntRect,
                    windowSize: IntSize,
                    layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                    popupContentSize: IntSize,
                ): IntOffset {
                    val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
                    val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
                    return if (offset != DpOffset.Zero) {
                        IntOffset(cursor.x.coerceIn(0, maxX), cursor.y.coerceIn(0, maxY))
                    } else {
                        val x =
                            if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) {
                                anchorBounds.right - popupContentSize.width + anchorDelta.x
                            } else {
                                anchorBounds.left - anchorDelta.x
                            }
                        val y = anchorBounds.top - popupContentSize.height + anchorDelta.y
                        IntOffset(x.coerceIn(0, maxX), y.coerceIn(0, maxY))
                    }
                }
            }
        }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        transition.AnimatedVisibility(
            visible = { it },
            enter =
                fadeIn(animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)) +
                    scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)) +
                    expandVertically(expandFrom = Alignment.Top, animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)),
            exit =
                fadeOut(animationSpec = spring(dampingRatio = 0.8f, stiffness = 600f)) +
                    scaleOut(targetScale = 0.85f, animationSpec = spring(dampingRatio = 0.8f, stiffness = 600f)) +
                    shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = spring(dampingRatio = 0.8f, stiffness = 600f)),
        ) {
            Surface(
                shape = ComponentShapes.MenuExteriorShape,
                color = MenuDefaults.containerColor,
                tonalElevation = MenuDefaults.TonalElevation,
                shadowElevation = MenuDefaults.ShadowElevation,
            ) {
                Column(
                    modifier =
                        modifier
                            .widthIn(min = 200.dp, max = 400.dp)
                            .heightIn(max = 720.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                    content = content,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MediaContextMenu(
    expanded: Boolean,
    offset: DpOffset,
    anchorOffset: DpOffset = DpOffset.Zero,
    animated: Boolean = true,
    onDismiss: () -> Unit,
    title: String,
    subtitle: String?,
    thumbnail: String?,
    fallbackIcon: ImageVector? = null,
    thumbnailModifier: Modifier = Modifier.size(52.dp),
    isExplicit: Boolean = false,
    primaryActions: List<PlayerMenuAction> = emptyList(),
    actionGroups: List<List<PlayerMenuAction>>,
) {
    CursorDropdownMenu(expanded, offset, onDismiss, anchorOffset, animated) {
        Column(
            modifier = Modifier.width(360.dp).padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MediaContextMenuHeader(title, subtitle, thumbnail, fallbackIcon, thumbnailModifier, isExplicit)
            ExpressiveMenuPrimaryActions(primaryActions)

            val groups = actionGroups.filter { it.isNotEmpty() }
            groups.forEachIndexed { groupIndex, actions ->
                ExpressiveMenuActionGroup(actions, groupIndex, groups.size)
            }
        }
    }
}

@Composable
private fun MediaContextMenuHeader(
    title: String,
    subtitle: String?,
    thumbnail: String?,
    fallbackIcon: ImageVector?,
    thumbnailModifier: Modifier,
    isExplicit: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                thumbnailModifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            if (thumbnail != null) {
                AsyncImage(
                    url = thumbnail,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else if (fallbackIcon != null) {
                Icon(fallbackIcon, contentDescription = null, modifier = Modifier.size(28.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isExplicit) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            "E",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).basicMarquee(),
                )
            }
            subtitle?.takeIf(String::isNotBlank)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(),
                )
            }
        }
    }
}

@Composable
private fun ExpressiveMenuPrimaryActions(actions: List<PlayerMenuAction>) {
    if (actions.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        actions.take(3).forEachIndexed { index, action ->
            val shape =
                when {
                    actions.size == 1 -> ComponentShapes.MenuGroupShape

                    index == 0 -> RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 5.dp, bottomEnd = 5.dp)

                    index ==
                        actions
                            .take(
                                3,
                            ).lastIndex
                    -> RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp, topEnd = 20.dp, bottomEnd = 20.dp)

                    else -> RoundedCornerShape(5.dp)
                }
            Surface(
                onClick = action.onClick,
                enabled = action.enabled,
                modifier = Modifier.weight(1f).height(76.dp),
                shape = shape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(action.icon, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        action.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveMenuActionGroup(
    actions: List<PlayerMenuAction>,
    groupIndex: Int,
    groupCount: Int,
) {
    DropdownMenuGroup(
        shapes = MenuDefaults.groupShape(groupIndex, groupCount),
        modifier = Modifier.fillMaxWidth(),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        actions.forEachIndexed { index, action ->
            DropdownMenuItem(
                onClick = action.onClick,
                text = {
                    Text(action.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                supportingText =
                    action.description?.let { description ->
                        {
                            Text(
                                description,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                shape = MenuDefaults.itemShape(index, actions.size).shape,
                leadingIcon = {
                    Icon(action.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                },
                enabled = action.enabled,
            )
        }
    }
}

@Composable
fun SongContextMenu(
    song: SongItem,
    expanded: Boolean,
    offset: DpOffset = DpOffset.Zero,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    removeLabel: String? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
    onDismiss: () -> Unit,
) {
    val isLiked = PlayerState.isLiked(song.id)
    val isDisliked = PlayerState.isDisliked(song.id)
    val isGuest = PlayerState.isListenTogetherGuest()

    MediaContextMenu(
        expanded = expanded,
        offset = offset,
        onDismiss = onDismiss,
        title = song.title,
        subtitle = song.artists.joinToString(", ") { it.name },
        thumbnail = song.previewThumbnailUrl,
        thumbnailModifier = Modifier.songThumbSize(song, 52.dp),
        isExplicit = song.isExplicit,
        primaryActions =
            listOfNotNull(
                song.takeUnless { isGuest }?.let {
                    PlayerMenuAction(MetrolistIcons.Outlined.Sensors, stringResource(Res.string.start_radio)) {
                        PlayerState.startRadio(song)
                        onDismiss()
                    }
                },
                PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, stringResource(Res.string.add_to_playlist)) {
                    showAddToPlaylist(song)
                    onDismiss()
                },
                PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(Res.string.share)) {
                    shareSong(song)
                    onDismiss()
                },
            ),
        actionGroups =
            listOf(
                if (isGuest) {
                    listOf(
                        PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, stringResource(Res.string.suggest_to_host)) {
                            suggestToHost(song)
                            onDismiss()
                        },
                    )
                } else {
                    listOf(
                        PlayerMenuAction(
                            MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                            stringResource(Res.string.play_next),
                            stringResource(Res.string.add_to_top_of_queue),
                        ) {
                            PlayerState.playNext(song)
                            onDismiss()
                        },
                        PlayerMenuAction(
                            MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                            stringResource(Res.string.add_to_queue),
                            stringResource(Res.string.add_to_bottom_of_queue),
                        ) {
                            PlayerState.addToQueue(song)
                            onDismiss()
                        },
                    )
                },
                listOfNotNull(
                    onMoveUp?.let { action ->
                        PlayerMenuAction(MetrolistIcons.Default.ChevronLeft, stringResource(Res.string.move_up)) {
                            action()
                            onDismiss()
                        }
                    },
                    onMoveDown?.let { action ->
                        PlayerMenuAction(MetrolistIcons.Default.ChevronRight, stringResource(Res.string.move_down)) {
                            action()
                            onDismiss()
                        }
                    },
                    onRemoveFromPlaylist?.let { action ->
                        PlayerMenuAction(MetrolistIcons.Outlined.Delete, removeLabel ?: stringResource(Res.string.remove_from_playlist)) {
                            action()
                            onDismiss()
                        }
                    },
                ),
                listOfNotNull(
                    speedDialAction(
                        item = song,
                        pinLabel = stringResource(Res.string.pin_to_speed_dial),
                        unpinLabel = stringResource(Res.string.unpin_from_speed_dial),
                        onDismiss = onDismiss,
                    ),
                    onHideFromLibrary?.let { action -> hideFromLibraryAction(action, onDismiss) },
                    PlayerMenuAction(
                        if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                        if (isLiked) stringResource(Res.string.unlike) else stringResource(Res.string.action_like),
                    ) {
                        PlayerState.toggleLike(song)
                        onDismiss()
                    },
                    PlayerMenuAction(
                        MetrolistIcons.Filled.Remove,
                        if (isDisliked) stringResource(Res.string.remove_dislike) else stringResource(Res.string.dislike_song),
                    ) {
                        PlayerState.toggleDislike(song)
                        onDismiss()
                    },
                    songDownloadAction(song, onDismiss),
                ),
                buildList {
                    song.artists.filter { it.id != null }.forEach { artist ->
                        add(
                            PlayerMenuAction(
                                MetrolistIcons.Outlined.Person,
                                if (song.artists.count { it.id != null } ==
                                    1
                                ) {
                                    stringResource(Res.string.view_artist)
                                } else {
                                    stringResource(Res.string.view_artist) +
                                        " ${artist.name}"
                                },
                                artist.name,
                            ) {
                                ArtistState.fetchArtistData(requireNotNull(artist.id))
                                onDismiss()
                            },
                        )
                    }
                    val album = song.album
                    album?.id?.let { albumId ->
                        add(
                            PlayerMenuAction(
                                MetrolistIcons.Outlined.Album,
                                if (song.podcastId !=
                                    null
                                ) {
                                    stringResource(Res.string.view_podcast)
                                } else {
                                    stringResource(Res.string.view_album)
                                },
                                album.name,
                            ) {
                                if (song.podcastId != null) PodcastState.fetch(albumId) else PlaylistAlbumState.fetchAlbumData(albumId)
                                onDismiss()
                            },
                        )
                    }
                },
                additionalActions,
            ),
    )
}

@Composable
fun AlbumContextMenu(
    album: AlbumItem,
    songs: List<SongItem> = emptyList(),
    expanded: Boolean,
    offset: DpOffset = DpOffset.Zero,
    onDismiss: () -> Unit,
    onHideFromLibrary: (() -> Unit)? = null,
    pinnedId: String? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
) {
    MediaContextMenu(
        expanded = expanded,
        offset = offset,
        onDismiss = onDismiss,
        title = album.title,
        subtitle = album.artists.joinToString(", ") { it.name },
        thumbnail = album.thumbnail,
        primaryActions =
            listOf(
                collectionPlayAction(album, songs, onDismiss),
                collectionShuffleAction(album, songs, onDismiss),
                PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(Res.string.share)) {
                    AppState.copyToClipboard("https://music.youtube.com/playlist?list=${album.playlistId ?: album.id}")
                    onDismiss()
                },
            ),
        actionGroups =
            listOf(
                collectionQueueActions(album, songs, onDismiss),
                listOfNotNull(
                    speedDialAction(
                        item = album,
                        pinLabel = stringResource(Res.string.pin_to_speed_dial),
                        unpinLabel = stringResource(Res.string.unpin_from_speed_dial),
                        onDismiss = onDismiss,
                    ),
                    onHideFromLibrary?.let { action -> hideFromLibraryAction(action, onDismiss) },
                    collectionDownloadAction(album, songs, stringResource(Res.string.download_album), onDismiss),
                ),
                album.artists.filter { it.id != null }.map { artist ->
                    PlayerMenuAction(MetrolistIcons.Outlined.Person, stringResource(Res.string.view_artist), artist.name) {
                        ArtistState.fetchArtistData(requireNotNull(artist.id))
                        onDismiss()
                    }
                },
                additionalActions,
            ),
    )
}

@Composable
fun ArtistContextMenu(
    artist: ArtistItem,
    expanded: Boolean,
    offset: DpOffset = DpOffset.Zero,
    onDismiss: () -> Unit,
    onHideFromLibrary: (() -> Unit)? = null,
    pinnedId: String? = null,
    isSubscribed: Boolean? = null,
    onToggleSubscription: (() -> Unit)? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
) {
    MediaContextMenu(
        expanded = expanded,
        offset = offset,
        onDismiss = onDismiss,
        title = artist.title,
        subtitle = artist.subscribers,
        thumbnail = artist.thumbnail,
        primaryActions =
            listOf(
                collectionPlayAction(artist, emptyList(), onDismiss),
                collectionShuffleAction(artist, emptyList(), onDismiss),
                PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(Res.string.share)) {
                    AppState.copyToClipboard("https://music.youtube.com/channel/${artist.id}")
                    onDismiss()
                },
            ),
        actionGroups =
            listOf(
                collectionQueueActions(artist, emptyList(), onDismiss),
                listOfNotNull(
                    speedDialAction(
                        item = artist,
                        pinLabel = stringResource(Res.string.pin_to_speed_dial),
                        unpinLabel = stringResource(Res.string.unpin_from_speed_dial),
                        onDismiss = onDismiss,
                    ),
                    onToggleSubscription?.let { action ->
                        PlayerMenuAction(
                            if (isSubscribed == true) MetrolistIcons.Outlined.NotificationsNone else MetrolistIcons.Outlined.AddAlert,
                            if (isSubscribed == true) stringResource(Res.string.unsubscribe) else stringResource(Res.string.subscribe),
                        ) {
                            action()
                            onDismiss()
                        }
                    },
                    onHideFromLibrary?.let { action -> hideFromLibraryAction(action, onDismiss) },
                ),
                additionalActions,
            ),
    )
}

@Composable
fun PlaylistContextMenu(
    playlist: PlaylistItem,
    songs: List<SongItem> = emptyList(),
    expanded: Boolean,
    offset: DpOffset = DpOffset.Zero,
    onDismiss: () -> Unit,
    onSelect: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
    pinnedId: String? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
) {
    MediaContextMenu(
        expanded = expanded,
        offset = offset,
        onDismiss = onDismiss,
        title = playlist.title,
        subtitle = playlist.author,
        thumbnail = playlist.thumbnail,
        primaryActions =
            listOf(
                collectionPlayAction(playlist, songs, onDismiss),
                collectionShuffleAction(playlist, songs, onDismiss),
                PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(Res.string.share)) {
                    AppState.copyToClipboard("https://music.youtube.com/playlist?list=${playlist.id}")
                    onDismiss()
                },
            ),
        actionGroups =
            listOf(
                collectionQueueActions(playlist, songs, onDismiss),
                listOfNotNull(
                    speedDialAction(
                        item = playlist,
                        pinLabel = stringResource(Res.string.pin_to_speed_dial),
                        unpinLabel = stringResource(Res.string.unpin_from_speed_dial),
                        onDismiss = onDismiss,
                    ),
                    onHideFromLibrary?.let { action -> hideFromLibraryAction(action, onDismiss) },
                    collectionDownloadAction(playlist, songs, stringResource(Res.string.download_playlist), onDismiss),
                ),
                listOfNotNull(
                    onSelect?.let { action ->
                        PlayerMenuAction(MetrolistIcons.Outlined.LibraryMusic, stringResource(Res.string.select_songs)) {
                            action()
                            onDismiss()
                        }
                    },
                    onRename?.let { action ->
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.Edit,
                            stringResource(Res.string.rename),
                            stringResource(Res.string.change_playlist_name),
                        ) {
                            action()
                            onDismiss()
                        }
                    },
                    onDelete?.let { action ->
                        PlayerMenuAction(MetrolistIcons.Outlined.Delete, stringResource(Res.string.delete_playlist)) {
                            action()
                            onDismiss()
                        }
                    },
                ),
                additionalActions,
            ),
    )
}

@Composable
fun PodcastContextMenu(
    podcast: PodcastItem,
    songs: List<SongItem> = emptyList(),
    expanded: Boolean,
    offset: DpOffset = DpOffset.Zero,
    onDismiss: () -> Unit,
    onRemoveFromLibrary: (() -> Unit)? = null,
    pinnedId: String? = null,
    isSaved: Boolean? = null,
    onToggleSaved: (() -> Unit)? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
) {
    MediaContextMenu(
        expanded = expanded,
        offset = offset,
        onDismiss = onDismiss,
        title = podcast.title,
        subtitle = podcast.author,
        thumbnail = podcast.thumbnail,
        primaryActions =
            listOf(
                collectionPlayAction(podcast, songs, onDismiss),
                collectionShuffleAction(podcast, songs, onDismiss),
                PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(Res.string.share)) {
                    AppState.copyToClipboard("https://music.youtube.com/browse/${podcast.id}")
                    onDismiss()
                },
            ),
        actionGroups =
            listOf(
                collectionQueueActions(podcast, songs, onDismiss),
                listOfNotNull(
                    speedDialAction(
                        item = podcast,
                        pinLabel = stringResource(Res.string.pin_to_speed_dial),
                        unpinLabel = stringResource(Res.string.unpin_from_speed_dial),
                        onDismiss = onDismiss,
                    ),
                    onToggleSaved?.let { action ->
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.LibraryAdd,
                            if (isSaved ==
                                true
                            ) {
                                stringResource(Res.string.remove_from_saved_podcasts)
                            } else {
                                stringResource(Res.string.save_podcast)
                            },
                        ) {
                            action()
                            onDismiss()
                        }
                    },
                    onRemoveFromLibrary?.let { action -> hideFromLibraryAction(action, onDismiss) },
                    collectionDownloadAction(podcast, songs, stringResource(Res.string.download_episodes), onDismiss),
                ),
                additionalActions,
            ),
    )
}

@Composable
fun EpisodeContextMenu(
    episode: EpisodeItem,
    expanded: Boolean,
    offset: DpOffset = DpOffset.Zero,
    onDismiss: () -> Unit,
    onToggleSaved: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
) {
    val song = episode.toSongItem()
    val isGuest = PlayerState.isListenTogetherGuest()
    MediaContextMenu(
        expanded = expanded,
        offset = offset,
        onDismiss = onDismiss,
        title = episode.title,
        subtitle = episode.author?.name,
        thumbnail = episode.thumbnail,
        primaryActions =
            listOf(
                PlayerMenuAction(MetrolistIcons.Filled.PlayArrow, stringResource(Res.string.play), enabled = !isGuest) {
                    PlayerState.playTrack(song)
                    onDismiss()
                },
                PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, stringResource(Res.string.add_to_playlist)) {
                    showAddToPlaylist(song)
                    onDismiss()
                },
                PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(Res.string.share)) {
                    shareSong(song)
                    onDismiss()
                },
            ),
        actionGroups =
            listOf(
                if (isGuest) {
                    listOf(
                        PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, stringResource(Res.string.suggest_to_host)) {
                            suggestToHost(song)
                            onDismiss()
                        },
                    )
                } else {
                    listOf(
                        PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, stringResource(Res.string.play_next)) {
                            PlayerState.playNext(song)
                            onDismiss()
                        },
                        PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, stringResource(Res.string.add_to_queue)) {
                            PlayerState.addToQueue(song)
                            onDismiss()
                        },
                    )
                },
                listOfNotNull(
                    onToggleSaved?.let { action ->
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.LibraryAdd,
                            if (episode.saved) {
                                stringResource(
                                    Res.string.remove_from_saved_episodes,
                                )
                            } else {
                                stringResource(Res.string.save_episode)
                            },
                        ) {
                            action()
                            onDismiss()
                        }
                    },
                    speedDialAction(
                        item = episode,
                        pinLabel = stringResource(Res.string.pin_to_speed_dial),
                        unpinLabel = stringResource(Res.string.unpin_from_speed_dial),
                        onDismiss = onDismiss,
                    ),
                    onHideFromLibrary?.let { action -> hideFromLibraryAction(action, onDismiss) },
                    songDownloadAction(song, onDismiss),
                ),
                listOfNotNull(
                    episode.podcastId?.let { podcastId ->
                        PlayerMenuAction(MetrolistIcons.Outlined.Podcasts, stringResource(Res.string.view_podcast)) {
                            PodcastState.fetch(podcastId)
                            onDismiss()
                        }
                    },
                ),
                additionalActions,
            ),
    )
}

@Composable
fun CollectionContextMenu(
    title: String,
    subtitle: String?,
    songs: List<SongItem>,
    fallbackIcon: ImageVector,
    expanded: Boolean,
    offset: DpOffset = DpOffset.Zero,
    onDismiss: () -> Unit,
) {
    MediaContextMenu(
        expanded = expanded,
        offset = offset,
        onDismiss = onDismiss,
        title = title,
        subtitle = subtitle,
        thumbnail = null,
        fallbackIcon = fallbackIcon,
        primaryActions =
            listOf(
                directPlayAction(songs, onDismiss),
                directShuffleAction(songs, onDismiss),
            ),
        actionGroups =
            listOf(
                directQueueActions(songs, onDismiss),
                listOf(collectionDownloadAction(null, songs, stringResource(Res.string.download_all), onDismiss)),
            ),
    )
}

@Composable
fun LibraryItemContextMenu(
    playlist: PlaylistItem?,
    expanded: Boolean,
    offset: DpOffset,
    onDismiss: () -> Unit,
    onHide: () -> Unit,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    pinnedId: String? = null,
) {
    CursorDropdownMenu(expanded, offset, onDismiss) {
        val actions =
            listOfNotNull(
                onRename?.takeIf { playlist?.isEditable == true }?.let { action ->
                    PlayerMenuAction(MetrolistIcons.Outlined.Edit, stringResource(Res.string.rename)) {
                        action()
                        onDismiss()
                    }
                },
                onDelete?.takeIf { playlist?.isEditable == true }?.let { action ->
                    PlayerMenuAction(MetrolistIcons.Outlined.Delete, stringResource(Res.string.delete_playlist)) {
                        action()
                        onDismiss()
                    }
                },
                hideFromLibraryAction(onHide, onDismiss),
            )
        Column(Modifier.width(300.dp).padding(horizontal = 8.dp)) {
            ExpressiveMenuActionGroup(actions, 0, 1)
        }
    }
}

private fun showAddToPlaylist(song: SongItem) {
    PlayerState.showAddToPlaylistSong = song
    PlayerState.fetchUserPlaylists()
}

private fun shareSong(song: SongItem) {
    AppState.copyToClipboard("https://music.youtube.com/watch?v=${song.id}")
}

private fun suggestToHost(song: SongItem) {
    ListenTogetherState.listenTogetherManager.suggestTrack(
        TrackInfo(
            id = song.id,
            title = song.title,
            artist = song.artists.joinToString(", ") { it.name },
            album = song.album?.name,
            duration = song.duration?.times(1000) ?: 0L,
            thumbnail = song.thumbnail,
        ),
    )
}

@Composable
private fun speedDialAction(
    item: YTItem,
    pinLabel: String,
    unpinLabel: String,
    onDismiss: () -> Unit,
): PlayerMenuAction {
    val isPinned = item.id in HomeState.uiState.speedDialPinnedIds
    return PlayerMenuAction(
        MetrolistIcons.Filled.PushPin,
        if (isPinned) unpinLabel else pinLabel,
    ) {
        if (isPinned) HomeState.unpinSpeedDialItem(item.id) else HomeState.pinSpeedDialItem(item)
        onDismiss()
    }
}

@Composable
private fun hideFromLibraryAction(
    action: () -> Unit,
    onDismiss: () -> Unit,
) = PlayerMenuAction(MetrolistIcons.Filled.VisibilityOff, stringResource(Res.string.remove_from_library)) {
    action()
    onDismiss()
}

@Composable
internal fun songDownloadAction(
    song: SongItem,
    onDismiss: () -> Unit,
): PlayerMenuAction {
    val state = LibraryState.downloadStates[song.id]
    return when (state) {
        DownloadState.DOWNLOADING -> {
            PlayerMenuAction(
                MetrolistIcons.Outlined.Download,
                stringResource(Res.string.downloading_percent, ((LibraryState.downloadProgress[song.id] ?: 0f) * 100).toInt()),
                enabled = false,
            ) {}
        }

        DownloadState.DOWNLOADED -> {
            PlayerMenuAction(
                MetrolistIcons.Outlined.OfflinePin,
                stringResource(Res.string.remove_download),
                stringResource(Res.string.delete_downloaded_audio),
            ) {
                DownloadManager.deleteDownload(song.id)
                LibraryState.downloadedFiles = DownloadManager.getDownloadedFiles()
                LibraryState.downloadStates = DownloadManager.downloadStates.value
                onDismiss()
            }
        }

        else -> {
            PlayerMenuAction(
                MetrolistIcons.Outlined.Download,
                stringResource(Res.string.action_download),
                stringResource(Res.string.make_available_offline),
            ) {
                DownloadManager.download(song)
                onDismiss()
            }
        }
    }
}

@Composable
private fun collectionPlayAction(
    item: YTItem,
    songs: List<SongItem>,
    onDismiss: () -> Unit,
) = PlayerMenuAction(MetrolistIcons.Filled.PlayArrow, stringResource(Res.string.play), enabled = !PlayerState.isListenTogetherGuest()) {
    onDismiss()
    withMediaSongs(item, songs) { loaded -> PlayerState.playTrack(loaded.first(), loaded) }
}

@Composable
private fun collectionShuffleAction(
    item: YTItem,
    songs: List<SongItem>,
    onDismiss: () -> Unit,
) = PlayerMenuAction(MetrolistIcons.Outlined.Shuffle, stringResource(Res.string.shuffle), enabled = !PlayerState.isListenTogetherGuest()) {
    onDismiss()
    withMediaSongs(item, songs) { loaded ->
        val shuffled = loaded.shuffled()
        PlayerState.playTrack(shuffled.first(), shuffled)
    }
}

@Composable
private fun collectionQueueActions(
    item: YTItem,
    songs: List<SongItem>,
    onDismiss: () -> Unit,
) = listOf(
    PlayerMenuAction(
        MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
        stringResource(Res.string.play_next),
        stringResource(Res.string.add_to_top_of_queue),
        enabled = !PlayerState.isListenTogetherGuest(),
    ) {
        onDismiss()
        withMediaSongs(item, songs, PlayerState::playNext)
    },
    PlayerMenuAction(
        MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
        stringResource(Res.string.add_to_queue),
        stringResource(Res.string.add_to_bottom_of_queue),
        enabled = !PlayerState.isListenTogetherGuest(),
    ) {
        onDismiss()
        withMediaSongs(item, songs, PlayerState::addToQueue)
    },
)

@Composable
private fun collectionDownloadAction(
    item: YTItem?,
    songs: List<SongItem>,
    title: String,
    onDismiss: () -> Unit,
) = PlayerMenuAction(
    MetrolistIcons.Outlined.Download,
    title,
    stringResource(Res.string.make_available_offline),
    enabled = item != null || songs.isNotEmpty(),
) {
    onDismiss()
    if (songs.isNotEmpty()) {
        songs.forEach(DownloadManager::download)
    } else if (item != null) {
        withMediaSongs(item, songs) { loaded -> loaded.forEach(DownloadManager::download) }
    }
}

@Composable
private fun directPlayAction(
    songs: List<SongItem>,
    onDismiss: () -> Unit,
) = PlayerMenuAction(
    MetrolistIcons.Filled.PlayArrow,
    stringResource(Res.string.play),
    enabled =
        songs.isNotEmpty() && !PlayerState.isListenTogetherGuest(),
) {
    PlayerState.playTrack(songs.first(), songs)
    onDismiss()
}

@Composable
private fun directShuffleAction(
    songs: List<SongItem>,
    onDismiss: () -> Unit,
) = PlayerMenuAction(
    MetrolistIcons.Outlined.Shuffle,
    stringResource(Res.string.shuffle),
    enabled =
        songs.isNotEmpty() && !PlayerState.isListenTogetherGuest(),
) {
    val shuffled = songs.shuffled()
    PlayerState.playTrack(shuffled.first(), shuffled)
    onDismiss()
}

@Composable
private fun directQueueActions(
    songs: List<SongItem>,
    onDismiss: () -> Unit,
) = listOf(
    PlayerMenuAction(
        MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
        stringResource(Res.string.play_next),
        stringResource(Res.string.add_to_top_of_queue),
        songs.isNotEmpty() && !PlayerState.isListenTogetherGuest(),
    ) {
        PlayerState.playNext(songs)
        onDismiss()
    },
    PlayerMenuAction(
        MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
        stringResource(Res.string.add_to_queue),
        stringResource(Res.string.add_to_bottom_of_queue),
        songs.isNotEmpty() && !PlayerState.isListenTogetherGuest(),
    ) {
        PlayerState.addToQueue(songs)
        onDismiss()
    },
)

private fun withMediaSongs(
    item: YTItem,
    existingSongs: List<SongItem>,
    action: (List<SongItem>) -> Unit,
) {
    if (existingSongs.isNotEmpty()) {
        action(existingSongs)
        return
    }
    AppState.scope.launch {
        val songs =
            withContext(Dispatchers.IO) {
                when (item) {
                    is SongItem -> {
                        listOf(item)
                    }

                    is EpisodeItem -> {
                        listOf(item.toSongItem())
                    }

                    is AlbumItem -> {
                        GlobalYouTubeRepository.instance
                            .getAlbum(item.id)
                            ?.songs
                            .orEmpty()
                    }

                    is ArtistItem -> {
                        GlobalYouTubeRepository.instance.getArtistSongs(item.id)
                    }

                    is PlaylistItem -> {
                        GlobalYouTubeRepository.instance.getPlaylist(item.id).playlistSongs()
                    }

                    is PodcastItem -> {
                        GlobalYouTubeRepository.instance
                            .getPodcast(item.id)
                            ?.let { page ->
                                page.episodes.map { it.toSongItem(page.podcast.title) }
                            }.orEmpty()
                    }

                    else -> {
                        emptyList()
                    }
                }
            }
        if (songs.isNotEmpty()) action(songs)
    }
}
