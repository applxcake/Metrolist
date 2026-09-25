package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.desktop.backup.DesktopBackupRestoreManager
import com.metrolist.desktop.spotifyimport.DesktopAmazonMusicImportFlow
import com.metrolist.desktop.spotifyimport.DesktopAppleMusicImportFlow
import com.metrolist.desktop.spotifyimport.DesktopDeezerImportFlow
import com.metrolist.desktop.spotifyimport.DesktopSpotifyImportFlow
import com.metrolist.desktop.spotifyimport.DesktopTidalImportFlow
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.desktop.state.validatedLocalMediaUrl
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_backup
import com.metrolist.shared.generated.resources.action_restore
import com.metrolist.shared.generated.resources.app_data
import com.metrolist.shared.generated.resources.backup_create_failed
import com.metrolist.shared.generated.resources.backup_create_success
import com.metrolist.shared.generated.resources.backup_created
import com.metrolist.shared.generated.resources.backup_failed
import com.metrolist.shared.generated.resources.backup_filename
import com.metrolist.shared.generated.resources.backup_picker_title
import com.metrolist.shared.generated.resources.backup_restore_busy
import com.metrolist.shared.generated.resources.backup_restore_export_desc
import com.metrolist.shared.generated.resources.backup_restore_import_desc
import com.metrolist.shared.generated.resources.backup_restore_title
import com.metrolist.shared.generated.resources.backup_sensitive_message
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.could_not_open_file_picker
import com.metrolist.shared.generated.resources.create_backup
import com.metrolist.shared.generated.resources.create_backup_countdown
import com.metrolist.shared.generated.resources.create_backup_desc
import com.metrolist.shared.generated.resources.create_backup_dialog_title
import com.metrolist.shared.generated.resources.import_action_choose_file
import com.metrolist.shared.generated.resources.import_action_start
import com.metrolist.shared.generated.resources.import_cancel
import com.metrolist.shared.generated.resources.import_connect_amazon_music_account
import com.metrolist.shared.generated.resources.import_connect_apple_music_account
import com.metrolist.shared.generated.resources.import_connect_deezer_account
import com.metrolist.shared.generated.resources.import_connect_spotify_account
import com.metrolist.shared.generated.resources.import_connect_tidal_account
import com.metrolist.shared.generated.resources.import_destination_favorites
import com.metrolist.shared.generated.resources.import_duplicate_playlist_import_anyway
import com.metrolist.shared.generated.resources.import_duplicate_playlist_message
import com.metrolist.shared.generated.resources.import_duplicate_playlist_skip
import com.metrolist.shared.generated.resources.import_duplicate_playlist_title
import com.metrolist.shared.generated.resources.import_error_details_summary
import com.metrolist.shared.generated.resources.import_error_details_title
import com.metrolist.shared.generated.resources.import_error_empty_input
import com.metrolist.shared.generated.resources.import_error_empty_playlist
import com.metrolist.shared.generated.resources.import_error_file_read_failed
import com.metrolist.shared.generated.resources.import_error_generic
import com.metrolist.shared.generated.resources.import_error_load_failed
import com.metrolist.shared.generated.resources.import_error_local_files_require_local_playlist
import com.metrolist.shared.generated.resources.import_error_no_library_matches
import com.metrolist.shared.generated.resources.import_error_no_tracks_recognized
import com.metrolist.shared.generated.resources.import_error_no_tracks_to_import
import com.metrolist.shared.generated.resources.import_error_unsupported_link
import com.metrolist.shared.generated.resources.import_error_unsupported_playlist_entries
import com.metrolist.shared.generated.resources.import_error_youtube_dedicated_flow
import com.metrolist.shared.generated.resources.import_large_playlist_notice
import com.metrolist.shared.generated.resources.import_paste_amazon_hint
import com.metrolist.shared.generated.resources.import_paste_amazon_prompt
import com.metrolist.shared.generated.resources.import_paste_apple_music_hint
import com.metrolist.shared.generated.resources.import_paste_apple_music_link
import com.metrolist.shared.generated.resources.import_paste_deezer_hint
import com.metrolist.shared.generated.resources.import_paste_deezer_link
import com.metrolist.shared.generated.resources.import_paste_spotify_hint
import com.metrolist.shared.generated.resources.import_paste_spotify_link
import com.metrolist.shared.generated.resources.import_paste_tidal_hint
import com.metrolist.shared.generated.resources.import_paste_tidal_prompt
import com.metrolist.shared.generated.resources.import_paste_youtube_hint
import com.metrolist.shared.generated.resources.import_paste_youtube_link
import com.metrolist.shared.generated.resources.import_playlist
import com.metrolist.shared.generated.resources.import_provider_amazon
import com.metrolist.shared.generated.resources.import_provider_amazon_desc
import com.metrolist.shared.generated.resources.import_provider_apple_music
import com.metrolist.shared.generated.resources.import_provider_apple_music_desc
import com.metrolist.shared.generated.resources.import_provider_deezer
import com.metrolist.shared.generated.resources.import_provider_deezer_desc
import com.metrolist.shared.generated.resources.import_provider_file
import com.metrolist.shared.generated.resources.import_provider_file_desc
import com.metrolist.shared.generated.resources.import_provider_spotify
import com.metrolist.shared.generated.resources.import_provider_spotify_desc
import com.metrolist.shared.generated.resources.import_provider_tidal
import com.metrolist.shared.generated.resources.import_provider_tidal_desc
import com.metrolist.shared.generated.resources.import_provider_youtube
import com.metrolist.shared.generated.resources.import_provider_youtube_desc
import com.metrolist.shared.generated.resources.import_status_fetching_metadata
import com.metrolist.shared.generated.resources.import_status_fetching_tracks
import com.metrolist.shared.generated.resources.import_status_matching_tracks
import com.metrolist.shared.generated.resources.import_status_saving_tracks
import com.metrolist.shared.generated.resources.import_tracks_found
import com.metrolist.shared.generated.resources.import_youtube_playlist
import com.metrolist.shared.generated.resources.local_playlist
import com.metrolist.shared.generated.resources.menu_paste
import com.metrolist.shared.generated.resources.or
import com.metrolist.shared.generated.resources.or_choose_existing_playlist
import com.metrolist.shared.generated.resources.playlist_imports_title
import com.metrolist.shared.generated.resources.playlist_name
import com.metrolist.shared.generated.resources.playlist_type
import com.metrolist.shared.generated.resources.restore
import com.metrolist.shared.generated.resources.restore_backup
import com.metrolist.shared.generated.resources.restore_backup_confirm
import com.metrolist.shared.generated.resources.restore_backup_desc
import com.metrolist.shared.generated.resources.restore_failed
import com.metrolist.shared.generated.resources.restore_replaces_data
import com.metrolist.shared.generated.resources.restoring_backup
import com.metrolist.shared.generated.resources.sensitive_backup
import com.metrolist.shared.generated.resources.youtube_music
import com.metrolist.shared.playlistimport.ImportErrorKey
import com.metrolist.shared.playlistimport.ImportException
import com.metrolist.shared.playlistimport.ImportProgressState
import com.metrolist.shared.playlistimport.ImportedPlaylistData
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.playlistimport.PlaylistImportProgressCard
import com.metrolist.shared.playlistimport.PlaylistImportStatusManager
import com.metrolist.shared.playlistimport.UnifiedPlaylistImporter
import com.metrolist.shared.playlistimport.UniversalPlaylistParser
import com.metrolist.shared.playlistimport.readPlaylistText
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.dialogs.openFileSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.io.File
import kotlin.time.Duration.Companion.milliseconds

