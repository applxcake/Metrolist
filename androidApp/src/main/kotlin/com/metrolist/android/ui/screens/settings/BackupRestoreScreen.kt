package com.metrolist.android.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.R
import com.metrolist.android.backup.BackupRestoreManager
import com.metrolist.android.playlistimport.readCsv
import com.metrolist.android.spotifyimport.SpotifyImportProgress
import com.metrolist.android.spotifyimport.SpotifyImportProgressHost
import com.metrolist.android.spotifyimport.SpotifyLoginScreen
import com.metrolist.android.spotifyimport.SpotifyPlaylistPickerSheet
import com.metrolist.android.spotifyimport.SpotifyPlaylistPreviewSheet
import com.metrolist.android.spotifyimport.createAndroidSpotifyImportManager
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.spotifyimport.SpotifyImportManager
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import meow.nyx.spotlib.PlaylistMeta
import org.koin.compose.koinInject
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun BackupRestoreScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val database: MusicDatabase = koinInject()
    val applicationScope: CoroutineScope = koinInject()
    val scope = rememberCoroutineScope()
    val manager =
        remember(context, database, applicationScope) {
            BackupRestoreManager(context.applicationContext, database, applicationScope)
        }
    val playlistImportManager =
        remember(database) {
            PlaylistImportManager(database, GlobalYouTubeRepository.instance)
        }
    val spotifyImportManager = remember { createAndroidSpotifyImportManager() }
    val playlists by database.dao().allPlaylists().collectAsState(emptyList())
    val editablePlaylists = playlists.filter { it.isEditable }
    var isBusy by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var showBackupWarning by remember { mutableStateOf(false) }
    var warningSeconds by remember { mutableStateOf(5) }
    var showYouTubeImportDialog by remember { mutableStateOf(false) }
    var youtubePlaylistUrl by remember { mutableStateOf("") }
    var showSpotifyLogin by remember { mutableStateOf(false) }
    var isSpotifyAuthenticating by remember { mutableStateOf(false) }
    var spotifyAuthenticationError by remember { mutableStateOf<String?>(null) }
    var spotifyAuthenticationJob by remember { mutableStateOf<Job?>(null) }
    var spotifyPlaylists by remember { mutableStateOf<List<PlaylistMeta>>(emptyList()) }
    var showSpotifyPlaylistPicker by remember { mutableStateOf(false) }
    var selectedSpotifyPlaylistUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var spotifyPlaylistPreview by remember { mutableStateOf<List<SpotifyImportManager.LoadedPlaylist>?>(null) }
    var previewedSpotifyPlaylistUri by remember { mutableStateOf<String?>(null) }
    var pendingSpotifyBatchImport by remember { mutableStateOf<List<SpotifyImportManager.LoadedPlaylist>?>(null) }
    val spotifyImportProgress = remember { mutableStateOf<SpotifyImportProgress?>(null) }
    var spotifyOperationJob by remember { mutableStateOf<Job?>(null) }
    var spotifyOperationCancelable by remember { mutableStateOf(false) }
    var pendingPlaylistImport by remember { mutableStateOf<PendingPlaylistImport?>(null) }
    var importPlaylistName by remember { mutableStateOf("") }
    var importAsSynced by remember { mutableStateOf(false) }
    var selectedDestinationPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var spotifyLoadFailures by remember { mutableStateOf<List<SpotifyImportManager.PlaylistFailure>?>(null) }

    DisposableEffect(spotifyImportManager) {
        onDispose(spotifyImportManager::close)
    }

    LaunchedEffect(showBackupWarning) {
        if (showBackupWarning) {
            warningSeconds = 5
            while (warningSeconds > 0) {
                delay(1_000.milliseconds)
                warningSeconds--
            }
        }
    }

    val backupSuccess = stringResource(R.string.backup_create_success)
    val backupFailed = stringResource(R.string.backup_create_failed)

    val createBackupLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/zip"),
        ) { uri ->
            if (uri != null) {
                selectedDestinationPlaylist = null
                importAsSynced = false
                scope.launch {
                    isBusy = true
                    val result = manager.backup(uri)
                    isBusy = false
                    Toast.makeText(context, if (result.isSuccess) backupSuccess else backupFailed, Toast.LENGTH_SHORT).show()
                }
            }
        }

    val restoreLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            restoreUri = uri
        }
    val csvImportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    isBusy = true
                    playlistImportManager
                        .readCsv(context.applicationContext, uri)
                        .onSuccess { tracks ->
                            val name =
                                uri.lastPathSegment
                                    ?.substringAfterLast(
                                        '/',
                                    )?.substringBeforeLast('.')
                                    .orEmpty()
                                    .ifBlank { "Imported playlist" }
                            pendingPlaylistImport = PendingPlaylistImport.Csv(name, tracks)
                            importPlaylistName = name
                        }.onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                    isBusy = false
                }
            }
        }

    fun loadSpotifyLibrary() {
        spotifyOperationJob =
            scope.launch {
                isBusy = true
                spotifyOperationCancelable = true
                spotifyImportProgress.value =
                    SpotifyImportProgress(status = resources.getString(R.string.spotify_loading_title))
                try {
                    val loaded = spotifyImportManager.loadPlaylists()
                    check(loaded.isNotEmpty()) { resources.getString(R.string.spotify_import_error_no_playlists) }
                    spotifyPlaylists = loaded
                    selectedSpotifyPlaylistUris = emptySet()
                    showSpotifyPlaylistPicker = true
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Timber.tag("SpotifyImport").e(error, "Opening Spotify playlist picker failed")
                    Toast
                        .makeText(
                            context,
                            resources.getString(R.string.spotify_library_load_failed, error.message.orEmpty()),
                            Toast.LENGTH_LONG,
                        ).show()
                    if (!spotifyImportManager.isAuthenticated) showSpotifyLogin = true
                } finally {
                    spotifyImportProgress.value = null
                    spotifyOperationJob = null
                    spotifyOperationCancelable = false
                    isBusy = false
                }
            }
    }

    fun loadSpotifyPlaylists(playlists: List<PlaylistMeta>) {
        showSpotifyPlaylistPicker = false
        selectedDestinationPlaylist = null
        importAsSynced = false
        spotifyOperationJob =
            scope.launch {
                isBusy = true
                spotifyOperationCancelable = true
                try {
                    val result =
                        spotifyImportManager.loadPlaylistsForImport(
                            playlists,
                            onProgress = { current, total ->
                                spotifyImportProgress.value =
                                    SpotifyImportProgress(
                                        status = resources.getString(R.string.spotify_loading_title),
                                        playlistPosition = current,
                                        playlistCount = total,
                                    )
                            },
                            onError = { playlist, error ->
                                Timber.tag("SpotifyImport").w(error, "Failed to load playlist '%s'", playlist.name)
                            },
                        )
                    spotifyPlaylistPreview = result.playlists
                    previewedSpotifyPlaylistUri = result.playlists.firstOrNull()?.uri
                    if (result.failedCount > 0) {
                        val details = result.failures.joinToString("; ") { "'${it.playlistName}': ${it.reason}" }
                        Timber.tag("SpotifyImport").w("Skipped %d playlists: %s", result.failedCount, details)
                        Toast
                            .makeText(
                                context,
                                resources.getQuantityString(
                                    R.plurals.spotify_playlist_load_skipped,
                                    result.failedCount,
                                    result.failedCount,
                                ),
                                Toast.LENGTH_LONG,
                            ).show()
                        spotifyLoadFailures = result.failures
                    }
                } catch (error: CancellationException) {
                    showSpotifyPlaylistPicker = true
                    throw error
                } catch (error: Exception) {
                    Timber.tag("SpotifyImport").e(error, "Preparing selected Spotify playlists failed")
                    Toast
                        .makeText(
                            context,
                            resources.getString(R.string.spotify_playlist_load_failed, error.message.orEmpty()),
                            Toast.LENGTH_LONG,
                        ).show()
                    if (spotifyImportManager.isAuthenticated) {
                        showSpotifyPlaylistPicker = true
                    } else {
                        showSpotifyLogin = true
                    }
                } finally {
                    spotifyImportProgress.value = null
                    spotifyOperationJob = null
                    spotifyOperationCancelable = false
                    isBusy = false
                }
            }
    }

    fun importSpotifyPlaylists(
        playlistsToImport: List<SpotifyImportManager.LoadedPlaylist>,
        asSynced: Boolean,
    ) {
        spotifyOperationJob =
            scope.launch {
                isBusy = true
                var importedPlaylists = 0
                var importedTracks = 0
                var failedPlaylists = 0
                try {
                    playlistsToImport.forEachIndexed { index, playlist ->
                        try {
                            spotifyOperationCancelable = true
                            val tracks = playlist.tracks.map { PlaylistImportManager.CsvTrack(it.title, it.artist, null) }
                            spotifyImportProgress.value =
                                SpotifyImportProgress(
                                    status = resources.getString(R.string.spotify_matching_title),
                                    playlistPosition = index + 1,
                                    playlistCount = playlistsToImport.size,
                                    trackPosition = 0,
                                    trackCount = tracks.size,
                                )
                            val songs =
                                playlistImportManager.resolveCsvTracks(tracks) { resolved, total ->
                                    spotifyImportProgress.value =
                                        SpotifyImportProgress(
                                            status = resources.getString(R.string.spotify_matching_title),
                                            playlistPosition = index + 1,
                                            playlistCount = playlistsToImport.size,
                                            trackPosition = resolved,
                                            trackCount = total,
                                        )
                                }
                            check(songs.isNotEmpty()) { resources.getString(R.string.playlist_import_no_matches) }
                            val destination =
                                if (asSynced) {
                                    PlaylistImportManager.Destination.NewSynced
                                } else {
                                    PlaylistImportManager.Destination.NewLocal
                                }
                            spotifyOperationCancelable = false
                            spotifyImportProgress.value =
                                SpotifyImportProgress(
                                    status = resources.getString(R.string.spotify_import_importing_songs),
                                    playlistPosition = index + 1,
                                    playlistCount = playlistsToImport.size,
                                    trackPosition = 0,
                                    trackCount = songs.size,
                                )
                            val progressJob = currentCoroutineContext()[Job]
                            withContext(NonCancellable) {
                                val importResult =
                                    playlistImportManager
                                        .import(playlist.name, songs, destination) { imported, total ->
                                            if (progressJob?.isActive != false) {
                                                spotifyImportProgress.value =
                                                    SpotifyImportProgress(
                                                        status = resources.getString(R.string.spotify_import_importing_songs),
                                                        playlistPosition = index + 1,
                                                        playlistCount = playlistsToImport.size,
                                                        trackPosition = imported,
                                                        trackCount = total,
                                                    )
                                            }
                                        }.getOrThrow()
                                importedPlaylists++
                                importedTracks += importResult.importedSongCount
                            }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            failedPlaylists++
                            Timber.tag("SpotifyImport").e(
                                error,
                                "Importing Spotify playlist failed position=%d/%d",
                                index + 1,
                                playlistsToImport.size,
                            )
                        }
                    }
                    val importedTrackCount =
                        resources.getQuantityString(
                            R.plurals.spotify_playlist_track_count,
                            importedTracks,
                            importedTracks,
                        )
                    val message =
                        when {
                            importedPlaylists == 0 -> {
                                resources.getString(R.string.spotify_batch_import_failed)
                            }

                            failedPlaylists == 0 -> {
                                resources.getString(
                                    R.string.spotify_batch_import_success,
                                    importedPlaylists,
                                    importedTrackCount,
                                )
                            }

                            else -> {
                                resources.getString(
                                    R.string.spotify_batch_import_partial,
                                    importedPlaylists,
                                    playlistsToImport.size,
                                    importedTrackCount,
                                    failedPlaylists,
                                )
                            }
                        }
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                } catch (error: CancellationException) {
                    Toast
                        .makeText(
                            context,
                            resources.getString(
                                R.string.spotify_import_canceled,
                                importedPlaylists,
                                playlistsToImport.size,
                            ),
                            Toast.LENGTH_LONG,
                        ).show()
                    throw error
                } finally {
                    spotifyImportProgress.value = null
                    spotifyOperationJob = null
                    spotifyOperationCancelable = false
                    isBusy = false
                }
            }
    }

    if (showSpotifyLogin) {
        SpotifyLoginScreen(
            isAuthenticating = isSpotifyAuthenticating,
            authenticationError = spotifyAuthenticationError,
            onClearAuthenticationError = { spotifyAuthenticationError = null },
            onSessionCookie = { cookie ->
                if (!isSpotifyAuthenticating) {
                    isSpotifyAuthenticating = true
                    spotifyAuthenticationError = null
                    val authenticationJob =
                        scope.launch(start = CoroutineStart.LAZY) {
                            try {
                                spotifyImportManager.authenticate(cookie)
                                val loaded = spotifyImportManager.loadPlaylists()
                                check(loaded.isNotEmpty()) { resources.getString(R.string.spotify_import_error_no_playlists) }
                                currentCoroutineContext().ensureActive()
                                spotifyPlaylists = loaded
                                selectedSpotifyPlaylistUris = emptySet()
                                showSpotifyPlaylistPicker = true
                                showSpotifyLogin = false
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                Timber.tag("SpotifyImport").e(error, "Spotify login flow failed")
                                spotifyAuthenticationError =
                                    resources.getString(R.string.spotify_login_failed, error.message.orEmpty())
                            } finally {
                                if (spotifyAuthenticationJob === currentCoroutineContext()[Job]) {
                                    spotifyAuthenticationJob = null
                                    isSpotifyAuthenticating = false
                                }
                            }
                        }
                    spotifyAuthenticationJob = authenticationJob
                    authenticationJob.start()
                }
            },
            onNavigateBack = {
                spotifyAuthenticationJob?.cancel()
                spotifyAuthenticationJob = null
                isSpotifyAuthenticating = false
                spotifyAuthenticationError = null
                showSpotifyLogin = false
            },
        )
        return
    }

    spotifyLoadFailures?.let { failures ->
        AlertDialog(
            onDismissRequest = { spotifyLoadFailures = null },
            title = { Text(stringResource(R.string.spotify_import_alert_title)) },
            text = {
                val summary =
                    resources.getQuantityString(
                        R.plurals.spotify_playlist_load_skipped,
                        failures.size,
                        failures.size,
                    )
                val details = failures.joinToString("\n") { "• ${it.playlistName}: ${it.reason}" }
                Text("$summary\n\n$details")
            },
            confirmButton = {
                TextButton(onClick = { spotifyLoadFailures = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }

    if (showBackupWarning) {
        AlertDialog(
            onDismissRequest = { showBackupWarning = false },
            title = { Text(stringResource(R.string.backup_sensitive_title)) },
            text = {
                Text(
                    stringResource(R.string.backup_sensitive_message),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = warningSeconds == 0,
                    onClick = {
                        showBackupWarning = false
                        runCatching { createBackupLauncher.launch("metrolist-backup.zip") }
                    },
                ) {
                    Text(
                        if (warningSeconds ==
                            0
                        ) {
                            stringResource(R.string.action_backup)
                        } else {
                            "${stringResource(R.string.action_backup)} ($warningSeconds)"
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupWarning = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text(stringResource(R.string.restore_confirm_title)) },
            text = { Text(stringResource(R.string.restore_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        restoreUri = null
                        scope.launch {
                            isBusy = true
                            isRestoring = true
                            val result = manager.restore(uri)
                            isBusy = false
                            isRestoring = false
                            result.exceptionOrNull()?.let { error ->
                                restoreError = error.restoreMessage(context)
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = { restoreUri = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    restoreError?.let { message ->
        AlertDialog(
            onDismissRequest = { restoreError = null },
            title = { Text(stringResource(R.string.restore_failed)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { restoreError = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }

    if (showYouTubeImportDialog) {
        AlertDialog(
            onDismissRequest = { showYouTubeImportDialog = false },
            title = { Text(stringResource(R.string.import_youtube_playlist)) },
            text = {
                OutlinedTextField(
                    value = youtubePlaylistUrl,
                    onValueChange = { youtubePlaylistUrl = it },
                    label = { Text(stringResource(R.string.playlist_url)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = youtubePlaylistUrl.isNotBlank(),
                    onClick = {
                        showYouTubeImportDialog = false
                        selectedDestinationPlaylist = null
                        importAsSynced = false
                        scope.launch {
                            isBusy = true
                            playlistImportManager
                                .loadYouTubePlaylist(youtubePlaylistUrl)
                                .onSuccess { (title, songs) ->
                                    pendingPlaylistImport = PendingPlaylistImport.YouTube(title, songs)
                                    importPlaylistName = title
                                }.onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                            isBusy = false
                        }
                    },
                ) { Text(stringResource(R.string.load_playlist)) }
            },
            dismissButton = {
                TextButton(onClick = { showYouTubeImportDialog = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    if (showSpotifyPlaylistPicker) {
        SpotifyPlaylistPickerSheet(
            playlists = spotifyPlaylists,
            selectedUris = selectedSpotifyPlaylistUris,
            onSelectionChange = { selectedSpotifyPlaylistUris = it },
            onReview = {
                loadSpotifyPlaylists(
                    spotifyPlaylists.filter { it.uri in selectedSpotifyPlaylistUris },
                )
            },
            onDismiss = {
                showSpotifyPlaylistPicker = false
                selectedSpotifyPlaylistUris = emptySet()
            },
        )
    }

    spotifyPlaylistPreview?.let { playlistsToPreview ->
        SpotifyPlaylistPreviewSheet(
            playlists = playlistsToPreview,
            selectedPlaylistUri = previewedSpotifyPlaylistUri,
            onPlaylistSelected = { previewedSpotifyPlaylistUri = it },
            onBack = {
                spotifyPlaylistPreview = null
                showSpotifyPlaylistPicker = true
            },
            onContinue = {
                spotifyPlaylistPreview = null
                if (playlistsToPreview.size == 1) {
                    val playlist = playlistsToPreview.single()
                    pendingPlaylistImport =
                        PendingPlaylistImport.Spotify(
                            playlist.name,
                            playlist.tracks.map { PlaylistImportManager.CsvTrack(it.title, it.artist, null) },
                        )
                    importPlaylistName = playlist.name
                } else {
                    pendingSpotifyBatchImport = playlistsToPreview
                }
            },
        )
    }

    pendingSpotifyBatchImport?.let { playlistsToImport ->
        AlertDialog(
            onDismissRequest = { pendingSpotifyBatchImport = null },
            title = { Text(stringResource(R.string.spotify_import_multiple_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.spotify_import_multiple_description))
                    Text(
                        resources.getString(
                            R.string.spotify_preview_summary,
                            resources.getQuantityString(
                                R.plurals.spotify_playlist_count,
                                playlistsToImport.size,
                                playlistsToImport.size,
                            ),
                            playlistsToImport.sumOf { it.tracks.size }.let { trackCount ->
                                resources.getQuantityString(
                                    R.plurals.spotify_playlist_track_count,
                                    trackCount,
                                    trackCount,
                                )
                            },
                        ),
                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !importAsSynced,
                            onClick = { importAsSynced = false },
                            label = { Text(stringResource(R.string.local_playlist)) },
                        )
                        FilterChip(
                            selected = importAsSynced,
                            onClick = { importAsSynced = true },
                            label = { Text(stringResource(R.string.youtube_music)) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val asSynced = importAsSynced
                        pendingSpotifyBatchImport = null
                        importSpotifyPlaylists(playlistsToImport, asSynced)
                    },
                ) {
                    Text(stringResource(R.string.spotify_import_multiple_title))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSpotifyBatchImport = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    pendingPlaylistImport?.let { pending ->
        AlertDialog(
            onDismissRequest = {
                pendingPlaylistImport = null
                selectedDestinationPlaylist = null
            },
            title = { Text(stringResource(R.string.import_playlist)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = importPlaylistName,
                        onValueChange = { importPlaylistName = it },
                        label = { Text(stringResource(R.string.playlist_name)) },
                        enabled = selectedDestinationPlaylist == null,
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedDestinationPlaylist == null && !importAsSynced,
                            onClick = {
                                selectedDestinationPlaylist = null
                                importAsSynced = false
                            },
                            label = { Text(stringResource(R.string.local_playlist)) },
                        )
                        FilterChip(
                            selected = selectedDestinationPlaylist == null && importAsSynced,
                            onClick = {
                                selectedDestinationPlaylist = null
                                importAsSynced = true
                            },
                            label = { Text(stringResource(R.string.youtube_music)) },
                        )
                    }
                    if (
                        (pending is PendingPlaylistImport.YouTube || pending is PendingPlaylistImport.Spotify) &&
                        editablePlaylists.isNotEmpty()
                    ) {
                        Text(stringResource(R.string.or_choose_existing_playlist))
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
                            items(editablePlaylists, key = PlaylistEntity::id) { playlist ->
                                val selected = selectedDestinationPlaylist?.id == playlist.id
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .selectable(
                                                selected = selected,
                                                role = Role.RadioButton,
                                                onClick = { selectedDestinationPlaylist = playlist },
                                            ).padding(vertical = 4.dp),
                                ) {
                                    RadioButton(selected = selected, onClick = null)
                                    Text(playlist.name)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedDestinationPlaylist != null || importPlaylistName.isNotBlank(),
                    onClick = {
                        val chosenDestinationPlaylist = selectedDestinationPlaylist
                        pendingPlaylistImport = null
                        spotifyOperationJob =
                            scope.launch {
                                isBusy = true
                                var restoreDestinationForRetry = false
                                try {
                                    val songs =
                                        when (pending) {
                                            is PendingPlaylistImport.Csv -> {
                                                playlistImportManager.resolveCsvTracks(pending.tracks)
                                            }

                                            is PendingPlaylistImport.Spotify -> {
                                                spotifyOperationCancelable = true
                                                spotifyImportProgress.value =
                                                    SpotifyImportProgress(
                                                        status = resources.getString(R.string.spotify_matching_title),
                                                        playlistPosition = 1,
                                                        playlistCount = 1,
                                                        trackPosition = 0,
                                                        trackCount = pending.tracks.size,
                                                    )
                                                playlistImportManager.resolveCsvTracks(pending.tracks) { resolved, total ->
                                                    spotifyImportProgress.value =
                                                        SpotifyImportProgress(
                                                            status = resources.getString(R.string.spotify_matching_title),
                                                            playlistPosition = 1,
                                                            playlistCount = 1,
                                                            trackPosition = resolved,
                                                            trackCount = total,
                                                        )
                                                    if (resolved == total || resolved % 25 == 0) {
                                                        Timber.tag("SpotifyImport").d(
                                                            "Resolved Spotify tracks=%d/%d",
                                                            resolved,
                                                            total,
                                                        )
                                                    }
                                                }
                                            }

                                            is PendingPlaylistImport.YouTube -> {
                                                pending.songs
                                            }
                                        }
                                    check(songs.isNotEmpty()) { resources.getString(R.string.playlist_import_no_matches) }
                                    val destination =
                                        chosenDestinationPlaylist?.let(PlaylistImportManager.Destination::EXISTING)
                                            ?: if (importAsSynced) {
                                                PlaylistImportManager.Destination.NewSynced
                                            } else {
                                                PlaylistImportManager.Destination.NewLocal
                                            }
                                    val importResult =
                                        if (pending is PendingPlaylistImport.Spotify) {
                                            spotifyOperationCancelable = false
                                            spotifyImportProgress.value =
                                                SpotifyImportProgress(
                                                    status = resources.getString(R.string.spotify_import_importing_songs),
                                                    playlistPosition = 1,
                                                    playlistCount = 1,
                                                    trackPosition = 0,
                                                    trackCount = songs.size,
                                                )
                                            val progressJob = currentCoroutineContext()[Job]
                                            withContext(NonCancellable) {
                                                playlistImportManager
                                                    .import(importPlaylistName, songs, destination) { imported, total ->
                                                        if (progressJob?.isActive != false) {
                                                            spotifyImportProgress.value =
                                                                SpotifyImportProgress(
                                                                    status = resources.getString(R.string.spotify_import_importing_songs),
                                                                    playlistPosition = 1,
                                                                    playlistCount = 1,
                                                                    trackPosition = imported,
                                                                    trackCount = total,
                                                                )
                                                        }
                                                    }.getOrThrow()
                                            }
                                        } else {
                                            playlistImportManager.import(importPlaylistName, songs, destination).getOrThrow()
                                        }
                                    val message =
                                        if (importResult.importedSongCount == 0) {
                                            resources.getString(R.string.playlist_import_no_new_songs)
                                        } else {
                                            resources.getQuantityString(
                                                R.plurals.playlist_import_success,
                                                importResult.importedSongCount,
                                                importResult.importedSongCount,
                                            )
                                        }
                                    Toast
                                        .makeText(
                                            context,
                                            message,
                                            Toast.LENGTH_LONG,
                                        ).show()
                                } catch (error: CancellationException) {
                                    if (pending is PendingPlaylistImport.Spotify) {
                                        pendingPlaylistImport = pending
                                        restoreDestinationForRetry = true
                                        Toast
                                            .makeText(
                                                context,
                                                resources.getString(R.string.spotify_import_cancelled),
                                                Toast.LENGTH_LONG,
                                            ).show()
                                    }
                                    throw error
                                } catch (error: Exception) {
                                    Timber.tag("PlaylistImport").e(error, "Resolving or importing playlist failed")
                                    Toast.makeText(context, error.message, Toast.LENGTH_LONG).show()
                                } finally {
                                    selectedDestinationPlaylist =
                                        if (restoreDestinationForRetry) chosenDestinationPlaylist else null
                                    spotifyImportProgress.value = null
                                    spotifyOperationJob = null
                                    spotifyOperationCancelable = false
                                    isBusy = false
                                }
                            }
                    },
                ) { Text(stringResource(R.string.import_playlist)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingPlaylistImport = null
                        selectedDestinationPlaylist = null
                    },
                ) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    if (isRestoring) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        ) {
            Surface(shape = androidx.compose.material3.MaterialTheme.shapes.extraLarge) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    ContainedLoadingIndicator()
                    Text(
                        stringResource(R.string.restore_in_progress),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    SpotifyImportProgressHost(
        progress = spotifyImportProgress,
        canCancel = spotifyOperationCancelable,
        onCancel = { spotifyOperationJob?.cancel() },
    )

    SettingsSubScreen(
        title = stringResource(R.string.backup_restore_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.backup_restore_title),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(R.string.action_backup),
                        description =
                            if (isBusy) {
                                stringResource(
                                    R.string.backup_restore_busy,
                                )
                            } else {
                                stringResource(R.string.backup_restore_export_desc)
                            },
                        enabled = !isBusy,
                        onClick = { showBackupWarning = true },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.action_restore),
                        description =
                            if (isBusy) {
                                stringResource(
                                    R.string.backup_restore_busy,
                                )
                            } else {
                                stringResource(R.string.backup_restore_import_desc)
                            },
                        enabled = !isBusy,
                        onClick = { runCatching { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) } },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_csv_playlist),
                        description = stringResource(R.string.import_csv_playlist_description),
                        enabled = !isBusy,
                        onClick = { csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain")) },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_youtube_playlist),
                        description = stringResource(R.string.import_youtube_playlist_description),
                        enabled = !isBusy,
                        onClick = { showYouTubeImportDialog = true },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.spotify_import_multiple_title),
                        description = stringResource(R.string.import_spotify_playlist_description),
                        enabled = !isBusy,
                        onClick = {
                            if (spotifyImportManager.isAuthenticated) {
                                loadSpotifyLibrary()
                            } else {
                                spotifyAuthenticationError = null
                                showSpotifyLogin = true
                            }
                        },
                    ),
                ),
        )
    }
}

private fun Throwable.restoreMessage(context: android.content.Context): String =
    when (this) {
        is BackupRestoreManager.IncompatibleBackupException -> {
            context.getString(
                R.string.restore_database_incompatible,
                backupVersion,
                currentVersion,
            )
        }

        is BackupRestoreManager.RestoreFailedException -> {
            context.getString(
                R.string.restore_failed_detail,
                context.getString(stage.descriptionResource),
                cause?.message?.takeIf(String::isNotBlank) ?: context.getString(R.string.restore_error_unknown),
            )
        }

        else -> {
            context.getString(
                R.string.restore_failed_detail,
                context.getString(R.string.restore_stage_reading_backup),
                message?.takeIf(String::isNotBlank) ?: context.getString(R.string.restore_error_unknown),
            )
        }
    }

private val BackupRestoreManager.RestoreStage.descriptionResource: Int
    get() =
        when (this) {
            BackupRestoreManager.RestoreStage.READING_BACKUP -> R.string.restore_stage_reading_backup
            BackupRestoreManager.RestoreStage.READING_SETTINGS -> R.string.restore_stage_reading_settings
            BackupRestoreManager.RestoreStage.VALIDATING_DATABASE -> R.string.restore_stage_validating_database
            BackupRestoreManager.RestoreStage.CONVERTING_DATABASE -> R.string.restore_stage_converting_database
            BackupRestoreManager.RestoreStage.STOPPING_APP -> R.string.restore_stage_stopping_app
            BackupRestoreManager.RestoreStage.INSTALLING_DATABASE -> R.string.restore_stage_installing_database
            BackupRestoreManager.RestoreStage.VERIFYING_DATABASE -> R.string.restore_stage_verifying_database
            BackupRestoreManager.RestoreStage.APPLYING_SETTINGS -> R.string.restore_stage_applying_settings
            BackupRestoreManager.RestoreStage.RESTARTING_APP -> R.string.restore_stage_restarting_app
        }

private sealed interface PendingPlaylistImport {
    val suggestedName: String

    data class Csv(
        override val suggestedName: String,
        val tracks: List<PlaylistImportManager.CsvTrack>,
    ) : PendingPlaylistImport

    data class YouTube(
        override val suggestedName: String,
        val songs: List<SongItem>,
    ) : PendingPlaylistImport

    data class Spotify(
        override val suggestedName: String,
        val tracks: List<PlaylistImportManager.CsvTrack>,
    ) : PendingPlaylistImport
}
