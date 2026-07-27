/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.components.SongMetadataRow
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_CACHE
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.viewmodels.toSongItem
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

internal enum class StoredCollectionSort(
    val labelRes: Int,
) {
    NEWEST(R.string.collection_sort_newest),
    OLDEST(R.string.collection_sort_oldest),
    TITLE(R.string.collection_sort_title),
    ARTIST(R.string.sort_by_artist),
    SIZE(R.string.file_size),
    LAST_USED(R.string.stored_sort_last_used),
}

internal fun presentStoredSongs(
    songs: List<SongItem>,
    entries: Map<String, CachedAudioEntity>,
    query: String,
    sort: StoredCollectionSort,
): List<SongItem> {
    val normalized = query.trim()
    val filtered =
        if (normalized.isEmpty()) {
            songs
        } else {
            songs.filter { song ->
                song.title.contains(normalized, ignoreCase = true) ||
                    song.artists.any { it.name.contains(normalized, ignoreCase = true) } ||
                    song.album?.name?.contains(normalized, ignoreCase = true) == true
            }
        }
    return when (sort) {
        StoredCollectionSort.NEWEST -> {
            filtered.sortedByDescending { entries[it.id]?.cachedAt ?: 0L }
        }

        StoredCollectionSort.OLDEST -> {
            filtered.sortedBy { entries[it.id]?.cachedAt ?: Long.MAX_VALUE }
        }

        StoredCollectionSort.TITLE -> {
            filtered.sortedBy { it.title.lowercase() }
        }

        StoredCollectionSort.ARTIST -> {
            filtered.sortedBy {
                it.artists
                    .firstOrNull()
                    ?.name
                    ?.lowercase()
                    .orEmpty()
            }
        }

        StoredCollectionSort.SIZE -> {
            filtered.sortedByDescending { entries[it.id]?.fileSize ?: 0L }
        }

        StoredCollectionSort.LAST_USED -> {
            filtered.sortedByDescending { entries[it.id]?.lastAccessedAt ?: 0L }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoPlaylistScreen(
    type: String,
    onBackClick: () -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val database: MusicDatabase = koinInject()
    val audioCacheManager: AudioCacheManager = koinInject()
    val songDownloadManager: SongDownloadManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }

    var currentType by remember(type) { mutableStateOf(type) }

    fun autoPlaylistTitle(type: String) =
        resources.getString(
            when (type) {
                "liked" -> R.string.liked_songs
                "downloaded" -> R.string.offline
                "top50" -> R.string.my_top_100
                "cached" -> R.string.cached_playlist
                "uploaded" -> R.string.uploaded_playlist_name
                "podcasts" -> R.string.podcasts
                else -> R.string.songs
            },
        )

    fun autoPlaylistIcon(type: String) =
        when (type) {
            "liked" -> MetrolistIcons.Rounded.FavoriteBorder
            "downloaded" -> MetrolistIcons.Outlined.Download
            "top50" -> MetrolistIcons.AutoMirrored.Outlined.TrendingUp
            "cached" -> MetrolistIcons.Outlined.Cached
            "uploaded" -> MetrolistIcons.Outlined.CloudUpload
            "podcasts" -> MetrolistIcons.Filled.Podcasts
            else -> MetrolistIcons.Outlined.LibraryMusic
        }

    val galleryItems =
        listOf(
            DetailGalleryItem("liked", autoPlaylistTitle("liked"), null),
            DetailGalleryItem("downloaded", autoPlaylistTitle("downloaded"), null),
            DetailGalleryItem("top50", autoPlaylistTitle("top50"), null),
            DetailGalleryItem("cached", autoPlaylistTitle("cached"), null),
            DetailGalleryItem("uploaded", autoPlaylistTitle("uploaded"), null),
            DetailGalleryItem("podcasts", autoPlaylistTitle("podcasts"), null),
        )

    // Load songs based on type
    var songs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isUploading by remember { mutableStateOf(false) }
    var hasLoadedOnce by remember { mutableStateOf(false) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    var showCollectionMenu by remember { mutableStateOf(false) }
    var collectionEntries by remember { mutableStateOf<List<CachedAudioEntity>>(emptyList()) }
    var collectionQuery by remember { mutableStateOf("") }
    var collectionSort by remember { mutableStateOf(StoredCollectionSort.NEWEST) }
    var selectedSongIds by remember { mutableStateOf(emptySet<String>()) }
    var showSelectedRemovalConfirmation by remember { mutableStateOf(false) }
    var selectedMenuSong by remember { mutableStateOf<SongItem?>(null) }

    val collectionEntryMap = remember(collectionEntries) { collectionEntries.associateBy(CachedAudioEntity::songId) }
    val isStoredCollection = currentType == "downloaded" || currentType == "cached"
    val displayedSongs =
        remember(songs, collectionEntryMap, collectionQuery, collectionSort, isStoredCollection) {
            if (isStoredCollection) presentStoredSongs(songs, collectionEntryMap, collectionQuery, collectionSort) else songs
        }
    val displayedSongIds = remember(displayedSongs) { displayedSongs.mapTo(mutableSetOf()) { it.id } }

    LaunchedEffect(songs) {
        selectedSongIds = selectedSongIds.intersect(songs.mapTo(mutableSetOf()) { it.id })
    }

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                        writer.appendLine("Title,Artist,Album,YouTube Music URL")
                        songs.forEach { song ->
                            writer.appendLine(
                                listOf(
                                    song.title,
                                    song.artists.joinToString(", ") { it.name },
                                    song.album?.name.orEmpty(),
                                    "https://music.youtube.com/watch?v=${song.id}",
                                ).joinToString(",") { value -> "\"${value.replace("\"", "\"\"")}\"" },
                            )
                        }
                    }
                }
            }
        }

    suspend fun loadUploadedSongs(): List<SongItem> = GlobalYouTubeRepository.instance.getLibraryUploadSongs(limit = 500)

    val uploadLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null || isUploading) return@rememberLauncherForActivityResult
            scope.launch {
                isUploading = true
                try {
                    val result =
                        withContext(Dispatchers.IO) {
                            val fileName = context.displayName(uri) ?: uri.lastPathSegment?.substringAfterLast('/') ?: "upload"
                            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                            GlobalYouTubeRepository.instance.uploadSong(fileName, bytes)
                        }
                    if (result.success) {
                        Toast.makeText(context, R.string.uploaded_song_to_youtube_music, Toast.LENGTH_SHORT).show()
                        if (currentType == "uploaded") songs = withContext(Dispatchers.IO) { loadUploadedSongs() }
                    } else {
                        Toast
                            .makeText(
                                context,
                                result.errorMessage ?: resources.getString(R.string.upload_failed),
                                Toast.LENGTH_LONG,
                            ).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, e.message ?: resources.getString(R.string.upload_failed), Toast.LENGTH_LONG).show()
                } finally {
                    isUploading = false
                }
            }
        }

    LaunchedEffect(currentType) {
        isLoading = true
        selectedSongIds = emptySet()
        collectionQuery = ""
        collectionEntries = emptyList()
        when (currentType) {
            "liked" -> {
                songs =
                    SongLikeState.likedSongs.ifEmpty {
                        database
                            .dao()
                            .likedSongsByCreateDateAsc()
                            .first()
                            .map { it.toSongItem() }
                    }

                if (GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable()) {
                    try {
                        val remoteSongs = mutableListOf<SongItem>()
                        val seenContinuations = mutableSetOf<String>()
                        var continuation: String? = null
                        var pageCount = 0
                        var complete: Boolean

                        do {
                            val page =
                                withContext(Dispatchers.IO) {
                                    GlobalYouTubeRepository.instance.getPlaylistPage("VLLM", continuation)
                                }
                            remoteSongs += page.items.filterIsInstance<SongItem>()
                            songs = BlockedContent.filterSongs(remoteSongs.distinctBy { it.id })
                            isLoading = false
                            hasLoadedOnce = true

                            continuation = page.continuation?.trim()?.takeIf(String::isNotEmpty)
                            pageCount++
                            complete =
                                continuation == null ||
                                !seenContinuations.add(continuation) ||
                                pageCount >= MAX_LIKED_PLAYLIST_PAGES
                        } while (!complete)

                        if (continuation == null) {
                            SongLikeState.replaceLikesFromRemote(remoteSongs)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Keep locally cached likes when the remote playlist cannot be refreshed.
                    }
                }
            }

            "downloaded" -> {
                database.dao().cachedAudioByKind(KIND_DOWNLOAD).collectLatest { downloadedSongs ->
                    collectionEntries = downloadedSongs
                    songs =
                        BlockedContent.filterSongs(
                            downloadedSongs.map { entry ->
                                SongItem(
                                    id = entry.songId,
                                    title = entry.title,
                                    thumbnail = entry.thumbnailUrl,
                                    artists =
                                        entry.artist.split(",").mapNotNull { name ->
                                            name.trim().takeIf { it.isNotBlank() && it != "Unknown" }?.let {
                                                ArtistTiny(
                                                    id = null,
                                                    name = it,
                                                )
                                            }
                                        },
                                    album = entry.album?.let { AlbumTiny(id = null, name = it) },
                                )
                            },
                        )
                    isLoading = false
                    hasLoadedOnce = true
                }
                return@LaunchedEffect
            }

            "cached" -> {
                database.dao().cachedAudioByKind(KIND_CACHE).collectLatest { cachedSongs ->
                    collectionEntries = cachedSongs
                    songs =
                        BlockedContent.filterSongs(
                            cachedSongs.map { entry ->
                                SongItem(
                                    id = entry.songId,
                                    title = entry.title,
                                    thumbnail = entry.thumbnailUrl,
                                    artists =
                                        entry.artist.split(",").mapNotNull { name ->
                                            name.trim().takeIf { it.isNotBlank() && it != "Unknown" }?.let {
                                                ArtistTiny(
                                                    id = null,
                                                    name = it,
                                                )
                                            }
                                        },
                                    album = entry.album?.let { AlbumTiny(id = null, name = it) },
                                )
                            },
                        )
                    isLoading = false
                    hasLoadedOnce = true
                }
                return@LaunchedEffect
            }

            "top50" -> {
                songs =
                    database
                        .dao()
                        .mostPlayedSongs(0L, limit = 100)
                        .first()
                        .map { it.toSongItem() }
            }

            "uploaded" -> {
                songs = loadUploadedSongs()
            }

            "podcasts" -> {
                songs =
                    database
                        .dao()
                        .savedPodcastEpisodesByCreateDateAsc()
                        .first()
                        .map { it.toSongItem() }
            }
        }
        songs = BlockedContent.filterSongs(songs)
        isLoading = false
        hasLoadedOnce = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onBackClick,
                        colors =
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
                            ),
                    ) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    val action =
                        when (currentType) {
                            "liked" -> ({ showCollectionMenu = true })
                            "downloaded", "cached" -> ({ showClearConfirmation = true })
                            "uploaded" -> ({ uploadLauncher.launch(arrayOf("audio/*", "application/octet-stream")) })
                            else -> null
                        }
                    if (action != null) {
                        FilledTonalIconButton(
                            onClick = action,
                            enabled = currentType != "uploaded" || !isUploading,
                            colors =
                                IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
                                ),
                        ) {
                            Icon(
                                imageVector =
                                    when (currentType) {
                                        "downloaded", "cached" -> MetrolistIcons.Outlined.Delete
                                        "uploaded" -> MetrolistIcons.Outlined.CloudUpload
                                        else -> MetrolistIcons.Default.MoreVert
                                    },
                                contentDescription =
                                    when (currentType) {
                                        "downloaded", "cached" -> stringResource(R.string.stored_clear_collection)
                                        "uploaded" -> stringResource(if (isUploading) R.string.uploading else R.string.upload)
                                        else -> stringResource(R.string.more_actions)
                                    },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
            )
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                isLoading && !hasLoadedOnce -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator()
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().focusGroup().focusRestorer(),
                        contentPadding = PaddingValues(bottom = miniPlayerInset + 16.dp),
                    ) {
                        item {
                            Spacer(Modifier.height(paddingValues.calculateTopPadding()))
                        }

                        item {
                            DetailArtGallery(
                                items = galleryItems,
                                selectedId = currentType,
                                onItemSelected = { currentType = it.id },
                            )
                        }

                        item {
                            AutoPlaylistHeader(
                                title = autoPlaylistTitle(currentType),
                                onPlayAll = {
                                    if (displayedSongs.isNotEmpty()) {
                                        playerConnection?.playQueue(
                                            displayedSongs,
                                            0,
                                            autoPlaylistTitle(currentType),
                                        )
                                    }
                                },
                                onShuffle = {
                                    if (displayedSongs.isNotEmpty()) {
                                        playerConnection?.playQueue(
                                            displayedSongs.shuffled(),
                                            0,
                                            autoPlaylistTitle(currentType),
                                        )
                                    }
                                },
                            )
                        }

                        if (isStoredCollection) {
                            item(key = "stored_collection_controls") {
                                StoredCollectionControls(
                                    query = collectionQuery,
                                    onQueryChange = { collectionQuery = it },
                                    sort = collectionSort,
                                    onSortChange = { collectionSort = it },
                                    selectedCount = selectedSongIds.size,
                                    allDisplayedSelected = displayedSongIds.isNotEmpty() && displayedSongIds.all(selectedSongIds::contains),
                                    onSelectAll = {
                                        selectedSongIds =
                                            if (displayedSongIds.isNotEmpty() && displayedSongIds.all(selectedSongIds::contains)) {
                                                selectedSongIds - displayedSongIds
                                            } else {
                                                selectedSongIds + displayedSongIds
                                            }
                                    },
                                    onRemoveSelected = { showSelectedRemovalConfirmation = true },
                                )
                            }
                        }

                        if (displayedSongs.isEmpty()) {
                            item {
                                if (isStoredCollection && collectionQuery.isNotBlank() && songs.isNotEmpty()) {
                                    Text(
                                        stringResource(R.string.stored_no_search_results),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(24.dp),
                                    )
                                } else {
                                    EmptyAutoPlaylistState(currentType)
                                }
                            }
                        }

                        itemsIndexed(displayedSongs, key = { _, song -> song.id }) { index, song ->
                            val shape = connectedSongShape(index, displayedSongs.lastIndex)
                            Box(modifier = if (isLoading) Modifier.shimmer() else Modifier) {
                                AutoPlaylistSongItem(
                                    song = song,
                                    shape = shape,
                                    isCurrentSong = song.id == currentSong?.id,
                                    isDownloaded = currentType == "downloaded",
                                    onClick = {
                                        if (selectedSongIds.isNotEmpty() && isStoredCollection) {
                                            selectedSongIds =
                                                if (song.id in selectedSongIds) selectedSongIds - song.id else selectedSongIds + song.id
                                        } else {
                                            playerConnection?.playQueue(displayedSongs, index, autoPlaylistTitle(currentType))
                                        }
                                    },
                                    selected = song.id in selectedSongIds,
                                    onToggleSelection =
                                        if (isStoredCollection) {
                                            {
                                                selectedSongIds =
                                                    if (song.id in selectedSongIds) selectedSongIds - song.id else selectedSongIds + song.id
                                            }
                                        } else {
                                            null
                                        },
                                    onShowMenu = { selectedMenuSong = song },
                                )
                            }
                        }

                        item {
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
            }

            if (isLoading && hasLoadedOnce) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = paddingValues.calculateTopPadding()),
                ) {
                    ContainedLoadingIndicator()
                }
            }
        }
    }

    selectedMenuSong?.let { song ->
        SongMenu(
            song = song,
            isLiked = SongLikeState.isLiked(song.id),
            onDismiss = { selectedMenuSong = null },
            onPlayNext = { playerConnection?.addToQueue(song, playNext = true) },
            onAddToQueue = { playerConnection?.addToQueue(song) },
            onLike = { SongLikeState.toggleLike(song) },
            onRemove =
                if (currentType == "downloaded" || currentType == "cached") {
                    {
                        scope.launch {
                            songDownloadManager.cancel(song.id)
                            if (currentType == "downloaded") {
                                audioCacheManager.removeDownload(song.id)
                            } else {
                                audioCacheManager.removeCache(song.id)
                            }
                        }
                    }
                } else {
                    null
                },
            removeLabel = stringResource(R.string.remove_from_device),
        )
    }

    if (showCollectionMenu) {
        AdaptiveModalBottomSheet(onDismissRequest = { showCollectionMenu = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                androidx.compose.material3.ListItem(
                    headlineContent = { Text(stringResource(R.string.add_to_queue)) },
                    leadingContent = { Icon(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, contentDescription = null) },
                    modifier =
                        Modifier.clickable {
                            songs.forEach { playerConnection?.addToQueue(it) }
                            showCollectionMenu = false
                        },
                )
                androidx.compose.material3.ListItem(
                    headlineContent = { Text(stringResource(R.string.export_playlist)) },
                    leadingContent = { Icon(MetrolistIcons.Outlined.Share, contentDescription = null) },
                    modifier =
                        Modifier.clickable {
                            showCollectionMenu = false
                            exportLauncher.launch(resources.getString(R.string.liked_songs) + ".csv")
                        },
                )
                androidx.compose.material3.ListItem(
                    headlineContent = { Text(stringResource(R.string.action_download)) },
                    leadingContent = { Icon(MetrolistIcons.Outlined.Download, contentDescription = null) },
                    modifier =
                        Modifier.clickable {
                            showCollectionMenu = false
                            requireDownloadNotifications {
                                scope.launch { songDownloadManager.downloadAll(songs) }
                            }
                        },
                )
            }
        }
    }

    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = {
                Text(
                    stringResource(
                        if (currentType ==
                            "downloaded"
                        ) {
                            R.string.stored_remove_all_downloads_title
                        } else {
                            R.string.stored_clear_cache_title
                        },
                    ),
                )
            },
            text = { Text(stringResource(R.string.stored_remove_all_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirmation = false
                        scope.launch {
                            if (currentType == "downloaded") {
                                songDownloadManager.cancelAll()
                                audioCacheManager.clearDownloads()
                            } else {
                                audioCacheManager.clearCache()
                            }
                            selectedSongIds = emptySet()
                        }
                    },
                ) { Text(stringResource(R.string.remove_all)) }
            },
            dismissButton = { TextButton(onClick = { showClearConfirmation = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (showSelectedRemovalConfirmation) {
        AlertDialog(
            onDismissRequest = { showSelectedRemovalConfirmation = false },
            title = {
                Text(pluralStringResource(R.plurals.stored_remove_selected_title, selectedSongIds.size, selectedSongIds.size))
            },
            text = { Text(stringResource(R.string.stored_remove_selected_message)) },
            confirmButton = {
                TextButton(onClick = {
                    val ids = selectedSongIds
                    showSelectedRemovalConfirmation = false
                    scope.launch {
                        ids.forEach { id ->
                            songDownloadManager.cancel(id)
                            if (currentType == "downloaded") audioCacheManager.removeDownload(id) else audioCacheManager.removeCache(id)
                        }
                        selectedSongIds = emptySet()
                    }
                }) { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showSelectedRemovalConfirmation = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private const val MAX_LIKED_PLAYLIST_PAGES = 50

@Composable
private fun StoredCollectionControls(
    query: String,
    onQueryChange: (String) -> Unit,
    sort: StoredCollectionSort,
    onSortChange: (StoredCollectionSort) -> Unit,
    selectedCount: Int,
    allDisplayedSelected: Boolean,
    onSelectAll: () -> Unit,
    onRemoveSelected: () -> Unit,
) {
    var sortExpanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text(stringResource(R.string.stored_search_songs)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                TextButton(onClick = { sortExpanded = true }) {
                    Text(stringResource(R.string.sort_value, stringResource(sort.labelRes)))
                }
                DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    StoredCollectionSort.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(stringResource(mode.labelRes)) },
                            onClick = {
                                onSortChange(mode)
                                sortExpanded = false
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = onSelectAll) {
                Text(stringResource(if (allDisplayedSelected) R.string.deselect_all else R.string.select_all))
            }
            if (selectedCount > 0) {
                TextButton(onClick = onRemoveSelected) {
                    Text(stringResource(R.string.remove_selected_count, selectedCount), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun AutoPlaylistHeader(
    title: String,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 16.dp, bottom = 8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 32.sp),
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onPlayAll,
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            ) {
                Icon(MetrolistIcons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.play), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
                onClick = onShuffle,
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    ),
            ) {
                Icon(MetrolistIcons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.shuffle), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EmptyAutoPlaylistState(type: String) {
    Text(
        text =
            when (type) {
                "liked" -> stringResource(R.string.auto_playlist_no_liked_songs)
                "downloaded" -> stringResource(R.string.auto_playlist_no_downloaded_songs)
                "top50" -> stringResource(R.string.auto_playlist_no_played_songs)
                "uploaded" -> stringResource(R.string.auto_playlist_no_uploaded_songs)
                "podcasts" -> stringResource(R.string.auto_playlist_no_podcasts)
                else -> stringResource(R.string.auto_playlist_no_songs)
            },
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(24.dp),
    )
}

@Composable
private fun AutoPlaylistSongItem(
    song: SongItem,
    shape: RoundedCornerShape,
    isCurrentSong: Boolean,
    isDownloaded: Boolean,
    onClick: () -> Unit,
    selected: Boolean = false,
    onToggleSelection: (() -> Unit)? = null,
    onShowMenu: () -> Unit,
) {
    val artist = song.artists.joinToString(", ") { it.name }
    val selectionLabel =
        stringResource(
            if (selected) R.string.deselect_track_by_artist else R.string.select_track_by_artist,
            song.title,
            artist,
        )
    Surface(
        color =
            when {
                selected -> MaterialTheme.colorScheme.primaryContainer
                isCurrentSong -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
            },
        shape = shape,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 4.dp)
                .then(
                    if (onToggleSelection != null) {
                        Modifier.semantics { this.selected = selected }
                    } else {
                        Modifier
                    },
                ).combinedClickable(
                    onClick = onClick,
                    onLongClickLabel = if (onToggleSelection != null) selectionLabel else stringResource(R.string.more_actions),
                    onLongClick = { onToggleSelection?.invoke() ?: onShowMenu() },
                ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                url = song.thumbnail ?: "",
                contentDescription = null,
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title.ifEmpty { stringResource(R.string.unknown_track) },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isCurrentSong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SongMetadataRow(song, isDownloaded = isDownloaded)
            }
            IconButton(onClick = onShowMenu) {
                Icon(MetrolistIcons.Default.MoreVert, contentDescription = stringResource(R.string.more_actions))
            }
        }
    }
}

private fun connectedSongShape(
    index: Int,
    lastIndex: Int,
): RoundedCornerShape =
    when {
        lastIndex == 0 -> RoundedCornerShape(20.dp)
        index == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 5.dp, bottomEnd = 5.dp)
        index == lastIndex -> RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
        else -> RoundedCornerShape(5.dp)
    }

private fun Context.displayName(uri: Uri): String? =
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