private enum class DesktopDestinationType {
    LOCAL,
    FAVORITES,
    SYNCED,
}

private suspend fun resolveImportError(throwable: Throwable?): String {
    val key = (throwable as? ImportException)?.errorKey ?: (throwable?.cause as? ImportException)?.errorKey
    return when (key) {
        ImportErrorKey.EmptyInput -> getString(Res.string.import_error_empty_input)
        ImportErrorKey.YouTubeDedicatedFlow -> getString(Res.string.import_error_youtube_dedicated_flow)
        ImportErrorKey.InvalidYouTubeUrl -> getString(Res.string.import_error_empty_playlist)
        ImportErrorKey.NoTracksRecognized -> getString(Res.string.import_error_no_tracks_recognized)
        ImportErrorKey.NoTracksToImport -> getString(Res.string.import_error_no_tracks_to_import)
        ImportErrorKey.NoLibraryMatches -> getString(Res.string.import_error_no_library_matches)
        ImportErrorKey.UnsupportedPlaylistEntries -> getString(Res.string.import_error_unsupported_playlist_entries)
        ImportErrorKey.LocalFilesRequireLocalPlaylist -> getString(Res.string.import_error_local_files_require_local_playlist)
        ImportErrorKey.FileReadFailed -> getString(Res.string.import_error_file_read_failed)
        ImportErrorKey.Generic -> getString(Res.string.import_error_generic)
        null -> throwable?.message ?: getString(Res.string.import_error_unsupported_link)
    }
}

