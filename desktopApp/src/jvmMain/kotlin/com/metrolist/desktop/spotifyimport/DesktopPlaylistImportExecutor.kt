package com.metrolist.desktop.spotifyimport

import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.playlistimport.ImportProgressState
import com.metrolist.shared.playlistimport.ImportSourceType
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.playlistimport.PlaylistImportStatusManager
import com.metrolist.shared.spotifyimport.SpotifyImportManager
import com.metrolist.shared.spotifyimport.SpotifyImportOperationGate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.logging.Logger

internal class DesktopPlaylistImportExecutor(
    private val playlistManager: PlaylistImportManager,
    private val providerName: String,
    private val provider: ImportSourceType,
    private val logger: Logger,
    private val onDismissRequest: () -> Unit,
    private val onStatus: (String) -> Unit,
    private val noMatchedSongs: String,
    private val importFailed: String,
    private val importedAll: String,
    private val importedPartial: String,
    private val importedNone: String,
    private val canceled: String,
    private val allAlreadyInDestination: String,
    private val importedSongsFormat: String,
    private val importedSongFormat: String,
) {
    fun importBatch(sourcePlaylists: List<SpotifyImportManager.LoadedPlaylist>) {
        onDismissRequest()
        AppState.scope.launch {
            if (!SpotifyImportOperationGate.tryStart()) return@launch
            var importedPlaylists = 0
            var importedSongs = 0
            var failedPlaylists = 0
            try {
                sourcePlaylists.forEachIndexed { index, playlist ->
                    val statusId =
                        PlaylistImportStatusManager.startImport(
                            playlistTitle = playlist.name,
                            source = "$providerName (${index + 1}/${sourcePlaylists.size})",
                            job = currentCoroutineContext()[Job],
                        )

                    try {
                        val tracks = playlist.tracks.map { PlaylistImportManager.CsvTrack(it.title, it.artist, null) }
                        val matches =
                            playlistManager.resolveImportTracks(
                                tracks,
                                PlaylistImportManager.Destination.NewSynced,
                                provider,
                            ) { resolved, total, _ ->
                                PlaylistImportStatusManager.updateProgress(
                                    statusId,
                                    ImportProgressState.ResolvingTracks(
                                        resolved = resolved,
                                        total = total,
                                        currentTrackTitle = tracks.getOrNull(resolved)?.title.orEmpty(),
                                        currentTrackArtist = tracks.getOrNull(resolved)?.artist.orEmpty(),
                                    ),
                                )
                            }
                        check(matches.isNotEmpty()) { noMatchedSongs }

                        PlaylistImportStatusManager.updateProgress(
                            statusId,
                            ImportProgressState.SavingToLibrary(0, matches.size),
                        )
                        val result =
                            playlistManager
                                .importResolvedTracks(
                                    playlist.name,
                                    matches,
                                    PlaylistImportManager.Destination.NewSynced,
                                    provider,
                                ) { imported, total, _ ->
                                    PlaylistImportStatusManager.updateProgress(
                                        statusId,
                                        ImportProgressState.SavingToLibrary(imported, total),
                                    )
                                }.getOrThrow()
                        importedPlaylists++
                        importedSongs += result.importedSongCount
                        PlaylistImportStatusManager.complete(
                            statusId,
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
                        PlaylistImportStatusManager.cancel(statusId)
                        throw error
                    } catch (error: Exception) {
                        logger.warning(
                            "Failed to import playlist '${playlist.name}' (${index + 1}/${sourcePlaylists.size}): ${error.message}",
                        )
                        (error as? PlaylistImportManager.IncompleteImportException)?.let {
                            importedSongs += it.importedSongCount
                        }
                        PlaylistImportStatusManager.fail(
                            statusId,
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
            } catch (_: CancellationException) {
                if (importedPlaylists > 0) {
                    LibraryContentState.fetchLibraryData(force = true)
                    onStatus(formatResource(canceled, importedPlaylists, sourcePlaylists.size))
                }
            } finally {
                SpotifyImportOperationGate.finish()
            }
        }
    }

    fun importSingle(
        sourcePlaylists: List<SpotifyImportManager.LoadedPlaylist>,
        selectedDestination: PlaylistEntity?,
        name: String,
    ) {
        val source = sourcePlaylists.singleOrNull() ?: return
        onDismissRequest()
        AppState.scope.launch {
            if (!SpotifyImportOperationGate.tryStart()) return@launch
            val statusId =
                PlaylistImportStatusManager.startImport(
                    playlistTitle = name,
                    source = providerName,
                    job = currentCoroutineContext()[Job],
                )
            try {
                val tracks = source.tracks.map { PlaylistImportManager.CsvTrack(it.title, it.artist, null) }
                val destination =
                    selectedDestination?.let(PlaylistImportManager.Destination::EXISTING)
                        ?: PlaylistImportManager.Destination.NewSynced
                val matches =
                    playlistManager.resolveImportTracks(tracks, destination, provider) { resolved, total, _ ->
                        PlaylistImportStatusManager.updateProgress(
                            statusId,
                            ImportProgressState.ResolvingTracks(
                                resolved = resolved,
                                total = total,
                                currentTrackTitle = tracks.getOrNull(resolved)?.title.orEmpty(),
                                currentTrackArtist = tracks.getOrNull(resolved)?.artist.orEmpty(),
                            ),
                        )
                    }
                check(matches.isNotEmpty()) { noMatchedSongs }
                PlaylistImportStatusManager.updateProgress(
                    statusId,
                    ImportProgressState.SavingToLibrary(0, matches.size),
                )
                val result =
                    playlistManager
                        .importResolvedTracks(name, matches, destination, provider) { imported, total, _ ->
                            PlaylistImportStatusManager.updateProgress(
                                statusId,
                                ImportProgressState.SavingToLibrary(imported, total),
                            )
                        }.getOrThrow()
                LibraryContentState.fetchLibraryData(force = true)
                PlaylistImportStatusManager.complete(
                    statusId,
                    ImportProgressState.Completed(
                        playlistTitle = name,
                        totalSourceTracks = source.tracks.size,
                        resolvedTracks = matches.map { it.second.id }.distinct().size,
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
            } catch (_: CancellationException) {
                PlaylistImportStatusManager.cancel(statusId)
            } catch (error: Exception) {
                logger.warning("Failed to import playlist '$name': ${error.message}")
                PlaylistImportStatusManager.fail(
                    statusId,
                    ImportProgressState.Failed(error.message ?: importFailed),
                )
                (error as? PlaylistImportManager.IncompleteImportException)?.let {
                    if (it.importedSongCount > 0) LibraryContentState.fetchLibraryData(force = true)
                }
                onStatus(error.message ?: importFailed)
            } finally {
                SpotifyImportOperationGate.finish()
            }
        }
    }

    private fun formatResource(
        template: String,
        vararg values: Any,
    ) = String.format(Locale.getDefault(), template, *values)
}
