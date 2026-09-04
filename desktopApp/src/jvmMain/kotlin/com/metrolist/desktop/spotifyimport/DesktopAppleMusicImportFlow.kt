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
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.apple_music_login_failed
import com.metrolist.shared.generated.resources.import_error_empty_playlist
import com.metrolist.shared.generated.resources.import_error_load_failed
import com.metrolist.shared.generated.resources.import_notification_matching
import com.metrolist.shared.generated.resources.import_provider_apple_music
import com.metrolist.shared.generated.resources.import_status_fetching_metadata
import com.metrolist.shared.generated.resources.import_status_fetching_tracks
import com.metrolist.shared.generated.resources.import_status_saving_tracks
import com.metrolist.shared.generated.resources.ok
import com.metrolist.shared.generated.resources.spotify_import_alert_title
import com.metrolist.shared.generated.resources.spotify_import_all_already_in_destination
import com.metrolist.shared.generated.resources.spotify_import_canceled
import com.metrolist.shared.generated.resources.spotify_import_error_import_failed
import com.metrolist.shared.generated.resources.spotify_import_error_no_matched_songs
import com.metrolist.shared.generated.resources.spotify_import_error_no_playlists
import com.metrolist.shared.generated.resources.spotify_import_imported_all
import com.metrolist.shared.generated.resources.spotify_import_imported_none
import com.metrolist.shared.generated.resources.spotify_import_imported_partial
import com.metrolist.shared.generated.resources.spotify_import_imported_songs
import com.metrolist.shared.generated.resources.spotify_imported_song
import com.metrolist.shared.playlistimport.AppleMusicPlaylistImporter
import com.metrolist.shared.playlistimport.ImportProgressState
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.playlistimport.PlaylistImportStatusManager
import com.metrolist.shared.spotifyimport.SpotifyImportManager
import com.metrolist.shared.spotifyimport.SpotifyImportOperationGate
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import meow.nyx.spotlib.PlaylistMeta
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import java.util.Locale
import java.util.logging.Logger

