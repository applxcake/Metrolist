/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.desktop.ui.components.CollectionContextMenu
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.desktop.ui.components.SongMetadataRow
import com.metrolist.desktop.ui.components.cursorContextMenu
import com.metrolist.desktop.ui.components.rememberCursorContextMenuState
import com.metrolist.desktop.utils.CachedSongEntry
import com.metrolist.desktop.utils.DownloadManager
import com.metrolist.desktop.utils.SongCacheManager
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.artist
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cached_songs_empty
import com.metrolist.shared.generated.resources.cached_songs_empty_hint
import com.metrolist.shared.generated.resources.cached_songs_subtitle
import com.metrolist.shared.generated.resources.cached_songs_title
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.clear
import com.metrolist.shared.generated.resources.clear_collection_confirm
import com.metrolist.shared.generated.resources.collection_sort_newest
import com.metrolist.shared.generated.resources.collection_sort_oldest
import com.metrolist.shared.generated.resources.confirm_clear_collection
import com.metrolist.shared.generated.resources.confirm_delete_stored_audio
import com.metrolist.shared.generated.resources.deselect_all
import com.metrolist.shared.generated.resources.downloaded_songs_empty
import com.metrolist.shared.generated.resources.downloaded_songs_empty_hint
import com.metrolist.shared.generated.resources.downloaded_songs_subtitle
import com.metrolist.shared.generated.resources.downloaded_songs_title
import com.metrolist.shared.generated.resources.file_size
import com.metrolist.shared.generated.resources.liked_songs_empty
import com.metrolist.shared.generated.resources.liked_songs_empty_hint
import com.metrolist.shared.generated.resources.liked_songs_subtitle
import com.metrolist.shared.generated.resources.liked_songs_title
import com.metrolist.shared.generated.resources.menu
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.remove
import com.metrolist.shared.generated.resources.remove_from_device_desc
import com.metrolist.shared.generated.resources.remove_selected_count
import com.metrolist.shared.generated.resources.remove_songs_from_device_confirm
import com.metrolist.shared.generated.resources.select_all
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.sort_options
import com.metrolist.shared.generated.resources.stored_search_songs
import com.metrolist.shared.generated.resources.stored_sort_last_used
import com.metrolist.shared.generated.resources.title
import com.metrolist.shared.generated.resources.top_playlist_empty
import com.metrolist.shared.generated.resources.top_playlist_empty_hint
import com.metrolist.shared.generated.resources.top_playlist_subtitle
import com.metrolist.shared.generated.resources.top_playlist_title
import com.metrolist.shared.generated.resources.upload_action
import com.metrolist.shared.generated.resources.upload_failed_simple
import com.metrolist.shared.generated.resources.uploaded_songs_empty
import com.metrolist.shared.generated.resources.uploaded_songs_empty_hint
import com.metrolist.shared.generated.resources.uploaded_songs_subtitle
import com.metrolist.shared.generated.resources.uploaded_songs_title
import com.metrolist.shared.generated.resources.uploading_action
import com.metrolist.shared.model.CollectionMeta
import com.metrolist.shared.model.CollectionSort
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.presentCollection
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.CollectionFilterBar
import com.metrolist.shared.ui.components.CollectionFilterBarText
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.utils.formatFileSize
import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

@Composable
fun LocalPlaylistScreen(
    type: String,
    colorScheme: ColorScheme,
) {
    when (type) {
        "liked" -> LikedPlaylistScreen(colorScheme)
        "top50" -> TopPlaylistScreen(colorScheme)
        "downloaded" -> DownloadedPlaylistScreen(colorScheme)
        "cached" -> CachedPlaylistScreen(colorScheme)
        "uploaded" -> UploadedPlaylistScreen(colorScheme)
        else -> TopPlaylistScreen(colorScheme)
    }
}

