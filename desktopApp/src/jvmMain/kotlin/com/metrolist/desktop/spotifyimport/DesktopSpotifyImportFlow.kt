package com.metrolist.desktop.spotifyimport

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.metrolist.desktop.state.HomeState
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.spotifyimport.SpotifyImportManager
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import meow.nyx.spotlib.LogLevel
import meow.nyx.spotlib.PlaylistMeta
import meow.nyx.spotlib.SpotifyClient
import meow.nyx.spotlib.SpotifyConfig

@Composable
internal fun DesktopSpotifyImportFlow(
    database: MusicDatabase,
    onDismissRequest: () -> Unit,
    onStatus: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val spotifyManager =
        remember {
            SpotifyImportManager {
                SpotifyClient.create(SpotifyConfig(engine = CIO.create(), logLevel = LogLevel.NONE))
            }
        }
    val playlistManager =
        remember(database) { PlaylistImportManager(database, com.metrolist.shared.state.GlobalYouTubeRepository.instance) }
    val playlists by database.dao().allPlaylists().collectAsState(emptyList())
    val editableSyncedPlaylists =
        playlists.filter { playlist ->
            playlist.isEditable && !playlist.isLocal && !playlist.browseId.isNullOrBlank()
        }
    var stage by remember { mutableStateOf(SpotifyImportStage.LOGIN) }
    var spotifyPlaylists by remember { mutableStateOf<List<PlaylistMeta>>(emptyList()) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var previewPlaylists by remember { mutableStateOf<List<SpotifyImportManager.LoadedPlaylist>>(emptyList()) }
    var previewedUri by remember { mutableStateOf("") }
    var destinationName by remember { mutableStateOf("") }
    var destinationPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var progress by remember { mutableStateOf<DesktopSpotifyProgress?>(null) }
    var operationJob by remember { mutableStateOf<Job?>(null) }
    var operationCancelable by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(spotifyManager) {
        onDispose {
            operationJob?.cancel()
            spotifyManager.close()
        }
    }

    fun authenticate(cookie: String) {
        operationJob =
            scope.launch {
                stage = SpotifyImportStage.PROGRESS
                operationCancelable = true
                progress = DesktopSpotifyProgress("Loading your Spotify library")
                try {
                    spotifyManager.authenticate(cookie)
                    spotifyPlaylists = spotifyManager.loadPlaylists()
                    check(spotifyPlaylists.isNotEmpty()) { "No Spotify playlists were found." }
                    selectedUris = emptySet()
                    stage = SpotifyImportStage.PICKER
                } catch (_: CancellationException) {
                    stage = SpotifyImportStage.LOGIN
                } catch (error: Exception) {
                    stage = SpotifyImportStage.LOGIN
                    errorMessage = error.message ?: "Spotify sign-in failed."
                } finally {
                    progress = null
                    operationCancelable = false
                    operationJob = null
                }
            }
    }

    fun loadSelectedPlaylists() {
        val selected = selectedUris.mapNotNull { uri -> spotifyPlaylists.firstOrNull { it.uri == uri } }
        if (selected.isEmpty()) return
        operationJob =
            scope.launch {
                stage = SpotifyImportStage.PROGRESS
                operationCancelable = true
                progress = DesktopSpotifyProgress("Loading Spotify playlists", 0, selected.size)
                try {
                    val result =
                        spotifyManager.loadPlaylistsForImport(selected) { current, total ->
                            progress = DesktopSpotifyProgress("Loading Spotify playlists", current, total)
                        }
                    previewPlaylists = result.playlists
                    previewedUri = result.playlists.first().uri
                    if (result.failedCount > 0) {
                        onStatus(
                            "Skipped ${result.failedCount} Spotify ${if (result.failedCount == 1) "playlist" else "playlists"} that had no importable songs.",
                        )
                    }
                    stage = SpotifyImportStage.PREVIEW
                } catch (_: CancellationException) {
                    stage = SpotifyImportStage.PICKER
                } catch (error: Exception) {
                    stage = if (spotifyManager.isAuthenticated) SpotifyImportStage.PICKER else SpotifyImportStage.LOGIN
                    errorMessage = error.message ?: "Could not load the selected Spotify playlists."
                } finally {
                    progress = null
                    operationCancelable = false
                    operationJob = null
                }
            }
    }

    fun importBatch() {
        val sourcePlaylists = previewPlaylists
        operationJob =
            scope.launch {
                stage = SpotifyImportStage.PROGRESS
                var importedPlaylists = 0
                var importedSongs = 0
                var failedPlaylists = 0
                try {
                    sourcePlaylists.forEachIndexed { index, playlist ->
                        try {
                            operationCancelable = true
                            progress =
                                DesktopSpotifyProgress(
                                    status = "Matching Spotify songs",
                                    playlistPosition = index + 1,
                                    playlistCount = sourcePlaylists.size,
                                    songPosition = 0,
                                    songCount = playlist.tracks.size,
                                )
                            val tracks = playlist.tracks.map { PlaylistImportManager.CsvTrack(it.title, it.artist, null) }
                            val songs =
                                playlistManager.resolveCsvTracks(tracks) { resolved, total ->
                                    progress =
                                        DesktopSpotifyProgress(
                                            "Matching Spotify songs",
                                            index + 1,
                                            sourcePlaylists.size,
                                            resolved,
                                            total,
                                        )
                                }
                            check(songs.isNotEmpty()) { "No songs from this playlist could be matched." }

                            operationCancelable = false
                            progress =
                                DesktopSpotifyProgress(
                                    "Importing songs",
                                    index + 1,
                                    sourcePlaylists.size,
                                    0,
                                    songs.size,
                                )
                            val parentJob = currentCoroutineContext()[Job]
                            val result =
                                withContext(NonCancellable) {
                                    playlistManager
                                        .import(
                                            playlist.name,
                                            songs,
                                            PlaylistImportManager.Destination.NEW_SYNCED,
                                        ) { imported, total ->
                                            if (parentJob?.isActive != false) {
                                                progress =
                                                    DesktopSpotifyProgress(
                                                        "Importing songs",
                                                        index + 1,
                                                        sourcePlaylists.size,
                                                        imported,
                                                        total,
                                                    )
                                            }
                                        }.getOrThrow()
                                }
                            importedPlaylists++
                            importedSongs += result.importedSongCount
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            failedPlaylists++
                        }
                    }
                    if (importedPlaylists > 0) HomeState.fetchLibraryData(force = true)
                    onStatus(
                        when {
                            importedPlaylists == sourcePlaylists.size -> {
                                "Imported $importedPlaylists Spotify playlists with $importedSongs ${if (importedSongs == 1) "song" else "songs"}."
                            }

                            importedPlaylists > 0 -> {
                                "Imported $importedPlaylists of ${sourcePlaylists.size} playlists with $importedSongs songs. $failedPlaylists failed."
                            }

                            else -> {
                                "Could not import any of the selected Spotify playlists."
                            }
                        },
                    )
                    onDismissRequest()
                } catch (_: CancellationException) {
                    if (importedPlaylists > 0) {
                        HomeState.fetchLibraryData(force = true)
                        onStatus("Spotify import canceled after $importedPlaylists of ${sourcePlaylists.size} playlists.")
                        onDismissRequest()
                    } else {
                        stage = SpotifyImportStage.PREVIEW
                    }
                } finally {
                    progress = null
                    operationCancelable = false
                    operationJob = null
                }
            }
    }

    fun importSingle() {
        val source = previewPlaylists.singleOrNull() ?: return
        val selectedDestination = destinationPlaylist
        val name = destinationName
        operationJob =
            scope.launch {
                stage = SpotifyImportStage.PROGRESS
                operationCancelable = true
                progress = DesktopSpotifyProgress("Matching Spotify songs", songPosition = 0, songCount = source.tracks.size)
                try {
                    val tracks = source.tracks.map { PlaylistImportManager.CsvTrack(it.title, it.artist, null) }
                    val songs =
                        playlistManager.resolveCsvTracks(tracks) { resolved, total ->
                            progress = DesktopSpotifyProgress("Matching Spotify songs", songPosition = resolved, songCount = total)
                        }
                    check(songs.isNotEmpty()) { "No songs from this playlist could be matched." }
                    val destination =
                        selectedDestination?.let(PlaylistImportManager.Destination::EXISTING)
                            ?: PlaylistImportManager.Destination.NEW_SYNCED
                    operationCancelable = false
                    progress = DesktopSpotifyProgress("Importing songs", songPosition = 0, songCount = songs.size)
                    val parentJob = currentCoroutineContext()[Job]
                    val result =
                        withContext(NonCancellable) {
                            playlistManager
                                .import(name, songs, destination) { imported, total ->
                                    if (parentJob?.isActive != false) {
                                        progress = DesktopSpotifyProgress("Importing songs", songPosition = imported, songCount = total)
                                    }
                                }.getOrThrow()
                        }
                    HomeState.fetchLibraryData(force = true)
                    onStatus(
                        if (result.importedSongCount == 0) {
                            "All matched songs were already in the destination playlist."
                        } else {
                            "Imported ${result.importedSongCount} ${if (result.importedSongCount == 1) "song" else "songs"}."
                        },
                    )
                    onDismissRequest()
                } catch (_: CancellationException) {
                    stage = SpotifyImportStage.DESTINATION
                } catch (error: Exception) {
                    stage = SpotifyImportStage.DESTINATION
                    errorMessage = error.message ?: "Spotify playlist import failed."
                } finally {
                    progress = null
                    operationCancelable = false
                    operationJob = null
                }
            }
    }

    when (stage) {
        SpotifyImportStage.LOGIN -> {
            SpotifyLoginDialog(
                onDismissRequest = onDismissRequest,
                onSessionCookie = ::authenticate,
            )
        }

        SpotifyImportStage.PICKER -> {
            SpotifyPlaylistPickerDialog(
                playlists = spotifyPlaylists,
                selectedUris = selectedUris,
                onSelectionChange = { selectedUris = it },
                onReview = ::loadSelectedPlaylists,
                onDismissRequest = onDismissRequest,
            )
        }

        SpotifyImportStage.PREVIEW -> {
            SpotifyPlaylistPreviewDialog(
                playlists = previewPlaylists,
                selectedUri = previewedUri,
                onPlaylistSelected = { previewedUri = it },
                onBack = { stage = SpotifyImportStage.PICKER },
                onContinue = {
                    if (previewPlaylists.size == 1) {
                        destinationName = previewPlaylists.single().name
                        destinationPlaylist = null
                        stage = SpotifyImportStage.DESTINATION
                    } else {
                        importBatch()
                    }
                },
                onDismissRequest = onDismissRequest,
            )
        }

        SpotifyImportStage.DESTINATION -> {
            SpotifyDestinationDialog(
                playlistName = destinationName,
                existingPlaylists = editableSyncedPlaylists,
                selectedPlaylist = destinationPlaylist,
                onNameChange = { destinationName = it },
                onPlaylistSelected = { destinationPlaylist = it },
                onImport = ::importSingle,
                onBack = { stage = SpotifyImportStage.PREVIEW },
                onDismissRequest = onDismissRequest,
            )
        }

        SpotifyImportStage.PROGRESS -> {
            progress?.let {
                SpotifyProgressDialog(
                    progress = it,
                    canCancel = operationCancelable,
                    onCancel = { operationJob?.cancel() },
                )
            }
        }
    }

    errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = { Text("Spotify import") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { errorMessage = null }) { Text("OK") } },
        )
    }
}

private enum class SpotifyImportStage {
    LOGIN,
    PICKER,
    PREVIEW,
    DESTINATION,
    PROGRESS,
}
