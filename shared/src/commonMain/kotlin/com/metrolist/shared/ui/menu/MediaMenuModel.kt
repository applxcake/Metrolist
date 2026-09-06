package com.metrolist.shared.ui.menu

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.add_to_queue_desc
import com.metrolist.shared.generated.resources.delete_downloaded_audio
import com.metrolist.shared.generated.resources.delete_downloaded_episodes
import com.metrolist.shared.generated.resources.delete_playlist
import com.metrolist.shared.generated.resources.dislike_song
import com.metrolist.shared.generated.resources.download_desc
import com.metrolist.shared.generated.resources.downloading_percent
import com.metrolist.shared.generated.resources.edit
import com.metrolist.shared.generated.resources.edit_song_description
import com.metrolist.shared.generated.resources.export_album
import com.metrolist.shared.generated.resources.export_playlist
import com.metrolist.shared.generated.resources.hide_from_library
import com.metrolist.shared.generated.resources.move_down
import com.metrolist.shared.generated.resources.move_up
import com.metrolist.shared.generated.resources.pin_to_speed_dial
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.play_next
import com.metrolist.shared.generated.resources.play_next_desc
import com.metrolist.shared.generated.resources.remove
import com.metrolist.shared.generated.resources.remove_dislike
import com.metrolist.shared.generated.resources.remove_download
import com.metrolist.shared.generated.resources.remove_from_library
import com.metrolist.shared.generated.resources.remove_from_playlist
import com.metrolist.shared.generated.resources.remove_from_saved_podcasts
import com.metrolist.shared.generated.resources.rename
import com.metrolist.shared.generated.resources.rename_playlist_description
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
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

enum class MediaDownloadState {
    NOT_DOWNLOADED,
    DOWNLOADING,
    DOWNLOADED,
}

data class MediaMenuModel(
    val title: String,
    val subtitle: String?,
    val thumbnail: String?,
    val fallbackIcon: ImageVector? = null,
    val isExplicit: Boolean = false,
    val headerActions: List<PlayerMenuAction> = emptyList(),
    val primaryActions: List<PlayerMenuAction> = emptyList(),
    val actionGroups: List<List<PlayerMenuAction>> = emptyList(),
)

@Composable
fun songMediaMenuModel(
    song: SongItem,
    onDismiss: () -> Unit,
    isLiked: Boolean = false,
    isDisliked: Boolean = false,
    isGuest: Boolean = false,
    isPinned: Boolean = false,
    downloadState: MediaDownloadState = MediaDownloadState.NOT_DOWNLOADED,
    downloadProgress: Int = 0,
    onPlay: (() -> Unit)? = null,
    onLike: (() -> Unit)? = null,
    onDislike: (() -> Unit)? = null,
    onStartRadio: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onSuggestToHost: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String? = null,
    onEdit: (() -> Unit)? = null,
    onGoToArtist: ((String) -> Unit)? = null,
    onGoToAlbum: (() -> Unit)? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
): MediaMenuModel =
    MediaMenuModel(
        title = song.title,
        subtitle = song.artists.joinToString(", ") { it.name },
        thumbnail = song.thumbnail,
        isExplicit = song.isExplicit,
        headerActions =
            listOfNotNull(
                onLike?.let {
                    PlayerMenuAction(
                        icon = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                        title = stringResource(if (isLiked) Res.string.unlike else Res.string.action_like),
                        selected = isLiked,
                        onClick = it,
                    )
                },
                onPlay?.let {
                    action(
                        MetrolistIcons.Rounded.PlayArrow,
                        stringResource(Res.string.play),
                        onDismiss,
                        it,
                        prominent = true,
                    )
                },
            ),
        primaryActions =
            listOfNotNull(
                onStartRadio?.takeUnless { isGuest }?.let {
                    action(MetrolistIcons.Outlined.Sensors, stringResource(Res.string.start_radio), onDismiss, it)
                },
                onAddToPlaylist?.let {
                    PlayerMenuAction(
                        MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                        stringResource(Res.string.add_to_playlist),
                        onClick = it,
                    )
                },
                onShare?.let {
                    action(MetrolistIcons.Outlined.Share, stringResource(Res.string.share), onDismiss, it)
                },
            ),
        actionGroups =
            listOf(
                if (isGuest) {
                    listOfNotNull(
                        onSuggestToHost?.let {
                            action(
                                MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                stringResource(Res.string.suggest_to_host),
                                onDismiss,
                                it,
                            )
                        },
                    )
                } else {
                    queueActions(onDismiss, onPlayNext, onAddToQueue)
                },
                listOfNotNull(
                    onMoveUp?.let {
                        action(MetrolistIcons.Default.ChevronLeft, stringResource(Res.string.move_up), onDismiss, it)
                    },
                    onMoveDown?.let {
                        action(MetrolistIcons.Default.ChevronRight, stringResource(Res.string.move_down), onDismiss, it)
                    },
                    onRemove?.let {
                        action(
                            MetrolistIcons.Outlined.Delete,
                            removeLabel ?: stringResource(Res.string.remove_from_playlist),
                            onDismiss,
                            it,
                        )
                    },
                ),
                listOfNotNull(
                    pinAction(isPinned, onDismiss, onTogglePin),
                    hideAction(onDismiss, onHideFromLibrary),
                    onDislike?.let {
                        action(
                            if (isDisliked) MetrolistIcons.Filled.ThumbDown else MetrolistIcons.Outlined.ThumbDown,
                            stringResource(if (isDisliked) Res.string.remove_dislike else Res.string.dislike_song),
                            onDismiss,
                            it,
                        )
                    },
                    downloadAction(downloadState, downloadProgress, false, onDismiss, onDownload),
                    onEdit?.let {
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.Edit,
                            stringResource(Res.string.edit),
                            stringResource(Res.string.edit_song_description),
                            onClick = it,
                        )
                    },
                ),
                buildList {
                    if (onGoToArtist != null) {
                        song.artists.forEach { artist ->
                            artist.id?.let { artistId ->
                                add(
                                    action(
                                        MetrolistIcons.Outlined.Person,
                                        stringResource(Res.string.view_artist),
                                        onDismiss,
                                        onClick = { onGoToArtist(artistId) },
                                    ),
                                )
                            }
                        }
                    }
                    onGoToAlbum?.let {
                        add(
                            action(
                                MetrolistIcons.Outlined.Album,
                                stringResource(if (song.podcastId != null) Res.string.view_podcast else Res.string.view_album),
                                onDismiss,
                                it,
                            ),
                        )
                    }
                },
                additionalActions,
            ),
    )