@Composable
private fun LikedPlaylistScreen(colorScheme: ColorScheme) {
    var ytmSongs by remember { mutableStateOf<List<SongItem>?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val canManageRemote = runCatching { GlobalYouTubeRepository.instance.canManagePlaylists() }.getOrDefault(false)
        if (canManageRemote) {
            val ytmPlaylist =
                LibraryContentState.librarySections["Library"]
                    ?.filterIsInstance<PlaylistItem>()
                    ?.find { (it.id.startsWith("LM:") || it.title.equals("Liked Music", ignoreCase = true)) && it.id != "liked" }

            if (ytmPlaylist != null) {
                isLoading = true
                try {
                    val playlistData = GlobalYouTubeRepository.instance.getPlaylist(ytmPlaylist.id)
                    val songs = playlistData.playlistSongs()
                    if (songs.isNotEmpty()) {
                        val distinctSongs = songs.distinctBy { it.id }
                        ytmSongs = distinctSongs
                        PlayerState.likedSongs = distinctSongs
                        PlayerState.saveLikedSongs()
                    }
                } catch (_: Exception) {
                    ytmSongs = null
                } finally {
                    isLoading = false
                }
            }
        }
    }

    val songs = ytmSongs ?: PlayerState.likedSongs

    if (isLoading) {
        LoadingScreen()
    } else {
        LocalPlaylistLayout(
            title = stringResource(Res.string.liked_songs_title),
            subtitle = stringResource(Res.string.liked_songs_subtitle),
            icon = MetrolistIcons.Filled.Favorite,
            iconBackground = colorScheme.error,
            songs = songs,
            colorScheme = colorScheme,
            emptyMessage = stringResource(Res.string.liked_songs_empty),
            emptyHint = stringResource(Res.string.liked_songs_empty_hint),
        )
    }
}

@Composable
private fun TopPlaylistScreen(colorScheme: ColorScheme) {
    val stats = PlayerState.topSongs
    val songs =
        stats.map { stat ->
            SongItem(
                id = stat.songId,
                title = stat.title,
                artists =
                    stat.artists.split(", ").map { name ->
                        com.metrolist.shared.model
                            .ArtistTiny(id = null, name = name)
                    },
                thumbnail = stat.thumbnailUrl ?: "https://img.youtube.com/vi/${stat.songId}/maxresdefault.jpg",
                duration = null,
                album = null,
            )
        }

    LocalPlaylistLayout(
        title = stringResource(Res.string.top_playlist_title),
        subtitle = stringResource(Res.string.top_playlist_subtitle),
        icon = MetrolistIcons.Outlined.Star,
        iconBackground = colorScheme.primaryContainer,
        iconTint = colorScheme.onPrimaryContainer,
        songs = songs,
        colorScheme = colorScheme,
        emptyMessage = stringResource(Res.string.top_playlist_empty),
        emptyHint = stringResource(Res.string.top_playlist_empty_hint),
        extraInfoProvider = { index, _ ->
            val playCount = stats.getOrNull(index)?.playCount
            if (playCount != null) {
                Text(
                    text = "$playCount",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(32.dp),
                )
            }
        },
    )
}