@Composable
internal fun DesktopAppleMusicImportFlow(
    database: MusicDatabase,
    onDismissRequest: () -> Unit,
    onStatus: (String) -> Unit,
) {
    fun formatResource(
        template: String,
        vararg values: Any,
    ) = String.format(Locale.getDefault(), template, *values)

    val fetchingMetadata = stringResource(Res.string.import_status_fetching_metadata)
    val noPlaylists = stringResource(Res.string.import_error_empty_playlist)
    val signInFailed = stringResource(Res.string.apple_music_login_failed)
    val noMatchedSongs = stringResource(Res.string.spotify_import_error_no_matched_songs)
    val importFailed = stringResource(Res.string.spotify_import_error_import_failed)
    val importedAll = stringResource(Res.string.spotify_import_imported_all)
    val importedPartial = stringResource(Res.string.spotify_import_imported_partial)
    val importedNone = stringResource(Res.string.spotify_import_imported_none)
    val canceled = stringResource(Res.string.spotify_import_canceled)
    val allAlreadyInDestination = stringResource(Res.string.spotify_import_all_already_in_destination)
    val importedSongsFormat = stringResource(Res.string.spotify_import_imported_songs)
    val importedSongFormat = stringResource(Res.string.spotify_imported_song)

    val scope = rememberCoroutineScope()
    val logger = remember { Logger.getLogger("AppleMusicImport") }
    val playlistManager = remember(database) { PlaylistImportManager(database, GlobalYouTubeRepository.instance) }

    val playlists by database.dao().allPlaylists().collectAsState(emptyList())
    val editableSyncedPlaylists =
        playlists.filter { playlist ->
            playlist.isEditable && !playlist.isLocal && !playlist.browseId.isNullOrBlank()
        }

    var stage by remember { mutableStateOf(AppleMusicImportStage.LOGIN) }
    var userToken by remember { mutableStateOf<String?>(null) }
    var appleMusicPlaylists by remember { mutableStateOf<List<PlaylistMeta>>(emptyList()) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var previewPlaylists by remember { mutableStateOf<List<SpotifyImportManager.LoadedPlaylist>>(emptyList()) }
    var previewedUri by remember { mutableStateOf("") }
    var destinationName by remember { mutableStateOf("") }
    var destinationPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var progress by remember { mutableStateOf<DesktopSpotifyProgress?>(null) }
    var operationJob by remember { mutableStateOf<Job?>(null) }
    var operationCancelable by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            operationJob?.cancel()
        }
    }

    fun authenticate(token: String) {
        userToken = token
        operationJob =
            scope.launch {
                stage = AppleMusicImportStage.PROGRESS
                operationCancelable = true
                progress = DesktopSpotifyProgress(fetchingMetadata)
                try {
                    val result = AppleMusicPlaylistImporter.loadUserPlaylists(token)
                    val loaded = result.getOrThrow()
                    check(loaded.isNotEmpty()) { noPlaylists }
                    appleMusicPlaylists = loaded
                    selectedUris = emptySet()
                    stage = AppleMusicImportStage.PICKER
                } catch (_: CancellationException) {
                    stage = AppleMusicImportStage.LOGIN
                } catch (error: Exception) {
                    logger.warning("Apple Music authentication/load failed: ${error.message}")
                    stage = AppleMusicImportStage.LOGIN
                    errorMessage = error.message ?: signInFailed
                } finally {
                    progress = null
                    operationCancelable = false
                    operationJob = null
                }
            }
    }

    fun loadSelectedPlaylists() {
        val token = userToken ?: return
        val selected = selectedUris.mapNotNull { uri -> appleMusicPlaylists.firstOrNull { it.uri == uri } }
        if (selected.isEmpty()) return
        operationJob =
            scope.launch {
                stage = AppleMusicImportStage.PROGRESS
                operationCancelable = true
                progress = DesktopSpotifyProgress(fetchingMetadata, 0, selected.size)
                try {
                    val loadedList = mutableListOf<SpotifyImportManager.LoadedPlaylist>()
                    selected.forEachIndexed { index, meta ->
                        progress = DesktopSpotifyProgress(meta.name, index + 1, selected.size)
                        val tracksResult =
                            AppleMusicPlaylistImporter.loadUserPlaylistTracks(
                                userToken = token,
                                playlistUriOrId = meta.uri,
                                playlistName = meta.name,
                                onProgress = { loaded, total ->
                                    progress =
                                        DesktopSpotifyProgress(
                                            status = meta.name,
                                            playlistPosition = index + 1,
                                            playlistCount = selected.size,
                                            songPosition = loaded,
                                            songCount = total ?: 0,
                                        )
                                },
                            )
                        val importedData = tracksResult.getOrThrow()
                        loadedList.add(
                            SpotifyImportManager.LoadedPlaylist(
                                uri = meta.uri,
                                name = meta.name,
                                image = meta.image,
                                tracks = importedData.tracks.map { SpotifyImportManager.ImportTrack(it.title, it.artist) },
                                reachedTrackLimit = false,
                            ),
                        )
                    }
                    previewPlaylists = loadedList
                    previewedUri = loadedList.first().uri
                    stage = AppleMusicImportStage.PREVIEW
                } catch (_: CancellationException) {
                    stage = AppleMusicImportStage.PICKER
                } catch (error: Exception) {
                    logger.warning("Failed to load selected Apple Music playlists: ${error.message}")
                    stage = AppleMusicImportStage.PICKER
                    errorMessage = error.message ?: getString(Res.string.import_error_load_failed, "")
                } finally {
                    progress = null
                    operationCancelable = false
                    operationJob = null
                }
            }
    }

    fun importBatch() {
        val sourcePlaylists = previewPlaylists
        AppState.scope.launch {
            if (!SpotifyImportOperationGate.tryStart()) return@launch
            stage = AppleMusicImportStage.PROGRESS
            var importedPlaylists = 0
            var importedSongs = 0
            var failedPlaylists = 0
            try {
                sourcePlaylists.forEachIndexed { index, playlist ->
                    try {
                        operationCancelable = true
                        PlaylistImportStatusManager.startImport(
                            playlistTitle = playlist.name,
                            source = "Apple Music (${index + 1}/${sourcePlaylists.size})",
                            job = currentCoroutineContext()[Job],
                        )
                        val matchingSongsText = getString(Res.string.import_notification_matching, 0, playlist.tracks.size)
                        progress =
                            DesktopSpotifyProgress(
                                status = matchingSongsText,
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
                                        matchingSongsText,
                                        index + 1,
                                        sourcePlaylists.size,
                                        resolved,
                                        total,
                                    )
                                PlaylistImportStatusManager.updateProgress(
                                    ImportProgressState.ResolvingTracks(
                                        resolved = resolved,
                                        total = total,
                                        currentTrackTitle = tracks.getOrNull(resolved)?.title.orEmpty(),
                                        currentTrackArtist = tracks.getOrNull(resolved)?.artist.orEmpty(),
                                    ),
                                )
                            }
                        check(songs.isNotEmpty()) { noMatchedSongs }

                        operationCancelable = false
                        val importingSongsText = getString(Res.string.import_status_saving_tracks, 0, songs.size)
                        progress =
                            DesktopSpotifyProgress(
                                importingSongsText,
                                index + 1,
                                sourcePlaylists.size,
                                0,
                                songs.size,
                            )
                        PlaylistImportStatusManager.updateProgress(
                            ImportProgressState.SavingToLibrary(0, songs.size),
                        )
                        val parentJob = currentCoroutineContext()[Job]
                        val result =
                            withContext(NonCancellable) {
                                playlistManager
                                    .import(
                                        playlist.name,
                                        songs,
                                        PlaylistImportManager.Destination.NewSynced,
                                    ) { imported, total ->
                                        if (parentJob?.isActive != false) {
                                            progress =
                                                DesktopSpotifyProgress(
                                                    importingSongsText,
                                                    index + 1,
                                                    sourcePlaylists.size,
                                                    imported,
                                                    total,
                                                )
                                            PlaylistImportStatusManager.updateProgress(
                                                ImportProgressState.SavingToLibrary(imported, total),
                                            )
                                        }
                                    }.getOrThrow()
                            }
                        importedPlaylists++
                        importedSongs += result.importedSongCount
                        PlaylistImportStatusManager.complete(
                            ImportProgressState.Completed(
                                playlistTitle = playlist.name,
                                totalSourceTracks = playlist.tracks.size,
                                resolvedTracks = result.importedSongCount,
                                importedTracks = result.importedSongCount,
                                destinationName = playlist.name,
                                unresolvedTracks = emptyList(),
                            ),
                        )
                    } catch (error: CancellationException) {
                        PlaylistImportStatusManager.cancel()
                        throw error
                    } catch (error: Exception) {
                        logger.warning(
                            "Failed to import playlist '${playlist.name}' (${index + 1}/${sourcePlaylists.size}): ${error.message}",
                        )
                        (error as? PlaylistImportManager.IncompleteImportException)?.let {
                            importedSongs += it.importedSongCount
                        }
                        PlaylistImportStatusManager.fail(
                            ImportProgressState.Failed(error.message ?: importFailed),
                        )
                        failedPlaylists++
                    }
                }
                if (importedPlaylists > 0 || importedSongs > 0) LibraryContentState.fetchLibraryData(force = true)
                onStatus(
                    when {
                        importedPlaylists == sourcePlaylists.size -> {
                            formatResource(importedAll, importedPlaylists, importedSongs)
                        }

                        importedPlaylists > 0 -> {
                            formatResource(importedPartial, importedPlaylists, sourcePlaylists.size, importedSongs, failedPlaylists)
                        }

                        else -> {
                            importedNone
                        }
                    },
                )
                onDismissRequest()
            } catch (_: CancellationException) {
                if (importedPlaylists > 0) {
                    LibraryContentState.fetchLibraryData(force = true)
                    onStatus(formatResource(canceled, importedPlaylists, sourcePlaylists.size))
                    onDismissRequest()
                } else {
                    stage = AppleMusicImportStage.PREVIEW
                }
            } finally {
                progress = null
                operationCancelable = false
                operationJob = null
                SpotifyImportOperationGate.finish()
            }
        }
    }

    fun importSingle() {
        val source = previewPlaylists.singleOrNull() ?: return
        val selectedDestination = destinationPlaylist
        val name = destinationName
        AppState.scope.launch {
            if (!SpotifyImportOperationGate.tryStart()) return@launch
            stage = AppleMusicImportStage.PROGRESS
            operationCancelable = true
            PlaylistImportStatusManager.startImport(
                playlistTitle = name,
                source = "Apple Music",
                job = currentCoroutineContext()[Job],
            )
            val matchingSongsText = getString(Res.string.import_notification_matching, 0, source.tracks.size)
            progress = DesktopSpotifyProgress(matchingSongsText, songPosition = 0, songCount = source.tracks.size)
            try {
                val tracks = source.tracks.map { PlaylistImportManager.CsvTrack(it.title, it.artist, null) }
                val songs =
                    playlistManager.resolveCsvTracks(tracks) { resolved, total ->
                        progress = DesktopSpotifyProgress(matchingSongsText, songPosition = resolved, songCount = total)
                        PlaylistImportStatusManager.updateProgress(
                            ImportProgressState.ResolvingTracks(
                                resolved = resolved,
                                total = total,
                                currentTrackTitle = tracks.getOrNull(resolved)?.title.orEmpty(),
                                currentTrackArtist = tracks.getOrNull(resolved)?.artist.orEmpty(),
                            ),
                        )
                    }
                check(songs.isNotEmpty()) { noMatchedSongs }
                val destination =
                    selectedDestination?.let(PlaylistImportManager.Destination::EXISTING)
                        ?: PlaylistImportManager.Destination.NewSynced
                operationCancelable = false
                val importingSongsText = getString(Res.string.import_status_saving_tracks, 0, songs.size)
                progress = DesktopSpotifyProgress(importingSongsText, songPosition = 0, songCount = songs.size)
                PlaylistImportStatusManager.updateProgress(
                    ImportProgressState.SavingToLibrary(0, songs.size),
                )
                val parentJob = currentCoroutineContext()[Job]
                val result =
                    withContext(NonCancellable) {
                        playlistManager
                            .import(name, songs, destination) { imported, total ->
                                if (parentJob?.isActive != false) {
                                    progress = DesktopSpotifyProgress(importingSongsText, songPosition = imported, songCount = total)
                                    PlaylistImportStatusManager.updateProgress(
                                        ImportProgressState.SavingToLibrary(imported, total),
                                    )
                                }
                            }.getOrThrow()
                    }
                LibraryContentState.fetchLibraryData(force = true)
                PlaylistImportStatusManager.complete(
                    ImportProgressState.Completed(
                        playlistTitle = name,
                        totalSourceTracks = source.tracks.size,
                        resolvedTracks = songs.size,
                        importedTracks = result.importedSongCount,
                        destinationName = name,
                        unresolvedTracks = emptyList(),
                    ),
                )
                onStatus(
                    if (result.importedSongCount == 0) {
                        allAlreadyInDestination
                    } else {
                        formatResource(
                            if (result.importedSongCount == 1) importedSongFormat else importedSongsFormat,
                            result.importedSongCount,
                        )
                    },
                )
                onDismissRequest()
            } catch (_: CancellationException) {
                PlaylistImportStatusManager.cancel()
                stage = AppleMusicImportStage.DESTINATION
            } catch (error: Exception) {
                logger.warning("Failed to import playlist '$name': ${error.message}")
                PlaylistImportStatusManager.fail(
                    ImportProgressState.Failed(error.message ?: importFailed),
                )
                (error as? PlaylistImportManager.IncompleteImportException)?.let {
                    destinationPlaylist = it.playlist
                    if (it.importedSongCount > 0) LibraryContentState.fetchLibraryData(force = true)
                }
                stage = AppleMusicImportStage.DESTINATION
                onStatus(error.message ?: importFailed)
            } finally {
                progress = null
                operationCancelable = false
                operationJob = null
                SpotifyImportOperationGate.finish()
            }
        }
    }

    when (stage) {
        AppleMusicImportStage.LOGIN -> {
            AppleMusicLoginDialog(
                onDismissRequest = onDismissRequest,
                onSessionToken = ::authenticate,
            )
        }

        AppleMusicImportStage.PICKER -> {
            SpotifyPlaylistPickerDialog(
                title = stringResource(Res.string.import_provider_apple_music),
                playlists = appleMusicPlaylists,
                selectedUris = selectedUris,
                onSelectionChange = { selectedUris = it },
                onReview = ::loadSelectedPlaylists,
                onDismissRequest = onDismissRequest,
            )
        }

        AppleMusicImportStage.PREVIEW -> {
            SpotifyPlaylistPreviewDialog(
                playlists = previewPlaylists,
                selectedUri = previewedUri,
                onPlaylistSelected = { previewedUri = it },
                onBack = { stage = AppleMusicImportStage.PICKER },
                onContinue = {
                    if (previewPlaylists.size == 1) {
                        destinationName = previewPlaylists.single().name
                        destinationPlaylist = null
                        stage = AppleMusicImportStage.DESTINATION
                    } else {
                        importBatch()
                    }
                },
                onDismissRequest = onDismissRequest,
            )
        }

        AppleMusicImportStage.DESTINATION -> {
            SpotifyDestinationDialog(
                playlistName = destinationName,
                existingPlaylists = editableSyncedPlaylists,
                selectedPlaylist = destinationPlaylist,
                onNameChange = { destinationName = it },
                onPlaylistSelected = { destinationPlaylist = it },
                onImport = ::importSingle,
                onBack = { stage = AppleMusicImportStage.PREVIEW },
                onDismissRequest = onDismissRequest,
            )
        }

        AppleMusicImportStage.PROGRESS -> {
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
            title = { Text(stringResource(Res.string.spotify_import_alert_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { errorMessage = null }) { Text(stringResource(Res.string.ok)) } },
        )
    }
}

private enum class AppleMusicImportStage {
    LOGIN,
    PICKER,
    PREVIEW,
    DESTINATION,
    PROGRESS,
}