@Composable
fun albumMediaMenuModel(
    album: AlbumItem,
    onDismiss: () -> Unit,
    isPinned: Boolean = false,
    downloadState: MediaDownloadState = MediaDownloadState.NOT_DOWNLOADED,
    downloadProgress: Int = 0,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
    onExport: (() -> Unit)? = null,
    onGoToArtist: ((String) -> Unit)? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
): MediaMenuModel =
    collectionMediaMenuModel(
        title = album.title,
        subtitle = album.artists.joinToString(", ") { it.name },
        thumbnail = album.thumbnail,
        onDismiss = onDismiss,
        isPinned = isPinned,
        downloadState = downloadState,
        downloadProgress = downloadProgress,
        onPlay = onPlay,
        onShuffle = onShuffle,
        onShare = onShare,
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        onTogglePin = onTogglePin,
        onDownload = onDownload,
        onHideFromLibrary = onHideFromLibrary,
        downloadIsPodcast = false,
        trailingGroups =
            listOf(
                listOfNotNull(
                    onAddToPlaylist?.let {
                        action(
                            MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                            stringResource(Res.string.add_to_playlist),
                            onDismiss,
                            it,
                        )
                    },
                ),
                listOfNotNull(
                    onExport?.let {
                        action(MetrolistIcons.Outlined.Share, stringResource(Res.string.export_album), onDismiss, it)
                    },
                ),
                if (onGoToArtist == null) {
                    emptyList()
                } else {
                    album.artists.mapNotNull { artist ->
                        artist.id?.let { artistId ->
                            action(
                                MetrolistIcons.Outlined.Person,
                                stringResource(Res.string.view_artist),
                                onDismiss,
                                onClick = { onGoToArtist(artistId) },
                            )
                        }
                    }
                },
                additionalActions,
            ),
    )

@Composable
fun artistMediaMenuModel(
    artist: ArtistItem,
    onDismiss: () -> Unit,
    isPinned: Boolean = false,
    isSubscribed: Boolean? = null,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onToggleSubscription: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
): MediaMenuModel =
    MediaMenuModel(
        title = artist.title,
        subtitle = artist.subscribers,
        thumbnail = artist.thumbnail,
        primaryActions = primaryActions(onDismiss, onPlay, onShuffle, onShare),
        actionGroups =
            listOf(
                queueActions(onDismiss, onPlayNext, onAddToQueue),
                listOfNotNull(
                    pinAction(isPinned, onDismiss, onTogglePin),
                    onToggleSubscription?.let {
                        action(
                            if (isSubscribed == true) MetrolistIcons.Outlined.NotificationsNone else MetrolistIcons.Outlined.AddAlert,
                            stringResource(if (isSubscribed == true) Res.string.unsubscribe else Res.string.subscribe),
                            onDismiss,
                            it,
                        )
                    },
                    hideAction(onDismiss, onHideFromLibrary),
                ),
                additionalActions,
            ),
    )