@Composable
private fun DownloadedPlaylistScreen(colorScheme: ColorScheme) {
    val downloadedFiles = LibraryState.downloadedFiles
    val songs = downloadedFiles.map { it.toSongItem() }
    val metadata =
        downloadedFiles.associate { file ->
            file.songId to
                CollectionMeta(
                    timestamp = file.downloadDate,
                    fileSize = File(file.audioFilePath).length() + (file.thumbnailFilePath?.let { File(it).length() } ?: 0L),
                )
        }

    LocalPlaylistLayout(
        title = stringResource(Res.string.downloaded_songs_title),
        subtitle = stringResource(Res.string.downloaded_songs_subtitle),
        icon = MetrolistIcons.Outlined.Download,
        iconBackground = colorScheme.secondaryContainer,
        iconTint = colorScheme.onSecondaryContainer,
        songs = songs,
        colorScheme = colorScheme,
        emptyMessage = stringResource(Res.string.downloaded_songs_empty),
        emptyHint = stringResource(Res.string.downloaded_songs_empty_hint),
        collectionMetadata = metadata,
        onRemoveSongs = { ids -> ids.forEach(DownloadManager::deleteDownload) },
        onClearCollection = DownloadManager::clearAllDownloads,
        extraInfoProvider = { _, _ ->
            Icon(
                MetrolistIcons.Outlined.Download,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        },
    )
}

@Composable
private fun CachedPlaylistScreen(colorScheme: ColorScheme) {
    val cachedSongIds by SongCacheManager.cachedSongIds.collectAsState()
    val cachedEntries = remember(cachedSongIds) { getSafeCachedSongs() }
    val songs = cachedEntries.map { it.toSafeSongItem() }
    val metadata =
        cachedEntries.associate { entry ->
            entry.songId to CollectionMeta(entry.cachedAt, entry.fileSize)
        }
    val sizeById = cachedEntries.associate { it.songId to it.fileSize }

    val cacheSizeMB = String.format("%.1f", SongCacheManager.getCacheSizeMB().toDouble())

    LocalPlaylistLayout(
        title = stringResource(Res.string.cached_songs_title),
        subtitle = stringResource(Res.string.cached_songs_subtitle, cacheSizeMB),
        icon = MetrolistIcons.Outlined.OfflinePin,
        iconBackground = colorScheme.tertiaryContainer,
        iconTint = colorScheme.onTertiaryContainer,
        songs = songs,
        colorScheme = colorScheme,
        emptyMessage = stringResource(Res.string.cached_songs_empty),
        emptyHint = stringResource(Res.string.cached_songs_empty_hint),
        collectionMetadata = metadata,
        onRemoveSongs = { ids -> ids.forEach(SongCacheManager::removeSongFromCache) },
        onClearCollection = SongCacheManager::clearCache,
        extraInfoProvider = { _, song ->
            val fileSize = sizeById[song.id]
            if (fileSize != null) {
                Text(
                    text = formatFileSize(fileSize),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    textAlign = TextAlign.End,
                )
            }
        },
    )
}

@Composable
private fun UploadedPlaylistScreen(colorScheme: ColorScheme) {
    val scope = rememberCoroutineScope()
    var songs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadError by remember { mutableStateOf<String?>(null) }

    suspend fun refreshUploads() {
        songs = withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.getLibraryUploadSongs(limit = 500) }
    }

    LaunchedEffect(Unit) {
        isLoading = true
        refreshUploads()
        isLoading = false
    }

    if (isLoading) {
        LoadingScreen()
        return
    }

    LocalPlaylistLayout(
        title = stringResource(Res.string.uploaded_songs_title),
        subtitle = stringResource(Res.string.uploaded_songs_subtitle),
        icon = MetrolistIcons.Outlined.CloudUpload,
        iconBackground = colorScheme.surfaceVariant,
        iconTint = colorScheme.onSurfaceVariant,
        songs = songs,
        colorScheme = colorScheme,
        emptyMessage = stringResource(Res.string.uploaded_songs_empty),
        emptyHint = uploadError ?: stringResource(Res.string.uploaded_songs_empty_hint),
        headerActionLabel = if (isUploading) stringResource(Res.string.uploading_action) else stringResource(Res.string.upload_action),
        headerActionIcon = MetrolistIcons.Outlined.CloudUpload,
        isHeaderActionLoading = isUploading,
        onHeaderAction = {
            val file = chooseUploadAudioFile()
            if (file != null) {
                scope.launch {
                    isUploading = true
                    uploadError = null
                    try {
                        val result =
                            withContext(Dispatchers.IO) {
                                GlobalYouTubeRepository.instance.uploadSong(file.name, file.length()) {
                                    file.inputStream().toByteReadChannel(Dispatchers.IO)
                                }
                            }
                        if (result.success) {
                            refreshUploads()
                        } else {
                            uploadError = result.errorMessage ?: "Upload failed."
                        }
                    } catch (e: Exception) {
                        uploadError = e.message ?: "Upload failed."
                    } finally {
                        isUploading = false
                    }
                }
            }
        },
    )
}