@Composable
@Suppress("FunctionName")
fun BackupRestoreSettingsScreen(colorScheme: ColorScheme) {
    val scope = rememberCoroutineScope()
    val database: MusicDatabase = koinInject()

    val playlistImportManager =
        remember(database) {
            PlaylistImportManager(database, GlobalYouTubeRepository.instance)
        }

    val playlists by database.dao().allPlaylists().collectAsState(emptyList())
    val editablePlaylists = remember(playlists) { playlists.filter { it.isEditable } }

    var showBackupWarning by remember { mutableStateOf(false) }
    var warningSeconds by remember { mutableIntStateOf(5) }
    var restoreFile by remember { mutableStateOf<File?>(null) }
    var isRestoring by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    var showSpotifyAccountFlow by remember { mutableStateOf(false) }
    var showSpotifyProviderDialog by remember { mutableStateOf(false) }
    var spotifyInputUrl by remember { mutableStateOf("") }
    var showAppleMusicAccountFlow by remember { mutableStateOf(false) }
    var showAppleMusicProviderDialog by remember { mutableStateOf(false) }
    var appleMusicInputUrl by remember { mutableStateOf("") }
    var showDeezerAccountFlow by remember { mutableStateOf(false) }
    var showDeezerProviderDialog by remember { mutableStateOf(false) }
    var deezerInputUrl by remember { mutableStateOf("") }
    var showTidalAccountFlow by remember { mutableStateOf(false) }
    var showTidalProviderDialog by remember { mutableStateOf(false) }
    var tidalInputUrl by remember { mutableStateOf("") }
    var showAmazonAccountFlow by remember { mutableStateOf(false) }
    var showAmazonProviderDialog by remember { mutableStateOf(false) }
    var amazonInputUrl by remember { mutableStateOf("") }
    var inputDialogTitle by remember { mutableStateOf<String?>(null) }
    var inputDialogPrompt by remember { mutableStateOf<String?>(null) }
    var inputDialogHint by remember { mutableStateOf<String?>(null) }
    var inputDialogValue by remember { mutableStateOf("") }
    var inputDialogIsMultiline by remember { mutableStateOf(false) }
    var onInputSubmitted by remember { mutableStateOf<((String) -> Unit)?>(null) }

    var isBusy by remember { mutableStateOf(false) }
    var liveProgressState by remember { mutableStateOf<ImportProgressState>(ImportProgressState.Idle) }

    var pendingImportData by remember { mutableStateOf<ImportedPlaylistData?>(null) }
    var showDestinationPicker by remember { mutableStateOf(false) }
    var destinationType by remember { mutableStateOf(DesktopDestinationType.LOCAL) }
    var selectedDestinationPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var customPlaylistTitle by remember { mutableStateOf("") }

    var errorDetails by remember { mutableStateOf<Pair<String, List<PlaylistImportManager.CsvTrack>>?>(null) }

    var duplicateWarning by remember { mutableStateOf<ImportProgressState.DuplicateDetected?>(null) }
    var pendingDuplicateDestination by remember { mutableStateOf<PlaylistImportManager.Destination?>(null) }

    val appData = stringResource(Res.string.app_data)
    val restorePickerTitle = stringResource(Res.string.backup_picker_title)
    val createBackupDialogTitle = stringResource(Res.string.create_backup_dialog_title)
    val backupFilename = stringResource(Res.string.backup_filename)
    val backupCreated = stringResource(Res.string.backup_created)

    LaunchedEffect(showBackupWarning) {
        if (showBackupWarning) {
            warningSeconds = 5
            while (warningSeconds > 0) {
                delay(1_000.milliseconds)
                warningSeconds--
            }
        }
    }

    fun startUnifiedImport(
        data: ImportedPlaylistData,
        destination: PlaylistImportManager.Destination,
        ignoreDuplicate: Boolean = false,
    ) {
        val targetTitle = customPlaylistTitle.ifBlank { data.title }
        val statusId = PlaylistImportStatusManager.startImport(targetTitle, data.source)
        val job =
            AppState.scope.launch(Dispatchers.Default) {
                try {
                    if (PlaylistImportStatusManager.activeImport.value?.id != statusId) return@launch
                    isBusy = true
                    if (!ignoreDuplicate) {
                        val dup = UnifiedPlaylistImporter.checkForDuplicate(database, targetTitle, destination)
                        if (dup != null) {
                            duplicateWarning = dup
                            pendingDuplicateDestination = destination
                            PlaylistImportStatusManager.clear(statusId)
                            return@launch
                        }
                    }
                    pendingImportData = null

                    val result =
                        UnifiedPlaylistImporter.executeImport(
                            manager = playlistImportManager,
                            title = targetTitle,
                            tracks = data.tracks,
                            destination = destination,
                            provider = data.provider,
                        ) { state ->
                            liveProgressState = state
                            PlaylistImportStatusManager.updateProgress(statusId, state)
                        }

                    result
                        .onSuccess { completed ->
                            PlaylistImportStatusManager.complete(statusId, completed)
                            if (completed.importedTracks > 0) {
                                LibraryContentState.fetchLibraryData(force = true)
                            }
                            if (completed.unresolvedTracks.isNotEmpty()) {
                                val summary =
                                    getString(
                                        Res.string.import_error_details_summary,
                                        completed.unresolvedTracks.size,
                                    )
                                errorDetails = summary to completed.unresolvedTracks
                            }
                        }.onFailure { err ->
                            val failMsg = resolveImportError(err)
                            PlaylistImportStatusManager.fail(statusId, ImportProgressState.Failed(failMsg, err))
                            errorDetails = failMsg to emptyList()
                        }
                } catch (e: Exception) {
                    if (e !is kotlinx.coroutines.CancellationException) {
                        val failMsg = resolveImportError(e)
                        PlaylistImportStatusManager.fail(statusId, ImportProgressState.Failed(failMsg, e))
                        errorDetails = failMsg to emptyList()
                    }
                } finally {
                    isBusy = false
                    liveProgressState = ImportProgressState.Idle
                }
            }
        PlaylistImportStatusManager.attachJob(statusId, job)
    }

    fun handleLinkOrTextSubmitted(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return

        if (trimmed.contains("collection/tracks")) {
            showSpotifyAccountFlow = true
            return
        }

        AppState.scope.launch(Dispatchers.Default) {
            isBusy = true
            val initialSource = UnifiedPlaylistImporter.detectSource(trimmed).name.replace('_', ' ')
            val guessedTitle =
                trimmed
                    .substringAfterLast('/')
                    .substringBefore('?')
                    .take(30)
                    .ifBlank { getString(Res.string.playlist_type) }
            val statusId = PlaylistImportStatusManager.startImport(guessedTitle, initialSource)
            PlaylistImportStatusManager.attachJob(statusId, coroutineContext[Job]!!)
            liveProgressState = ImportProgressState.FetchingMetadata(initialSource)
            try {
                val ytId = PlaylistImportManager.parsePlaylistId(trimmed)
                if (ytId != null && (trimmed.contains("youtube.com") || trimmed.contains("youtu.be"))) {
                    PlaylistImportStatusManager.updateProgress(statusId, ImportProgressState.FetchingMetadata("YouTube Music"))
                    val ytResult = playlistImportManager.loadYouTubePlaylist(trimmed)
                    ytResult
                        .onSuccess { (title, songs) ->
                            customPlaylistTitle = title
                            val tracks =
                                songs.map {
                                    PlaylistImportManager.CsvTrack(
                                        it.title,
                                        it.artists.joinToString { a -> a.name },
                                        it.id,
                                    )
                                }
                            pendingImportData =
                                ImportedPlaylistData(
                                    title = title,
                                    tracks = tracks,
                                    source = getString(Res.string.youtube_music),
                                )
                            showDestinationPicker = true
                            PlaylistImportStatusManager.clear(statusId)
                        }.onFailure { err ->
                            val msg = err.message ?: getString(Res.string.import_error_load_failed, trimmed)
                            PlaylistImportStatusManager.fail(statusId, ImportProgressState.Failed(msg, err))
                            errorDetails = msg to emptyList()
                        }
                } else {
                    val parsedResult =
                        UnifiedPlaylistImporter.parseFromInput(trimmed) { loaded, total ->
                            val state = ImportProgressState.LoadingTracks(initialSource, loaded, total)
                            liveProgressState = state
                            PlaylistImportStatusManager.updateProgress(statusId, state)
                        }
                    parsedResult
                        .onSuccess { data ->
                            customPlaylistTitle = data.title
                            pendingImportData = data
                            showDestinationPicker = true
                            PlaylistImportStatusManager.clear(statusId)
                        }.onFailure { err ->
                            val msg = resolveImportError(err)
                            PlaylistImportStatusManager.fail(statusId, ImportProgressState.Failed(msg, err))
                            errorDetails = msg to emptyList()
                        }
                }
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) {
                    val msg = resolveImportError(e)
                    PlaylistImportStatusManager.fail(statusId, ImportProgressState.Failed(msg, e))
                    errorDetails = msg to emptyList()
                }
            } finally {
                isBusy = false
                liveProgressState = ImportProgressState.Idle
            }
        }
    }

    fun openLinkOrTextInput(
        titleRes: StringResource,
        promptRes: StringResource,
        hintRes: StringResource,
        isMultiline: Boolean = false,
        onSubmit: (String) -> Unit,
    ) {
        scope.launch {
            inputDialogTitle = getString(titleRes)
            inputDialogPrompt = getString(promptRes)
            inputDialogHint = getString(hintRes)
            inputDialogIsMultiline = isMultiline
            inputDialogValue = ""
            onInputSubmitted = onSubmit
        }
    }

    Column(Modifier.fillMaxSize()) {
        PlaylistImportProgressCard()
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(Res.string.backup_restore_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )

            Material3SettingsGroup(
                title = appData,
                colorScheme = colorScheme,
                searchKeywords = listOf("backup", "restore", "export", "import"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.create_backup)) },
                            description = { Text(stringResource(Res.string.create_backup_desc)) },
                            onClick = { showBackupWarning = true },
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.restore_backup)) },
                            description = { Text(stringResource(Res.string.restore_backup_desc)) },
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        FileKit.openFilePicker(
                                            type = FileKitType.File(listOf("zip")),
                                            dialogSettings = FileKitDialogSettings(title = restorePickerTitle),
                                        )
                                    }.onSuccess { selected -> restoreFile = selected?.file }
                                        .onFailure { status = getString(Res.string.could_not_open_file_picker, it.message ?: "") }
                                }
                            },
                        ),
                    ),
            )

            Material3SettingsGroup(
                title = stringResource(Res.string.playlist_imports_title),
                colorScheme = colorScheme,
                searchKeywords = listOf("playlist", "import", "spotify", "apple music", "youtube", "deezer", "tidal", "amazon", "csv"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.import_provider_spotify)) },
                            description = { Text(stringResource(Res.string.import_provider_spotify_desc)) },
                            onClick = {
                                spotifyInputUrl = ""
                                showSpotifyProviderDialog = true
                            },
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.import_provider_apple_music)) },
                            description = { Text(stringResource(Res.string.import_provider_apple_music_desc)) },
                            onClick = {
                                appleMusicInputUrl = ""
                                showAppleMusicProviderDialog = true
                            },
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.import_provider_youtube)) },
                            description = { Text(stringResource(Res.string.import_provider_youtube_desc)) },
                            onClick = {
                                openLinkOrTextInput(
                                    titleRes = Res.string.import_provider_youtube,
                                    promptRes = Res.string.import_paste_youtube_link,
                                    hintRes = Res.string.import_paste_youtube_hint,
                                ) { url -> handleLinkOrTextSubmitted(url) }
                            },
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.import_provider_deezer)) },
                            description = { Text(stringResource(Res.string.import_provider_deezer_desc)) },
                            onClick = {
                                deezerInputUrl = ""
                                showDeezerProviderDialog = true
                            },
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.import_provider_tidal)) },
                            description = { Text(stringResource(Res.string.import_provider_tidal_desc)) },
                            onClick = {
                                tidalInputUrl = ""
                                showTidalProviderDialog = true
                            },
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.import_provider_amazon)) },
                            description = { Text(stringResource(Res.string.import_provider_amazon_desc)) },
                            onClick = {
                                amazonInputUrl = ""
                                showAmazonProviderDialog = true
                            },
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.import_provider_file)) },
                            description = { Text(stringResource(Res.string.import_provider_file_desc)) },
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        FileKit.openFilePicker(
                                            type = FileKitType.File(listOf("csv", "m3u", "m3u8", "json", "txt")),
                                            dialogSettings = FileKitDialogSettings(title = getString(Res.string.import_action_choose_file)),
                                        )
                                    }.onSuccess { selected ->
                                        val file = selected?.file ?: return@onSuccess
                                        scope.launch(Dispatchers.Default) {
                                            runCatching {
                                                val content = withContext(Dispatchers.IO) { file.inputStream().use(::readPlaylistText) }
                                                UniversalPlaylistParser.parse(content) { reference ->
                                                    validatedLocalMediaUrl(reference, file.parentFile?.toPath())
                                                }
                                            }.onSuccess { tracks ->
                                                if (tracks.isEmpty()) {
                                                    errorDetails = getString(Res.string.import_error_empty_playlist) to emptyList()
                                                } else {
                                                    customPlaylistTitle = file.nameWithoutExtension
                                                    pendingImportData =
                                                        ImportedPlaylistData(
                                                            title = file.nameWithoutExtension,
                                                            tracks = tracks,
                                                            source = getString(Res.string.import_provider_file),
                                                        )
                                                    showDestinationPicker = true
                                                }
                                            }.onFailure {
                                                errorDetails = getString(Res.string.import_error_file_read_failed) to emptyList()
                                            }
                                        }
                                    }
                                }
                            },
                        ),
                    ),
            )

            status?.let {
                Text(
                    it,
                    modifier = Modifier.fillMaxWidth(),
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showBackupWarning) {
        AlertDialog(
            onDismissRequest = { showBackupWarning = false },
            title = { Text(stringResource(Res.string.sensitive_backup)) },
            text = {
                Text(
                    stringResource(Res.string.backup_sensitive_message),
                    color = colorScheme.error,
                )
            },
            confirmButton = {
                Button(
                    enabled = warningSeconds == 0,
                    onClick = {
                        showBackupWarning = false
                        scope.launch {
                            runCatching {
                                FileKit.openFileSaver(
                                    suggestedName = backupFilename,
                                    defaultExtension = "zip",
                                    allowedExtensions = setOf("zip"),
                                    dialogSettings = FileKitDialogSettings(title = createBackupDialogTitle),
                                )
                            }.onSuccess { selected ->
                                val destination = selected?.file ?: return@onSuccess
                                val result = withContext(Dispatchers.IO) { DesktopBackupRestoreManager.backup(destination) }
                                status = result.fold({ backupCreated }, { getString(Res.string.backup_failed, it.message ?: "") })
                            }.onFailure { status = getString(Res.string.could_not_open_file_picker, it.message ?: "") }
                        }
                    },
                ) {
                    Text(
                        if (warningSeconds == 0) {
                            stringResource(Res.string.create_backup)
                        } else {
                            stringResource(Res.string.create_backup_countdown, warningSeconds)
                        },
                    )
                }
            },
            dismissButton = { TextButton(onClick = { showBackupWarning = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }

    restoreFile?.let { file ->
        AlertDialog(
            onDismissRequest = { restoreFile = null },
            title = { Text(stringResource(Res.string.restore_backup_confirm)) },
            text = {
                Text(
                    stringResource(Res.string.restore_replaces_data),
                )
            },
            confirmButton = {
                Button(onClick = {
                    restoreFile = null
                    isRestoring = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { DesktopBackupRestoreManager.stageRestore(file) }
                        result
                            .onSuccess { DesktopBackupRestoreManager.restart().getOrThrow() }
                            .onFailure {
                                isRestoring = false
                                status = getString(Res.string.restore_failed, it.message ?: "")
                            }
                    }
                }) { Text(stringResource(Res.string.restore)) }
            },
            dismissButton = { TextButton(onClick = { restoreFile = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }

    if (isRestoring) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        ) {
            Surface(shape = MaterialTheme.shapes.extraLarge) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    ContainedLoadingIndicator()
                    Text(stringResource(Res.string.restoring_backup), textAlign = TextAlign.Center)
                }
            }
        }
    }

    if (showSpotifyProviderDialog) {
        AlertDialog(
            onDismissRequest = { showSpotifyProviderDialog = false },
            title = { Text(stringResource(Res.string.import_provider_spotify)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(min = 400.dp, max = 500.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant),
                        onClick = {
                            showSpotifyProviderDialog = false
                            showSpotifyAccountFlow = true
                        },
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.import_connect_spotify_account),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(Res.string.import_provider_spotify_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(Res.string.or),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(Res.string.import_paste_spotify_link),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        OutlinedTextField(
                            value = spotifyInputUrl,
                            onValueChange = { spotifyInputUrl = it },
                            placeholder = { Text(stringResource(Res.string.import_paste_spotify_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            onClick = {
                                val text =
                                    try {
                                        Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
                                    } catch (_: Exception) {
                                        null
                                    }
                                if (!text.isNullOrBlank()) {
                                    spotifyInputUrl = text
                                }
                            },
                        ) {
                            Text(stringResource(Res.string.menu_paste))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = spotifyInputUrl.isNotBlank(),
                    onClick = {
                        val url = spotifyInputUrl
                        showSpotifyProviderDialog = false
                        handleLinkOrTextSubmitted(url)
                    },
                ) {
                    Text(stringResource(Res.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSpotifyProviderDialog = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }

    if (showSpotifyAccountFlow) {
        DesktopSpotifyImportFlow(
            database = database,
            onDismissRequest = { showSpotifyAccountFlow = false },
            onStatus = { status = it },
        )
    }

    if (showAppleMusicProviderDialog) {
        AlertDialog(
            onDismissRequest = { showAppleMusicProviderDialog = false },
            title = { Text(stringResource(Res.string.import_provider_apple_music)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant),
                        onClick = {
                            showAppleMusicProviderDialog = false
                            showAppleMusicAccountFlow = true
                        },
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(Res.string.import_connect_apple_music_account),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(Res.string.import_provider_apple_music_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(Res.string.or),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(Res.string.import_paste_apple_music_link),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        OutlinedTextField(
                            value = appleMusicInputUrl,
                            onValueChange = { appleMusicInputUrl = it },
                            placeholder = { Text(stringResource(Res.string.import_paste_apple_music_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            onClick = {
                                val text =
                                    try {
                                        Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
                                    } catch (_: Exception) {
                                        null
                                    }
                                if (!text.isNullOrBlank()) {
                                    appleMusicInputUrl = text
                                }
                            },
                        ) {
                            Text(stringResource(Res.string.menu_paste))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = appleMusicInputUrl.isNotBlank(),
                    onClick = {
                        val url = appleMusicInputUrl
                        showAppleMusicProviderDialog = false
                        handleLinkOrTextSubmitted(url)
                    },
                ) {
                    Text(stringResource(Res.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAppleMusicProviderDialog = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }

    if (showAppleMusicAccountFlow) {
        DesktopAppleMusicImportFlow(
            database = database,
            onDismissRequest = { showAppleMusicAccountFlow = false },
            onStatus = { status = it },
        )
    }

    if (showDeezerProviderDialog) {
        AlertDialog(
            onDismissRequest = { showDeezerProviderDialog = false },
            title = { Text(stringResource(Res.string.import_provider_deezer)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(min = 400.dp, max = 500.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant),
                        onClick = {
                            showDeezerProviderDialog = false
                            showDeezerAccountFlow = true
                        },
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.import_connect_deezer_account),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(Res.string.import_provider_deezer_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(Res.string.or),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(Res.string.import_paste_deezer_link),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        OutlinedTextField(
                            value = deezerInputUrl,
                            onValueChange = { deezerInputUrl = it },
                            placeholder = { Text(stringResource(Res.string.import_paste_deezer_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            onClick = {
                                val text =
                                    try {
                                        Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
                                    } catch (_: Exception) {
                                        null
                                    }
                                if (!text.isNullOrBlank()) {
                                    deezerInputUrl = text
                                }
                            },
                        ) {
                            Text(stringResource(Res.string.menu_paste))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = deezerInputUrl.isNotBlank(),
                    onClick = {
                        val url = deezerInputUrl
                        showDeezerProviderDialog = false
                        handleLinkOrTextSubmitted(url)
                    },
                ) {
                    Text(stringResource(Res.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeezerProviderDialog = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }

    if (showDeezerAccountFlow) {
        DesktopDeezerImportFlow(
            database = database,
            onDismissRequest = { showDeezerAccountFlow = false },
            onStatus = { status = it },
        )
    }

    if (showTidalProviderDialog) {
        AlertDialog(
            onDismissRequest = { showTidalProviderDialog = false },
            title = { Text(stringResource(Res.string.import_provider_tidal)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(min = 400.dp, max = 500.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant),
                        onClick = {
                            showTidalProviderDialog = false
                            showTidalAccountFlow = true
                        },
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.import_connect_tidal_account),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(Res.string.import_provider_tidal_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(Res.string.or),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(Res.string.import_paste_tidal_prompt),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        OutlinedTextField(
                            value = tidalInputUrl,
                            onValueChange = { tidalInputUrl = it },
                            placeholder = { Text(stringResource(Res.string.import_paste_tidal_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            onClick = {
                                val text =
                                    try {
                                        Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
                                    } catch (_: Exception) {
                                        null
                                    }
                                if (!text.isNullOrBlank()) {
                                    tidalInputUrl = text
                                }
                            },
                        ) {
                            Text(stringResource(Res.string.menu_paste))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = tidalInputUrl.isNotBlank(),
                    onClick = {
                        val url = tidalInputUrl
                        showTidalProviderDialog = false
                        handleLinkOrTextSubmitted(url)
                    },
                ) {
                    Text(stringResource(Res.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTidalProviderDialog = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }

    if (showTidalAccountFlow) {
        DesktopTidalImportFlow(
            database = database,
            onDismissRequest = { showTidalAccountFlow = false },
            onStatus = { status = it },
        )
    }

    if (showAmazonProviderDialog) {
        AlertDialog(
            onDismissRequest = { showAmazonProviderDialog = false },
            title = { Text(stringResource(Res.string.import_provider_amazon)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(min = 400.dp, max = 500.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant),
                        onClick = {
                            showAmazonProviderDialog = false
                            showAmazonAccountFlow = true
                        },
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.import_connect_amazon_music_account),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(Res.string.import_provider_amazon_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(Res.string.or),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(Res.string.import_paste_amazon_prompt),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        OutlinedTextField(
                            value = amazonInputUrl,
                            onValueChange = { amazonInputUrl = it },
                            placeholder = { Text(stringResource(Res.string.import_paste_amazon_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            onClick = {
                                val text =
                                    try {
                                        Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
                                    } catch (_: Exception) {
                                        null
                                    }
                                if (!text.isNullOrBlank()) {
                                    amazonInputUrl = text
                                }
                            },
                        ) {
                            Text(stringResource(Res.string.menu_paste))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = amazonInputUrl.isNotBlank(),
                    onClick = {
                        val url = amazonInputUrl
                        showAmazonProviderDialog = false
                        handleLinkOrTextSubmitted(url)
                    },
                ) {
                    Text(stringResource(Res.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAmazonProviderDialog = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }

    if (showAmazonAccountFlow) {
        DesktopAmazonMusicImportFlow(
            database = database,
            onDismissRequest = { showAmazonAccountFlow = false },
            onStatus = { status = it },
        )
    }

    inputDialogTitle?.let { title ->
        AlertDialog(
            onDismissRequest = {
                inputDialogTitle = null
                onInputSubmitted = null
            },
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    inputDialogPrompt?.let { prompt -> Text(prompt, style = MaterialTheme.typography.bodyMedium) }
                    OutlinedTextField(
                        value = inputDialogValue,
                        onValueChange = { inputDialogValue = it },
                        placeholder = { inputDialogHint?.let { Text(it) } },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .then(if (inputDialogIsMultiline) Modifier.heightIn(min = 120.dp, max = 240.dp) else Modifier),
                        singleLine = !inputDialogIsMultiline,
                        maxLines = if (inputDialogIsMultiline) 8 else 1,
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = inputDialogValue.isNotBlank(),
                    onClick = {
                        val value = inputDialogValue
                        val callback = onInputSubmitted
                        inputDialogTitle = null
                        onInputSubmitted = null
                        callback?.invoke(value)
                    },
                ) {
                    Text(stringResource(Res.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    inputDialogTitle = null
                    onInputSubmitted = null
                }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }

    if (showDestinationPicker && pendingImportData != null) {
        val data = pendingImportData!!
        AlertDialog(
            onDismissRequest = {
                showDestinationPicker = false
                pendingImportData = null
                selectedDestinationPlaylist = null
            },
            title = { Text(stringResource(Res.string.import_playlist)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(Res.string.import_tracks_found, data.tracks.size),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )

                    if (data.tracks.size >= 1000) {
                        Text(
                            stringResource(Res.string.import_large_playlist_notice, data.tracks.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.error,
                        )
                    }

                    OutlinedTextField(
                        value = customPlaylistTitle,
                        onValueChange = { customPlaylistTitle = it },
                        label = { Text(stringResource(Res.string.playlist_name)) },
                        enabled = destinationType != DesktopDestinationType.FAVORITES && selectedDestinationPlaylist == null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedDestinationPlaylist == null && destinationType == DesktopDestinationType.LOCAL,
                            onClick = {
                                selectedDestinationPlaylist = null
                                destinationType = DesktopDestinationType.LOCAL
                            },
                            label = { Text(stringResource(Res.string.local_playlist)) },
                        )
                        FilterChip(
                            selected = selectedDestinationPlaylist == null && destinationType == DesktopDestinationType.FAVORITES,
                            onClick = {
                                selectedDestinationPlaylist = null
                                destinationType = DesktopDestinationType.FAVORITES
                            },
                            label = { Text(stringResource(Res.string.import_destination_favorites)) },
                        )
                        if (GlobalYouTubeRepository.instance.canManagePlaylists()) {
                            FilterChip(
                                selected = selectedDestinationPlaylist == null && destinationType == DesktopDestinationType.SYNCED,
                                onClick = {
                                    selectedDestinationPlaylist = null
                                    destinationType = DesktopDestinationType.SYNCED
                                },
                                label = { Text(stringResource(Res.string.youtube_music)) },
                            )
                        }
                    }

                    if (editablePlaylists.isNotEmpty()) {
                        Text(
                            stringResource(Res.string.or_choose_existing_playlist),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                        )
                        LazyColumn(modifier = Modifier.heightIn(max = 140.dp)) {
                            items(editablePlaylists) { playlist ->
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .selectable(
                                                selected = selectedDestinationPlaylist?.id == playlist.id,
                                                role = Role.RadioButton,
                                                onClick = { selectedDestinationPlaylist = playlist },
                                            ).padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = selectedDestinationPlaylist?.id == playlist.id,
                                        onClick = null,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(playlist.name, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val destination =
                            selectedDestinationPlaylist?.let(PlaylistImportManager.Destination::EXISTING)
                                ?: when (destinationType) {
                                    DesktopDestinationType.LOCAL -> PlaylistImportManager.Destination.NewLocal
                                    DesktopDestinationType.FAVORITES -> PlaylistImportManager.Destination.Favorites
                                    DesktopDestinationType.SYNCED -> PlaylistImportManager.Destination.NewSynced
                                }
                        showDestinationPicker = false
                        pendingImportData = null
                        selectedDestinationPlaylist = null
                        startUnifiedImport(data, destination)
                    },
                ) {
                    Text(stringResource(Res.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDestinationPicker = false
                    pendingImportData = null
                    selectedDestinationPlaylist = null
                    PlaylistImportStatusManager.activeImport.value
                        ?.id
                        ?.let(PlaylistImportStatusManager::dismiss)
                }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }

    errorDetails?.let { (summary, failedTracks) ->
        AlertDialog(
            onDismissRequest = { errorDetails = null },
            title = { Text(stringResource(Res.string.import_error_details_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(summary, style = MaterialTheme.typography.bodyMedium)
                    if (failedTracks.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                            items(failedTracks) { track ->
                                Text(
                                    "• ${track.title} - ${track.artist}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { errorDetails = null }) {
                    Text(stringResource(Res.string.close))
                }
            },
        )
    }

    duplicateWarning?.let { dup ->
        AlertDialog(
            onDismissRequest = {
                duplicateWarning = null
                pendingDuplicateDestination = null
                pendingImportData = null
            },
            title = { Text(stringResource(Res.string.import_duplicate_playlist_title)) },
            text = {
                Text(
                    stringResource(Res.string.import_duplicate_playlist_message, dup.existingPlaylistName, dup.trackCount),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val dest = pendingDuplicateDestination ?: return@TextButton
                        val data = pendingImportData ?: return@TextButton
                        duplicateWarning = null
                        pendingDuplicateDestination = null
                        startUnifiedImport(data, dest, ignoreDuplicate = true)
                    },
                ) {
                    Text(stringResource(Res.string.import_duplicate_playlist_import_anyway))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        duplicateWarning = null
                        pendingDuplicateDestination = null
                        pendingImportData = null
                    },
                ) {
                    Text(stringResource(Res.string.import_duplicate_playlist_skip))
                }
            },
        )
    }
}