@Composable
fun playlistMediaMenuModel(
    playlist: PlaylistItem,
    onDismiss: () -> Unit,
    fallbackIcon: ImageVector? = null,
    isPinned: Boolean = false,
    showPinAction: Boolean = true,
    downloadState: MediaDownloadState = MediaDownloadState.NOT_DOWNLOADED,
    downloadProgress: Int = 0,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
    hideFromLibraryLabel: String? = null,
    onExport: (() -> Unit)? = null,
    onSelect: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
): MediaMenuModel =
    collectionMediaMenuModel(
        title = playlist.title,
        subtitle = playlist.author,
        thumbnail = playlist.thumbnail,
        fallbackIcon = fallbackIcon,
        onDismiss = onDismiss,
        isPinned = isPinned,
        downloadState = downloadState,
        downloadProgress = downloadProgress,
        onPlay = onPlay,
        onShuffle = onShuffle,
        onShare = onShare,
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        onTogglePin = onTogglePin.takeIf { showPinAction },
        onDownload = onDownload,
        onHideFromLibrary = onHideFromLibrary,
        hideFromLibraryLabel = hideFromLibraryLabel,
        downloadIsPodcast = false,
        trailingGroups =
            listOf(
                listOfNotNull(
                    onExport?.let {
                        action(MetrolistIcons.Outlined.Share, stringResource(Res.string.export_playlist), onDismiss, it)
                    },
                ),
                listOfNotNull(
                    onSelect?.let {
                        action(MetrolistIcons.Outlined.LibraryMusic, stringResource(Res.string.select_songs), onDismiss, it)
                    },
                    onRename?.let {
                        action(
                            MetrolistIcons.Outlined.Edit,
                            stringResource(Res.string.rename),
                            onDismiss,
                            it,
                            stringResource(Res.string.rename_playlist_description),
                        )
                    },
                    onDelete?.let {
                        action(
                            MetrolistIcons.Outlined.Delete,
                            stringResource(
                                if (playlist.isLocal) {
                                    Res.string.delete_playlist
                                } else {
                                    Res.string.remove_from_library
                                },
                            ),
                            onDismiss,
                            it,
                        )
                    },
                ),
                additionalActions,
            ),
    )

@Composable
fun podcastMediaMenuModel(
    podcast: PodcastItem,
    onDismiss: () -> Unit,
    isPinned: Boolean = false,
    isSaved: Boolean? = null,
    downloadState: MediaDownloadState = MediaDownloadState.NOT_DOWNLOADED,
    downloadProgress: Int = 0,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onToggleSaved: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onRemoveFromLibrary: (() -> Unit)? = null,
    additionalActions: List<PlayerMenuAction> = emptyList(),
): MediaMenuModel =
    collectionMediaMenuModel(
        title = podcast.title,
        subtitle = podcast.author,
        thumbnail = podcast.thumbnail,
        onDismiss = onDismiss,
        isPinned = isPinned,
        downloadState = downloadState,
        downloadProgress = downloadProgress,
        onPlay = onPlay,
        onShuffle = onShuffle,
        onShare = onShare,
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        onTogglePin = onTogglePin,
        onDownload = onDownload,
        onHideFromLibrary = onRemoveFromLibrary,
        downloadIsPodcast = true,
        extraLibraryAction =
            onToggleSaved?.let {
                action(
                    MetrolistIcons.Outlined.LibraryAdd,
                    stringResource(if (isSaved == true) Res.string.remove_from_saved_podcasts else Res.string.save_podcast),
                    onDismiss,
                    it,
                )
            },
        trailingGroups = listOf(additionalActions),
    )