@Composable
private fun LocalPlaylistLayout(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color = Color.White,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    emptyMessage: String,
    emptyHint: String,
    extraInfoProvider: @Composable (Int, SongItem) -> Unit = { _, _ -> },
    headerActionLabel: String? = null,
    headerActionIcon: ImageVector? = null,
    isHeaderActionLoading: Boolean = false,
    onHeaderAction: (() -> Unit)? = null,
    collectionMetadata: Map<String, CollectionMeta>? = null,
    onRemoveSongs: ((Set<String>) -> Unit)? = null,
    onClearCollection: (() -> Unit)? = null,
) {
    val listState = HomeState.rememberListState("local_${title.lowercase().replace(" ", "_")}")
    var query by remember(title) { mutableStateOf("") }
    var sort by remember(title) { mutableStateOf(CollectionSort.NEWEST) }
    var selectedIds by remember(title) { mutableStateOf(emptySet<String>()) }
    var confirmSelectedRemoval by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val displayedSongs =
        remember(songs, collectionMetadata, query, sort) {
            if (collectionMetadata == null) {
                songs
            } else {
                songs.presentCollection(query, sort) { song ->
                    collectionMetadata[song.id]
                }
            }
        }
    val displayedIds = remember(displayedSongs) { displayedSongs.mapTo(mutableSetOf()) { it.id } }
    val selectionEnabled = collectionMetadata != null && onRemoveSongs != null
    LaunchedEffect(songs) {
        selectedIds = selectedIds.intersect(songs.mapTo(mutableSetOf()) { it.id })
    }
    val toggleSelection: (String) -> Unit = { id ->
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }
    val removeOne: (String) -> Unit = { id -> onRemoveSongs?.invoke(setOf(id)) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 960.dp || maxHeight < 700.dp) {
            LocalPlaylistCompactLayout(
                title,
                subtitle,
                icon,
                iconBackground,
                iconTint,
                displayedSongs,
                colorScheme,
                emptyMessage,
                emptyHint,
                listState,
                extraInfoProvider,
                headerActionLabel,
                headerActionIcon,
                isHeaderActionLoading,
                onHeaderAction,
                selectionEnabled,
                query,
                { query = it },
                sort,
                { sort = it },
                selectedIds,
                displayedIds,
                toggleSelection,
                removeOne,
                { confirmSelectedRemoval = true },
                { confirmClear = true },
            )
        } else {
            LocalPlaylistDesktopLayout(
                title,
                subtitle,
                icon,
                iconBackground,
                iconTint,
                displayedSongs,
                colorScheme,
                emptyMessage,
                emptyHint,
                listState,
                extraInfoProvider,
                headerActionLabel,
                headerActionIcon,
                isHeaderActionLoading,
                onHeaderAction,
                selectionEnabled,
                query,
                { query = it },
                sort,
                { sort = it },
                selectedIds,
                displayedIds,
                toggleSelection,
                removeOne,
                { confirmSelectedRemoval = true },
                { confirmClear = true },
            )
        }
    }

    if (confirmSelectedRemoval) {
        AlertDialog(
            onDismissRequest = { confirmSelectedRemoval = false },
            title = { Text(pluralStringResource(Res.plurals.remove_songs_from_device_confirm, selectedIds.size, selectedIds.size)) },
            text = { Text(stringResource(Res.string.confirm_delete_stored_audio)) },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveSongs?.invoke(selectedIds)
                        selectedIds = emptySet()
                        confirmSelectedRemoval = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colorScheme.error),
                ) { Text(stringResource(Res.string.remove)) }
            },
            dismissButton = { TextButton(onClick = { confirmSelectedRemoval = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(Res.string.clear_collection_confirm, title)) },
            text = { Text(stringResource(Res.string.confirm_clear_collection)) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearCollection?.invoke()
                        selectedIds = emptySet()
                        confirmClear = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colorScheme.error),
                ) { Text(stringResource(Res.string.clear)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

@Composable
private fun LocalPlaylistDesktopLayout(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    emptyMessage: String,
    emptyHint: String,
    listState: androidx.compose.foundation.lazy.LazyListState,
    extraInfoProvider: @Composable (Int, SongItem) -> Unit,
    headerActionLabel: String?,
    headerActionIcon: ImageVector?,
    isHeaderActionLoading: Boolean,
    onHeaderAction: (() -> Unit)?,
    selectionEnabled: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    sort: CollectionSort,
    onSortChange: (CollectionSort) -> Unit,
    selectedIds: Set<String>,
    displayedIds: Set<String>,
    onToggleSelection: (String) -> Unit,
    onRemoveOne: (String) -> Unit,
    onRemoveSelected: () -> Unit,
    onClear: () -> Unit,
) {
    val collectionMenu = rememberCursorContextMenuState()
    val navigator = LocalNavigator.current

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.widthIn(max = 1400.dp),
            shape = RoundedCornerShape(18.dp),
            color = colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { navigator.goBack() }) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back), tint = colorScheme.onSurface)
                    }
                }

                Spacer(Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    // Left Panel
                    Column(
                        modifier = Modifier.width(400.dp).cursorContextMenu(collectionMenu),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            modifier = Modifier.size(350.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = iconBackground,
                        ) {
                            val headerThumb = songs.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail
                            if (!headerThumb.isNullOrBlank()) {
                                AsyncImage(
                                    url = headerThumb,
                                    contentDescription = title,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(120.dp),
                                        tint = iconTint,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        Text(
                            title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(24.dp))

                        // Buttons
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs[0], songs) },
                                color = colorScheme.primary,
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier.height(56.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        MetrolistIcons.Rounded.PlayArrow,
                                        stringResource(Res.string.play),
                                        tint = colorScheme.onPrimary,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Text(
                                        stringResource(Res.string.play),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onPrimary,
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    if (songs.isNotEmpty()) {
                                        val shuffled = songs.shuffled()
                                        PlayerState.playTrack(shuffled[0], shuffled)
                                    }
                                },
                                color = colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier.height(56.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        MetrolistIcons.Default.Shuffle,
                                        "Shuffle",
                                        tint = colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Text(
                                        "Shuffle",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSecondaryContainer,
                                    )
                                }
                            }

                            Surface(
                                onClick = collectionMenu::open,
                                shape = CircleShape,
                                color = colorScheme.surfaceVariant,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        MetrolistIcons.Default.MoreVert,
                                        stringResource(Res.string.menu),
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                        if (headerActionLabel != null && headerActionIcon != null && onHeaderAction != null) {
                            TextButton(
                                onClick = onHeaderAction,
                                enabled = !isHeaderActionLoading,
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                Icon(headerActionIcon, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isHeaderActionLoading) stringResource(Res.string.uploading_action) else headerActionLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        if (selectionEnabled) {
                            val removeSelectedFmt = stringResource(Res.string.remove_selected_count)
                            CollectionFilterBar(
                                text =
                                    CollectionFilterBarText(
                                        searchLabel = stringResource(Res.string.stored_search_songs),
                                        sortLabels =
                                            CollectionSort.entries.associateWith {
                                                when (it) {
                                                    CollectionSort.NEWEST -> stringResource(Res.string.collection_sort_newest)
                                                    CollectionSort.OLDEST -> stringResource(Res.string.collection_sort_oldest)
                                                    CollectionSort.TITLE -> stringResource(Res.string.title)
                                                    CollectionSort.ARTIST -> stringResource(Res.string.artist)
                                                    CollectionSort.SIZE -> stringResource(Res.string.file_size)
                                                    CollectionSort.LAST_USED -> stringResource(Res.string.stored_sort_last_used)
                                                }
                                            },
                                        sortOptions = stringResource(Res.string.sort_options),
                                        selectAll = stringResource(Res.string.select_all),
                                        deselectAll = stringResource(Res.string.deselect_all),
                                        removeSelected = { count -> String.format(removeSelectedFmt, count) },
                                        clear = stringResource(Res.string.clear),
                                    ),
                                query = query,
                                onQueryChange = onQueryChange,
                                sort = sort,
                                onSortChange = onSortChange,
                                selectedCount = selectedIds.size,
                                selectAllEnabled = displayedIds.isNotEmpty(),
                                allDisplayedSelected = displayedIds.isNotEmpty() && displayedIds.all(selectedIds::contains),
                                onSelectAll = {
                                    if (displayedIds.isNotEmpty() && displayedIds.all(selectedIds::contains)) {
                                        displayedIds.forEach(onToggleSelection)
                                    } else {
                                        (displayedIds - selectedIds).forEach(onToggleSelection)
                                    }
                                },
                                onRemoveSelected = onRemoveSelected,
                                onClear = onClear,
                            )
                        }
                        if (songs.isEmpty()) {
                            EmptyState(icon, emptyMessage, emptyHint, colorScheme, Modifier.weight(1f))
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentPadding = PaddingValues(bottom = 32.dp),
                            ) {
                                itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                                    LocalTrackRow(
                                        index,
                                        song,
                                        songs,
                                        colorScheme,
                                        false,
                                        extraInfoProvider,
                                        song.id in selectedIds,
                                        if (selectionEnabled &&
                                            selectedIds.isNotEmpty()
                                        ) {
                                            ({ onToggleSelection(song.id) })
                                        } else {
                                            null
                                        },
                                        if (selectionEnabled) ({ onRemoveOne(song.id) }) else null,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        CollectionContextMenu(
            title = title,
            subtitle = subtitle,
            songs = songs,
            fallbackIcon = icon,
            expanded = collectionMenu.expanded,
            offset = collectionMenu.offset,
            onDismiss = collectionMenu::dismiss,
        )
    }
}

@Composable
private fun LocalPlaylistCompactLayout(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    emptyMessage: String,
    emptyHint: String,
    listState: androidx.compose.foundation.lazy.LazyListState,
    extraInfoProvider: @Composable (Int, SongItem) -> Unit,
    headerActionLabel: String?,
    headerActionIcon: ImageVector?,
    isHeaderActionLoading: Boolean,
    onHeaderAction: (() -> Unit)?,
    selectionEnabled: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    sort: CollectionSort,
    onSortChange: (CollectionSort) -> Unit,
    selectedIds: Set<String>,
    displayedIds: Set<String>,
    onToggleSelection: (String) -> Unit,
    onRemoveOne: (String) -> Unit,
    onRemoveSelected: () -> Unit,
    onClear: () -> Unit,
) {
    val collectionMenu = rememberCursorContextMenuState()
    val navigator = LocalNavigator.current

    Box {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        ) {
            item(key = "compact_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().cursorContextMenu(collectionMenu),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { navigator.goBack() }) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back), tint = colorScheme.onSurface)
                    }
                    IconButton(onClick = collectionMenu::open) {
                        Icon(MetrolistIcons.Default.MoreVert, "Menu", tint = colorScheme.onSurface)
                    }
                }
                Spacer(Modifier.height(16.dp))

                Row(
                    Modifier.fillMaxWidth().padding(bottom = 24.dp).cursorContextMenu(collectionMenu),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Surface(
                        modifier = Modifier.size(160.dp).shadow(16.dp, RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp),
                        color = iconBackground,
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(icon, null, modifier = Modifier.size(64.dp), tint = iconTint)
                        }
                    }
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs[0], songs) },
                                color = colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        MetrolistIcons.Filled.PlayArrow,
                                        stringResource(Res.string.play),
                                        tint = colorScheme.onPrimary,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    val shuffled = songs.shuffled()
                                    if (shuffled.isNotEmpty()) PlayerState.playTrack(shuffled.first(), shuffled)
                                },
                                color = colorScheme.secondaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        MetrolistIcons.Default.Shuffle,
                                        "Shuffle",
                                        tint = colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                        if (headerActionLabel != null && headerActionIcon != null && onHeaderAction != null) {
                            TextButton(onClick = onHeaderAction, enabled = !isHeaderActionLoading) {
                                Icon(headerActionIcon, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isHeaderActionLoading) "Uploading" else headerActionLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
            if (selectionEnabled) {
                item(key = "collection_controls") {
                    val removeSelectedFmt = stringResource(Res.string.remove_selected_count)
                    CollectionFilterBar(
                        text =
                            CollectionFilterBarText(
                                searchLabel = stringResource(Res.string.stored_search_songs),
                                sortLabels =
                                    CollectionSort.entries.associateWith {
                                        when (it) {
                                            CollectionSort.NEWEST -> stringResource(Res.string.collection_sort_newest)
                                            CollectionSort.OLDEST -> stringResource(Res.string.collection_sort_oldest)
                                            CollectionSort.TITLE -> stringResource(Res.string.title)
                                            CollectionSort.ARTIST -> stringResource(Res.string.artist)
                                            CollectionSort.SIZE -> stringResource(Res.string.file_size)
                                            CollectionSort.LAST_USED -> stringResource(Res.string.stored_sort_last_used)
                                        }
                                    },
                                sortOptions = stringResource(Res.string.sort_options),
                                selectAll = stringResource(Res.string.select_all),
                                deselectAll = stringResource(Res.string.deselect_all),
                                removeSelected = { count -> String.format(removeSelectedFmt, count) },
                                clear = stringResource(Res.string.clear),
                            ),
                        query = query,
                        onQueryChange = onQueryChange,
                        sort = sort,
                        onSortChange = onSortChange,
                        selectedCount = selectedIds.size,
                        selectAllEnabled = displayedIds.isNotEmpty(),
                        allDisplayedSelected = displayedIds.isNotEmpty() && displayedIds.all(selectedIds::contains),
                        onSelectAll = {
                            if (displayedIds.isNotEmpty() && displayedIds.all(selectedIds::contains)) {
                                displayedIds.forEach(onToggleSelection)
                            } else {
                                (displayedIds - selectedIds).forEach(onToggleSelection)
                            }
                        },
                        onRemoveSelected = onRemoveSelected,
                        onClear = onClear,
                    )
                }
            }
            if (songs.isEmpty()) {
                item { EmptyState(icon, emptyMessage, emptyHint, colorScheme, Modifier.fillMaxWidth().padding(top = 64.dp)) }
            } else {
                itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                    LocalTrackRow(
                        index,
                        song,
                        songs,
                        colorScheme,
                        true,
                        extraInfoProvider,
                        song.id in selectedIds,
                        if (selectionEnabled &&
                            selectedIds.isNotEmpty()
                        ) {
                            ({ onToggleSelection(song.id) })
                        } else {
                            null
                        },
                        if (selectionEnabled) ({ onRemoveOne(song.id) }) else null,
                    )
                }
            }
        }

        CollectionContextMenu(
            title = title,
            subtitle = subtitle,
            songs = songs,
            fallbackIcon = icon,
            expanded = collectionMenu.expanded,
            offset = collectionMenu.offset,
            onDismiss = collectionMenu::dismiss,
        )
    }
}

@Composable
private fun LocalTrackRow(
    index: Int,
    song: SongItem,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    isCompact: Boolean,
    extraInfo: @Composable (Int, SongItem) -> Unit,
    selected: Boolean = false,
    onToggleSelection: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    val contextMenu = rememberCursorContextMenuState()
    val isCurrentTrack by remember(song.id) { derivedStateOf { PlayerState.currentTrack?.id == song.id } }
    val shape = connectedLocalSongShape(index, songs.lastIndex)

    Box(Modifier.cursorContextMenu(contextMenu)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 64.dp else 56.dp)
                    .padding(bottom = 4.dp)
                    .clip(shape)
                    .background(
                        if (selected) {
                            colorScheme.primaryContainer
                        } else if (isCurrentTrack) {
                            colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        } else {
                            colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
                        },
                    ).semantics { if (onToggleSelection != null) this.selected = selected }
                    .clickable { if (onToggleSelection != null) onToggleSelection() else PlayerState.playTrack(song, songs) }
                    .padding(horizontal = if (isCompact) 12.dp else 16.dp, vertical = if (isCompact) 8.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                AsyncImage(
                    url = song.thumbnail ?: "https://img.youtube.com/vi/${song.id}/maxresdefault.jpg",
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(4.dp),
                )
                if (isCurrentTrack) {
                    Box(
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NowPlayingBars(PlayerState.isPlaying, Color.White, Modifier.size(20.dp))
                    }
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isCurrentTrack) colorScheme.primary else colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SongMetadataRow(song, colorScheme)
            }

            extraInfo(index, song)

            if (onToggleSelection != null) {
                Checkbox(checked = selected, onCheckedChange = null)
            }

            if (onRemove != null) {
                IconButton(onClick = onRemove, modifier = Modifier.size(if (isCompact) 40.dp else 32.dp)) {
                    Icon(
                        MetrolistIcons.Outlined.Delete,
                        "Remove from device",
                        tint = colorScheme.error,
                        modifier = Modifier.size(if (isCompact) 20.dp else 18.dp),
                    )
                }
            }

            IconButton(onClick = contextMenu::open, modifier = Modifier.size(if (isCompact) 40.dp else 32.dp)) {
                Icon(
                    MetrolistIcons.Default.MoreVert,
                    "Menu",
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(if (isCompact) 20.dp else 18.dp),
                )
            }
        }
        SongContextMenu(song = song, expanded = contextMenu.expanded, offset = contextMenu.offset, onDismiss = contextMenu::dismiss)
    }
}

private fun connectedLocalSongShape(
    index: Int,
    lastIndex: Int,
): RoundedCornerShape =
    when {
        lastIndex == 0 -> RoundedCornerShape(16.dp)
        index == 0 -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
        index == lastIndex -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
        else -> RoundedCornerShape(4.dp)
    }

private fun getSafeCachedSongs(): List<CachedSongEntry> =
    try {
        SongCacheManager.getCachedSongs()
    } catch (e: Exception) {
        emptyList()
    }

private fun chooseUploadAudioFile(): File? {
    val chooser = JFileChooser()
    chooser.fileFilter = FileNameExtensionFilter("Audio files", "mp3", "m4a", "wma", "flac", "ogg")
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}

private fun CachedSongEntry.toSafeSongItem(): SongItem {
    val safeThumbnail =
        try {
            thumbnailPath?.let { path ->
                val file = File(path)
                if (file.exists() && file.length() > 0) file.toURI().toString() else null
            }
        } catch (e: Exception) {
            null
        }

    return SongItem(
        id = songId,
        title = title,
        artists =
            listOf(
                com.metrolist.shared.model
                    .ArtistTiny(id = null, name = artist),
            ),
        thumbnail = safeThumbnail,
        duration = null,
        album = null,
    )
}

@Composable
private fun EmptyState(
    icon: ImageVector,
    message: String,
    hint: String,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Icon(icon, null, modifier = Modifier.size(52.dp), tint = colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            Spacer(Modifier.height(14.dp))
            Text(message, style = MaterialTheme.typography.titleMedium, color = colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
            )
        }
    }
}