@Composable
private fun collectionMediaMenuModel(
    title: String,
    subtitle: String?,
    thumbnail: String?,
    fallbackIcon: ImageVector? = null,
    onDismiss: () -> Unit,
    isPinned: Boolean,
    downloadState: MediaDownloadState,
    downloadProgress: Int,
    onPlay: (() -> Unit)?,
    onShuffle: (() -> Unit)?,
    onShare: (() -> Unit)?,
    onPlayNext: (() -> Unit)?,
    onAddToQueue: (() -> Unit)?,
    onTogglePin: (() -> Unit)?,
    onDownload: (() -> Unit)?,
    onHideFromLibrary: (() -> Unit)?,
    hideFromLibraryLabel: String? = null,
    downloadIsPodcast: Boolean,
    extraLibraryAction: PlayerMenuAction? = null,
    trailingGroups: List<List<PlayerMenuAction>>,
) = MediaMenuModel(
    title = title,
    subtitle = subtitle,
    thumbnail = thumbnail,
    fallbackIcon = fallbackIcon,
    headerActions =
        listOfNotNull(
            onPlay?.let {
                action(
                    MetrolistIcons.Filled.PlayArrow,
                    stringResource(Res.string.play),
                    onDismiss,
                    it,
                    prominent = true,
                )
            },
        ),
    primaryActions =
        listOfNotNull(
            onShuffle?.let { action(MetrolistIcons.Outlined.Shuffle, stringResource(Res.string.shuffle), onDismiss, it) },
            onShare?.let { action(MetrolistIcons.Outlined.Share, stringResource(Res.string.share), onDismiss, it) },
        ),
    actionGroups =
        listOf(
            queueActions(onDismiss, onPlayNext, onAddToQueue),
            listOfNotNull(
                pinAction(isPinned, onDismiss, onTogglePin),
                extraLibraryAction,
                hideAction(onDismiss, onHideFromLibrary, hideFromLibraryLabel),
                downloadAction(downloadState, downloadProgress, downloadIsPodcast, onDismiss, onDownload),
            ),
        ) + trailingGroups,
)

@Composable
private fun primaryActions(
    onDismiss: () -> Unit,
    onPlay: (() -> Unit)?,
    onShuffle: (() -> Unit)?,
    onShare: (() -> Unit)?,
) = listOfNotNull(
    onPlay?.let { action(MetrolistIcons.Rounded.PlayArrow, stringResource(Res.string.play), onDismiss, it) },
    onShuffle?.let { action(MetrolistIcons.Outlined.Shuffle, stringResource(Res.string.shuffle), onDismiss, it) },
    onShare?.let { action(MetrolistIcons.Outlined.Share, stringResource(Res.string.share), onDismiss, it) },
)

@Composable
private fun queueActions(
    onDismiss: () -> Unit,
    onPlayNext: (() -> Unit)?,
    onAddToQueue: (() -> Unit)?,
) = listOfNotNull(
    onPlayNext?.let {
        action(
            MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
            stringResource(Res.string.play_next),
            onDismiss,
            it,
            stringResource(Res.string.play_next_desc),
        )
    },
    onAddToQueue?.let {
        action(
            MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
            stringResource(Res.string.add_to_queue),
            onDismiss,
            it,
            stringResource(Res.string.add_to_queue_desc),
        )
    },
)

@Composable
private fun pinAction(
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onTogglePin: (() -> Unit)?,
) = onTogglePin?.let {
    action(
        MetrolistIcons.Filled.PushPin,
        stringResource(if (isPinned) Res.string.unpin_from_speed_dial else Res.string.pin_to_speed_dial),
        onDismiss,
        it,
    )
}

@Composable
private fun hideAction(
    onDismiss: () -> Unit,
    onHide: (() -> Unit)?,
    label: String? = null,
) = onHide?.let {
    action(MetrolistIcons.Filled.VisibilityOff, label ?: stringResource(Res.string.hide_from_library), onDismiss, it)
}

@Composable
private fun downloadAction(
    state: MediaDownloadState,
    progress: Int,
    isPodcast: Boolean,
    onDismiss: () -> Unit,
    onDownload: (() -> Unit)?,
): PlayerMenuAction? =
    onDownload?.let {
        when (state) {
            MediaDownloadState.NOT_DOWNLOADED -> {
                action(
                    MetrolistIcons.Outlined.Download,
                    stringResource(Res.string.action_download),
                    onDismiss,
                    it,
                    stringResource(Res.string.download_desc),
                )
            }

            MediaDownloadState.DOWNLOADING -> {
                PlayerMenuAction(
                    MetrolistIcons.Outlined.Download,
                    stringResource(Res.string.downloading_percent, progress.coerceIn(0, 100)),
                    enabled = false,
                ) {}
            }

            MediaDownloadState.DOWNLOADED -> {
                action(
                    MetrolistIcons.Outlined.OfflinePin,
                    stringResource(Res.string.remove_download),
                    onDismiss,
                    it,
                    stringResource(if (isPodcast) Res.string.delete_downloaded_episodes else Res.string.delete_downloaded_audio),
                )
            }
        }
    }

private fun action(
    icon: ImageVector,
    title: String,
    onDismiss: () -> Unit,
    onClick: () -> Unit,
    description: String? = null,
    selected: Boolean? = null,
    prominent: Boolean = false,
) = PlayerMenuAction(icon, title, description, selected = selected, prominent = prominent) {
    onClick()
    onDismiss()
}
